package com.example.data.sync

import com.example.data.model.MotorCircuit
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

@JsonClass(generateAdapter = true)
data class RemoteCircuitDto(
    val slNo: Int? = null,
    val panelNo: String? = null,
    val panelSide: String? = null,
    val circuitId: String? = null,
    val motorDescription: String? = null,
    val powerRating: String? = null,
    val ratedCurrent: String? = null,
    val voltage: String? = null,
    val rpm: String? = null,
    val starterType: String? = null,
    val locationArea: String? = null,
    val remarks: String? = null
)

@JsonClass(generateAdapter = true)
data class RemoteFeedEnvelope(
    val version: Int? = null,
    val updatedAt: String? = null,
    val circuits: List<RemoteCircuitDto> = emptyList()
)

object CircuitSyncParser {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val listType = Types.newParameterizedType(List::class.java, RemoteCircuitDto::class.java)
    private val listAdapter = moshi.adapter<List<RemoteCircuitDto>>(listType)
    private val envelopeAdapter = moshi.adapter(RemoteFeedEnvelope::class.java)

    /**
     * Automatically detects JSON (either top-level array or `{ "circuits": [...] }` envelope)
     * or CSV (matching `Electrical.csv` / Google Sheets published CSV) and parses to [MotorCircuit].
     */
    fun parse(rawContent: String): List<MotorCircuit> {
        val cleaned = rawContent.removePrefix("\uFEFF").trim()
        if (cleaned.isEmpty()) return emptyList()

        return if (cleaned.startsWith("[") || cleaned.startsWith("{")) {
            parseJson(cleaned)
        } else {
            parseCsv(cleaned)
        }
    }

    fun toJson(circuits: List<MotorCircuit>, updatedAtIso: String): String {
        val dtos = circuits.map {
            RemoteCircuitDto(
                slNo = it.slNo,
                panelNo = it.panelNo,
                panelSide = it.panelSide,
                circuitId = it.circuitId,
                motorDescription = it.motorDescription,
                powerRating = it.powerRating,
                ratedCurrent = it.ratedCurrent,
                voltage = it.voltage,
                rpm = it.rpm,
                starterType = it.starterType,
                locationArea = it.locationArea,
                remarks = it.remarks
            )
        }
        val envelope = RemoteFeedEnvelope(version = 1, updatedAt = updatedAtIso, circuits = dtos)
        return envelopeAdapter.indent("  ").toJson(envelope)
    }

    fun toCsv(circuits: List<MotorCircuit>): String {
        val sb = StringBuilder()
        sb.appendLine(
            "Sl. No.,Panel No.,Panel Side,Circuit / Motor ID,Motor Description,Power Rating (KW),Speed (RPM),Voltage,Rated current (AMP),Starter Type,Location / Area,Remarks / Notes"
        )
        circuits.forEach { c ->
            val fields = listOf(
                c.slNo.toString(),
                c.panelNo,
                c.panelSide,
                c.circuitId,
                c.motorDescription,
                c.powerRating,
                c.rpm,
                c.voltage,
                c.ratedCurrent,
                c.starterType,
                c.locationArea,
                c.remarks
            )
            sb.appendLine(fields.joinToString(",") { escapeCsv(it) })
        }
        return sb.toString()
    }

    private fun escapeCsv(value: String): String {
        val normalized = value.replace("\r\n", " ").replace('\n', ' ')
        return if (normalized.contains(',') || normalized.contains('"')) {
            "\"${normalized.replace("\"", "\"\"")}\""
        } else {
            normalized
        }
    }

    private fun parseJson(json: String): List<MotorCircuit> {
        val dtos = if (json.startsWith("[")) {
            listAdapter.fromJson(json).orEmpty()
        } else {
            envelopeAdapter.fromJson(json)?.circuits.orEmpty()
        }
        return normalizeDtos(dtos)
    }

    private fun normalizeDtos(dtos: List<RemoteCircuitDto>): List<MotorCircuit> {
        val seen = mutableSetOf<String>()
        val result = mutableListOf<MotorCircuit>()
        var anonCounter = 1

        dtos.forEachIndexed { idx, dto ->
            val panelNo = dto.panelNo?.trim().orEmpty()
            var circuitId = dto.circuitId?.trim().orEmpty()
            val motorDesc = dto.motorDescription?.trim().orEmpty()

            if (panelNo.isEmpty() && circuitId.isEmpty() && motorDesc.isEmpty()) return@forEachIndexed

            val resolvedPanel = panelNo.ifEmpty { "General" }
            if (circuitId.isEmpty()) {
                circuitId = if (motorDesc.isNotEmpty()) {
                    "MTR-$anonCounter"
                } else {
                    "CIR-$resolvedPanel-$anonCounter"
                }
                anonCounter++
            }

            val dedupKey = "${circuitId.lowercase()}|${resolvedPanel.lowercase()}"
            if (!seen.add(dedupKey)) return@forEachIndexed

            result.add(
                MotorCircuit(
                    slNo = dto.slNo ?: (idx + 1),
                    panelNo = resolvedPanel,
                    panelSide = normalizeSide(dto.panelSide),
                    circuitId = circuitId,
                    motorDescription = motorDesc,
                    powerRating = appendUnitIfMissing(dto.powerRating, listOf("KW", "HP"), "KW"),
                    ratedCurrent = appendUnitIfMissing(dto.ratedCurrent, listOf("A", "AMP"), "A"),
                    voltage = appendUnitIfMissing(dto.voltage, listOf("V"), "V"),
                    rpm = appendUnitIfMissing(dto.rpm, listOf("RPM"), "RPM"),
                    starterType = normalizeStarter(dto.starterType),
                    locationArea = dto.locationArea?.trim().orEmpty(),
                    remarks = dto.remarks?.trim().orEmpty(),
                    lastUpdated = System.currentTimeMillis()
                )
            )
        }
        return result
    }

    private fun parseCsv(csvText: String): List<MotorCircuit> {
        val rows = parseRfc4180Csv(csvText)
        if (rows.isEmpty()) return emptyList()

        // Find header row (handles title lines before "Sl. No.")
        val headerIdx = rows.indexOfFirst { row ->
            row.any { cell ->
                val lower = cell.lowercase()
                lower.contains("sl. no") ||
                    lower.contains("panel no") ||
                    lower.contains("circuit") ||
                    lower.contains("motor id")
            }
        }
        if (headerIdx == -1 || headerIdx >= rows.lastIndex) return emptyList()

        val header = rows[headerIdx].map { it.lowercase().replace('\n', ' ').trim() }
        fun colIndex(vararg keywords: String): Int =
            header.indexOfFirst { col -> keywords.any { col.contains(it) } }

        val idxSl = colIndex("sl. no", "sl no", "serial")
        val idxPanel = colIndex("panel no", "panel number")
        val idxSide = colIndex("panel side", "side")
        val idxCircuit = colIndex("circuit", "motor id")
        val idxDesc = colIndex("description", "motor name")
        val idxPower = colIndex("power", "kw")
        val idxRpm = colIndex("rpm", "speed")
        val idxVoltage = colIndex("voltage", "volt")
        val idxCurrent = colIndex("current", "amp")
        val idxStarter = colIndex("starter")
        val idxLocation = colIndex("location", "area")
        val idxRemarks = colIndex("remark", "note")

        val dtos = rows.drop(headerIdx + 1).mapIndexedNotNull { i, row ->
            fun cell(index: Int): String = if (index in row.indices) row[index].trim() else ""
            val panel = cell(idxPanel)
            val circuit = cell(idxCircuit)
            val desc = cell(idxDesc)
            if (panel.isEmpty() && circuit.isEmpty() && desc.isEmpty()) return@mapIndexedNotNull null

            RemoteCircuitDto(
                slNo = cell(idxSl).toIntOrNull() ?: (i + 1),
                panelNo = panel,
                panelSide = cell(idxSide),
                circuitId = circuit,
                motorDescription = desc,
                powerRating = cell(idxPower),
                rpm = cell(idxRpm),
                voltage = cell(idxVoltage),
                ratedCurrent = cell(idxCurrent),
                starterType = cell(idxStarter),
                locationArea = cell(idxLocation),
                remarks = cell(idxRemarks)
            )
        }
        return normalizeDtos(dtos)
    }

    /**
     * Proper RFC-4180 CSV tokenizer handling quoted fields, escaped quotes (""),
     * and embedded newlines inside header/value quotes.
     */
    internal fun parseRfc4180Csv(input: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0

        while (i < input.length) {
            val ch = input[i]
            when {
                inQuotes -> {
                    if (ch == '"') {
                        if (i + 1 < input.length && input[i + 1] == '"') {
                            field.append('"')
                            i++
                        } else {
                            inQuotes = false
                        }
                    } else {
                        field.append(ch)
                    }
                }
                ch == '"' -> inQuotes = true
                ch == ',' -> {
                    currentRow.add(field.toString())
                    field.setLength(0)
                }
                ch == '\r' || ch == '\n' -> {
                    if (ch == '\r' && i + 1 < input.length && input[i + 1] == '\n') {
                        i++
                    }
                    currentRow.add(field.toString())
                    field.setLength(0)
                    if (currentRow.any { it.isNotBlank() }) {
                        rows.add(currentRow)
                    }
                    currentRow = mutableListOf()
                }
                else -> field.append(ch)
            }
            i++
        }

        // Trailing field/row
        currentRow.add(field.toString())
        if (currentRow.any { it.isNotBlank() }) {
            rows.add(currentRow)
        }
        return rows
    }

    private fun normalizeSide(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        return when {
            trimmed.contains("back", ignoreCase = true) || trimmed.contains("rear", ignoreCase = true) -> "Back Side"
            trimmed.isEmpty() -> "Front Side"
            trimmed.contains("front", ignoreCase = true) -> "Front Side"
            else -> trimmed
        }
    }

    private fun normalizeStarter(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        val lower = trimmed.lowercase()
        return when {
            lower.contains("soft") -> "Soft Starter"
            lower.contains("star") -> "Star-Delta"
            lower.contains("reverse") || lower.contains("forward") -> "Reverse/Forward"
            lower.contains("dol") -> "DOL"
            lower.contains("vfd") -> "VFD"
            else -> trimmed
        }
    }

    private fun appendUnitIfMissing(raw: String?, existingUnits: List<String>, defaultUnit: String): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""
        val upper = trimmed.uppercase()
        return if (existingUnits.any { upper.contains(it) }) {
            trimmed
        } else {
            "$trimmed $defaultUnit"
        }
    }
}

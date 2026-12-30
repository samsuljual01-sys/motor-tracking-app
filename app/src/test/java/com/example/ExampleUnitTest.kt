package com.example

import com.example.data.initial.InitialMotorData
import com.example.data.sync.CircuitSyncConfig
import com.example.data.sync.CircuitSyncParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun testDataCompleteness() {
        val circuits = InitialMotorData.circuits
        assertEquals("Circuits list should have 274 entries from updated CSV", 274, circuits.size)

        // Verify P362M updated values
        val p362 = circuits.find { it.circuitId == "P362M" }
        assertNotNull(p362)
        assertEquals("Panel-01", p362?.panelNo)
        assertEquals("45 KW", p362?.powerRating)
        assertEquals("65 A", p362?.ratedCurrent)
        assertEquals("500 V", p362?.voltage)
        assertEquals("1470 RPM", p362?.rpm)
        assertEquals("Star-Delta", p362?.starterType)

        // Verify updated P302M values
        val p302 = circuits.find { it.circuitId == "P302M" }
        assertNotNull(p302)
        assertEquals("22 KW", p302?.powerRating)
        assertEquals("40 A", p302?.ratedCurrent)

        // Verify Reverse/Forward starter normalization
        val m402 = circuits.find { it.circuitId == "M402-Q59" }
        assertNotNull(m402)
        assertEquals("Reverse/Forward", m402?.starterType)

        // Verify newly added Panel-30 Q-series entry
        val q15 = circuits.find { it.circuitId == "Q-15" }
        assertNotNull(q15)
        assertEquals("Panel-30", q15?.panelNo)

        // Verify newly added sections like HA02
        val g08 = circuits.find { it.circuitId == "G08" }
        assertNotNull(g08)
        assertEquals("HA02", g08?.panelNo)
        assertEquals("Shoe press", g08?.motorDescription)
        assertEquals("500 KW", g08?.powerRating)
        assertEquals("783 A", g08?.ratedCurrent)
    }

    @Test
    fun testUrlNormalization() {
        assertEquals(
            "https://raw.githubusercontent.com/user/repo/main/motors.json",
            CircuitSyncConfig.normalizeAndValidateUrl("https://github.com/user/repo/blob/main/motors.json")
        )
        assertEquals(
            "https://docs.google.com/spreadsheets/d/abc123_XYZ/export?format=csv&gid=42",
            CircuitSyncConfig.normalizeAndValidateUrl("https://docs.google.com/spreadsheets/d/abc123_XYZ/edit#gid=42")
        )
        assertNull(CircuitSyncConfig.normalizeAndValidateUrl("http://insecure.example.com/motors.json"))
        assertNull(CircuitSyncConfig.normalizeAndValidateUrl("   "))
        assertEquals(
            CircuitSyncConfig.DEFAULT_REMOTE_DATA_URL,
            CircuitSyncConfig.normalizeAndValidateUrl(CircuitSyncConfig.DEFAULT_REMOTE_DATA_URL)
        )
        assertTrue(CircuitSyncConfig.DEFAULT_REMOTE_DATA_URL.startsWith("https://raw.githubusercontent.com/"))
    }

    @Test
    fun testJsonAndCsvRoundTrip() {
        val sample = InitialMotorData.circuits.take(5)
        val json = CircuitSyncParser.toJson(sample, "2026-12-28T00:00:00Z")
        val parsedJson = CircuitSyncParser.parse(json)
        assertEquals(sample.size, parsedJson.size)
        assertEquals(sample.first().circuitId, parsedJson.first().circuitId)
        assertEquals(sample.first().ratedCurrent, parsedJson.first().ratedCurrent)

        val csv = """
            PM-4 Motor Register
            Sl. No.,"Panel No.
            (প্যানেল)",Panel Side,Circuit / Motor ID,Motor Description,Power Rating (KW),Speed (RPM),Voltage,Rated current (AMP),Starter Type,Location / Area,Remarks / Notes
            1,Panel-01,Front Side,P362M,"Cloudy w.w. transfer pump, line A",45,1470,500,65,Soft Stater,PM-4,Checked
        """.trimIndent()
        val parsedCsv = CircuitSyncParser.parse(csv)
        assertEquals(1, parsedCsv.size)
        assertEquals("P362M", parsedCsv.first().circuitId)
        assertEquals("45 KW", parsedCsv.first().powerRating)
        assertEquals("1470 RPM", parsedCsv.first().rpm)
        assertEquals("500 V", parsedCsv.first().voltage)
        assertEquals("65 A", parsedCsv.first().ratedCurrent)
        assertEquals("Soft Starter", parsedCsv.first().starterType)
        assertEquals("Cloudy w.w. transfer pump, line A", parsedCsv.first().motorDescription)
    }
}

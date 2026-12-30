package com.example.data.sync

/**
 * Central configuration for passwordless, offline-first automatic data sync.
 *
 * To lock a permanent remote data URL into every installed APK:
 *   1. Upload `motors.json` or `Electrical.csv` to GitHub (Raw URL) OR
 *      publish a Google Sheet to the web as CSV.
 *   2. Paste that public HTTPS link into [DEFAULT_REMOTE_DATA_URL] below
 *      (or enter it directly inside the app's Auto-Sync sheet).
 */
object CircuitSyncConfig {
    const val DEFAULT_REMOTE_DATA_URL: String =
        "https://raw.githubusercontent.com/samsuljual01-sys/Motor-data/main/motors.json"

    const val PREFS_NAME = "motor_circuit_sync_prefs"
    const val KEY_REMOTE_URL = "remote_data_url"
    const val KEY_LAST_SYNC_TIME = "last_sync_timestamp"
    const val KEY_LAST_ETAG = "last_etag"
    const val KEY_LAST_CONTENT_HASH = "last_content_hash"
    const val KEY_LAST_SYNC_COUNT = "last_sync_count"

    /**
     * Converts common GitHub "blob" URLs and Google Sheets share/edit URLs
     * into direct raw download HTTPS URLs. Returns null if invalid or non-HTTPS.
     */
    fun normalizeAndValidateUrl(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null

        val converted = when {
            // GitHub web blob URL -> raw.githubusercontent.com
            trimmed.startsWith("https://github.com/") && trimmed.contains("/blob/") -> {
                trimmed
                    .replaceFirst("https://github.com/", "https://raw.githubusercontent.com/")
                    .replaceFirst("/blob/", "/")
            }

            // Google Sheets edit/view URL -> direct CSV export URL
            trimmed.startsWith("https://docs.google.com/spreadsheets/d/") &&
                !trimmed.contains("output=csv") &&
                !trimmed.contains("/export?format=csv") -> {
                val idRegex = Regex("""/spreadsheets/d/([a-zA-Z0-9_-]+)""")
                val sheetId = idRegex.find(trimmed)?.groupValues?.getOrNull(1)
                val gidRegex = Regex("""[?&#]gid=(\d+)""")
                val gid = gidRegex.find(trimmed)?.groupValues?.getOrNull(1)
                if (sheetId != null) {
                    if (gid != null) {
                        "https://docs.google.com/spreadsheets/d/$sheetId/export?format=csv&gid=$gid"
                    } else {
                        "https://docs.google.com/spreadsheets/d/$sheetId/export?format=csv"
                    }
                } else {
                    trimmed
                }
            }

            else -> trimmed
        }

        return if (converted.startsWith("https://", ignoreCase = true) && !converted.contains(" ")) {
            converted
        } else {
            null
        }
    }
}

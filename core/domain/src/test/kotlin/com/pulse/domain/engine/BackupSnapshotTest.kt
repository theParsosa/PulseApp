package com.pulse.domain.engine

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class BackupSnapshotTest {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun `v3 backup snapshot round-trips safe preferences without secret fields`() {
        val original = UniversalBackupSnapshot(
            schemaVersion = 3,
            exportedAt = 123456L,
            preferences = BackupPreferences(
                darkMode = "dark",
                calmMotion = true,
                accentPreset = "ocean",
                reminderEnabled = true,
                reminderHour = 8,
                reminderMinute = 30,
                fabOnRight = false,
            ),
        )
        val encoded = json.encodeToString(original)
        assertFalse(encoded.contains("apiKey", ignoreCase = true))
        assertFalse(encoded.contains("sessionCookie", ignoreCase = true))
        assertFalse(encoded.contains("workerBaseUrl", ignoreCase = true))

        val decoded = json.decodeFromString<UniversalBackupSnapshot>(encoded)
        assertEquals(3, decoded.schemaVersion)
        assertEquals(original.preferences, decoded.preferences)
    }

    @Test
    fun `legacy v2 json without preferences decodes cleanly`() {
        val legacyJson = """{"schemaVersion":2,"exportedAt":42}"""
        val decoded = json.decodeFromString<UniversalBackupSnapshot>(legacyJson)
        assertEquals(2, decoded.schemaVersion)
        assertNull(decoded.preferences)
    }
}

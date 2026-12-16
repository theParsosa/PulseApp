package com.pulse.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateCheckerTest {
    @Test
    fun `compareVersions handles beta and preview tags accurately`() {
        assertTrue(AppUpdateChecker.compareVersions("v0.9.0-beta.3", "0.9.0-beta.2") > 0)
        assertTrue(AppUpdateChecker.compareVersions("v0.9.0-beta.3", "0.9.0-beta.2-preview") > 0)
        assertTrue(AppUpdateChecker.compareVersions("v1.0.0", "0.9.0-beta.9") > 0)
        assertTrue(AppUpdateChecker.compareVersions("v0.9.0", "0.9.0-beta.2") > 0)
        assertEquals(0, AppUpdateChecker.compareVersions("v0.9.0-beta.2", "0.9.0-beta.2-preview"))
        assertTrue(AppUpdateChecker.compareVersions("v0.9.0-beta.1", "0.9.0-beta.2") < 0)
    }
}

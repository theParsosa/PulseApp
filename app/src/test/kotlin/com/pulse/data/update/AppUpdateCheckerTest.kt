package com.pulse.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateCheckerTest {
    @Test
    fun `beta 10 sorts after beta 9`() {
        assertTrue(AppUpdateChecker.compareVersions("v0.9.0-beta.10", "0.9.0-beta.9") > 0)
    }

    @Test
    fun `stable release sorts after release candidate and beta`() {
        assertTrue(AppUpdateChecker.compareVersions("v1.0.0", "1.0.0-rc.2") > 0)
        assertTrue(AppUpdateChecker.compareVersions("v1.0.0", "0.9.0-beta.5") > 0)
        assertTrue(AppUpdateChecker.compareVersions("v1.0.0-rc.1", "0.9.0-beta.5") > 0)
    }

    @Test
    fun `preview suffix matches base version`() {
        assertEquals(0, AppUpdateChecker.compareVersions("v0.9.0-beta.5", "0.9.0-beta.5-preview"))
    }
}

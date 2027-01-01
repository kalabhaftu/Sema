package com.sema.app.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdaterTest {

    @Test
    fun `compareVersions handles standard semantic versions`() {
        assertTrue(AppUpdater.compareVersions("1.0.1", "1.0.0") > 0)
        assertTrue(AppUpdater.compareVersions("1.2.0", "1.1.9") > 0)
        assertTrue(AppUpdater.compareVersions("2.0", "1.9.9") > 0)
        assertEquals(0, AppUpdater.compareVersions("1.0.0", "1.0"))
        assertTrue(AppUpdater.compareVersions("1.0.0", "1.0.1") < 0)
    }
}

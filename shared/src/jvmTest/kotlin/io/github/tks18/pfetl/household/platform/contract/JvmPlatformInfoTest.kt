package io.github.tks18.pfetl.household.platform.contract

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class JvmPlatformInfoTest {
    @Test
    fun desktopJvmPlatformIsReadOnlyCompanion() {
        val platform = currentPlatformInfo()

        assertEquals(PlatformKind.DESKTOP_JVM, platform.kind)
        assertFalse(platform.isAuthoritativeWriter)
        assertTrue(platform.runtimeLabel.contains("JVM"))
    }
}

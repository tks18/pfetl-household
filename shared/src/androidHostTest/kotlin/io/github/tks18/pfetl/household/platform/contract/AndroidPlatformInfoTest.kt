package io.github.tks18.pfetl.household.platform.contract

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AndroidPlatformInfoTest {
    @Test
    fun androidPlatformIsAuthoritativeWriter() {
        val platform = currentPlatformInfo()

        assertEquals(PlatformKind.ANDROID, platform.kind)
        assertTrue(platform.isAuthoritativeWriter)
        assertTrue(platform.runtimeLabel.startsWith("Android API"))
    }
}

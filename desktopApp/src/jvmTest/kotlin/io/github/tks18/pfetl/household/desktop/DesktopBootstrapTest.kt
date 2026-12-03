package io.github.tks18.pfetl.household.desktop

import io.github.tks18.pfetl.household.foundation.BootstrapMetadata
import io.github.tks18.pfetl.household.platform.contract.PlatformKind
import io.github.tks18.pfetl.household.platform.contract.currentPlatformInfo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesktopBootstrapTest {
    @Test
    fun desktopBuildConfigAndPlatformStayReadOnly() {
        val metadata =
            BootstrapMetadata.create(
                versionName = DesktopBuildConfig.VERSION_NAME,
                platform = currentPlatformInfo(),
            )

        assertTrue(metadata.versionName.isNotBlank())
        assertEquals(PlatformKind.DESKTOP_JVM, metadata.platform.kind)
        assertFalse(metadata.platform.isAuthoritativeWriter)
    }
}

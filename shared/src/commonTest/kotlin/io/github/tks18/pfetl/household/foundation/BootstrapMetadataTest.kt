package io.github.tks18.pfetl.household.foundation

import io.github.tks18.pfetl.household.platform.contract.PlatformInfo
import io.github.tks18.pfetl.household.platform.contract.PlatformKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BootstrapMetadataTest {
    @Test
    fun createNormalizesVersionAndPreservesPlatformContract() {
        val fakePlatform =
            PlatformInfo(
                kind = PlatformKind.ANDROID,
                runtimeLabel = "Android API 37",
                isAuthoritativeWriter = true,
            )

        val metadata =
            BootstrapMetadata.create(
                versionName = " 0.1.0-dev ",
                platform = fakePlatform,
            )

        assertEquals("PFETL Household", metadata.productName)
        assertEquals("0.1.0-dev", metadata.versionName)
        assertTrue(metadata.platform.isAuthoritativeWriter)
    }

    @Test
    fun blankVersionNameIsRejected() {
        val readOnlyPlatform =
            PlatformInfo(
                kind = PlatformKind.DESKTOP_JVM,
                runtimeLabel = "Windows 11 / JVM 21",
                isAuthoritativeWriter = false,
            )

        assertFailsWith<IllegalArgumentException> {
            BootstrapMetadata.create(versionName = "   ", platform = readOnlyPlatform)
        }
        assertFalse(readOnlyPlatform.isAuthoritativeWriter)
    }
}

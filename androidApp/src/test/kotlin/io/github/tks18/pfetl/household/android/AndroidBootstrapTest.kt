package io.github.tks18.pfetl.household.android

import io.github.tks18.pfetl.household.foundation.BootstrapMetadata
import io.github.tks18.pfetl.household.platform.contract.PlatformInfo
import io.github.tks18.pfetl.household.platform.contract.PlatformKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidBootstrapTest {
    @Test
    fun buildConfigVersionWiresIntoSharedBootstrapMetadata() {
        val metadata =
            BootstrapMetadata.create(
                versionName = BuildConfig.VERSION_NAME,
                platform =
                    PlatformInfo(
                        kind = PlatformKind.ANDROID,
                        runtimeLabel = "Android Test",
                        isAuthoritativeWriter = true,
                    ),
            )

        assertTrue(metadata.versionName.isNotBlank())
        assertEquals(BuildConfig.VERSION_NAME, metadata.versionName)
        assertEquals("io.github.tks18.pfetl.household", BuildConfig.APPLICATION_ID)
    }
}

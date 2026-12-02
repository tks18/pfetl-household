package io.github.tks18.pfetl.household.foundation

import io.github.tks18.pfetl.household.platform.contract.PlatformInfo
import io.github.tks18.pfetl.household.platform.contract.currentPlatformInfo

data class BootstrapMetadata(
    val productName: String,
    val versionName: String,
    val platform: PlatformInfo,
) {
    init {
        require(productName.isNotBlank()) { "productName must not be blank" }
        require(versionName.isNotBlank()) { "versionName must not be blank" }
    }

    companion object {
        const val PRODUCT_NAME: String = "PFETL Household"

        fun create(
            versionName: String,
            platform: PlatformInfo = currentPlatformInfo(),
        ): BootstrapMetadata =
            BootstrapMetadata(
                productName = PRODUCT_NAME,
                versionName = versionName.trim(),
                platform = platform,
            )
    }
}

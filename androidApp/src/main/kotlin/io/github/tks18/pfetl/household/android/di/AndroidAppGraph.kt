package io.github.tks18.pfetl.household.android.di

import android.content.Context
import io.github.tks18.pfetl.household.foundation.BootstrapMetadata
import io.github.tks18.pfetl.household.foundation.concurrency.AppDispatchers
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.logging.AppLogger
import io.github.tks18.pfetl.household.foundation.logging.LogLevel
import io.github.tks18.pfetl.household.foundation.logging.platformAppLogger
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock
import io.github.tks18.pfetl.household.infrastructure.database.AndroidDatabaseDriverFactory
import io.github.tks18.pfetl.household.infrastructure.database.HouseholdReadWriteDriverFactory
import io.github.tks18.pfetl.household.platform.contract.PlatformInfo
import io.github.tks18.pfetl.household.platform.contract.PlatformKind
import io.github.tks18.pfetl.household.platform.contract.currentPlatformInfo
import io.github.tks18.pfetl.household.platform.contract.platformAppDispatchers
import io.github.tks18.pfetl.household.platform.contract.platformHouseholdClock
import io.github.tks18.pfetl.household.platform.contract.platformIdGenerator
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * Manual constructor-based composition root for the authoritative Android application.
 * Wires shared contracts and platform adapters without Hilt, service locators, or financial policy.
 */
class AndroidAppGraph(
    val versionName: String,
    val platformInfo: PlatformInfo,
    val clock: HouseholdClock,
    val idGenerator: IdGenerator,
    val dispatchers: AppDispatchers,
    val logger: AppLogger,
    val databaseDriverFactory: HouseholdReadWriteDriverFactory? = null,
) {
    init {
        require(versionName.isNotBlank()) { "versionName must not be blank." }
        require(platformInfo.kind == PlatformKind.ANDROID) {
            "AndroidAppGraph requires ANDROID PlatformInfo."
        }
        require(platformInfo.isAuthoritativeWriter) {
            "AndroidAppGraph must represent the authoritative writer platform."
        }
    }

    val bootstrapMetadata: BootstrapMetadata =
        BootstrapMetadata.create(
            versionName = versionName,
            platform = platformInfo,
        )

    companion object {
        fun create(
            versionName: String,
            minLogLevel: LogLevel = LogLevel.INFO,
            mainDispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
            applicationContext: Context? = null,
        ): AndroidAppGraph =
            AndroidAppGraph(
                versionName = versionName,
                platformInfo = currentPlatformInfo(),
                clock = platformHouseholdClock(),
                idGenerator = platformIdGenerator(),
                dispatchers = platformAppDispatchers(mainDispatcher = mainDispatcher),
                logger = platformAppLogger(minLevel = minLogLevel),
                databaseDriverFactory = applicationContext?.let { AndroidDatabaseDriverFactory(it) },
            )
    }
}

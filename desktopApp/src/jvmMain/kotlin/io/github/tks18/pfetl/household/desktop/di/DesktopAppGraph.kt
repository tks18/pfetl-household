package io.github.tks18.pfetl.household.desktop.di

import io.github.tks18.pfetl.household.feature.accounts.application.AccountBalanceService
import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountReadRepository
import io.github.tks18.pfetl.household.feature.accounts.data.AccountGroupReadSession
import io.github.tks18.pfetl.household.feature.accounts.data.AccountReadSession
import io.github.tks18.pfetl.household.feature.accounts.data.openAccountGroupReadSession
import io.github.tks18.pfetl.household.feature.accounts.data.openAccountReadSession
import io.github.tks18.pfetl.household.feature.categories.data.CategoryReadSession
import io.github.tks18.pfetl.household.feature.categories.data.openCategoryReadSession
import io.github.tks18.pfetl.household.feature.currency.application.CurrencyConverter
import io.github.tks18.pfetl.household.feature.currency.application.port.CurrencyReadRepository
import io.github.tks18.pfetl.household.feature.currency.application.port.ExchangeRateReadRepository
import io.github.tks18.pfetl.household.feature.currency.data.CurrencyReadSession
import io.github.tks18.pfetl.household.feature.currency.data.ExchangeRateReadSession
import io.github.tks18.pfetl.household.feature.currency.data.openCurrencyReadSession
import io.github.tks18.pfetl.household.feature.currency.data.openExchangeRateReadSession
import io.github.tks18.pfetl.household.feature.tags.data.TagReadSession
import io.github.tks18.pfetl.household.feature.tags.data.openTagReadSession
import io.github.tks18.pfetl.household.feature.transactions.application.port.TransactionReadRepository
import io.github.tks18.pfetl.household.feature.transactions.data.TransactionReadSession
import io.github.tks18.pfetl.household.feature.transactions.data.openTransactionReadSession
import io.github.tks18.pfetl.household.foundation.BootstrapMetadata
import io.github.tks18.pfetl.household.foundation.concurrency.AppDispatchers
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.logging.AppLogger
import io.github.tks18.pfetl.household.foundation.logging.LogLevel
import io.github.tks18.pfetl.household.foundation.logging.platformAppLogger
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock
import io.github.tks18.pfetl.household.infrastructure.database.HouseholdReadOnlyDriverFactory
import io.github.tks18.pfetl.household.infrastructure.database.JvmReadOnlyDatabaseDriverFactory
import io.github.tks18.pfetl.household.platform.contract.PlatformInfo
import io.github.tks18.pfetl.household.platform.contract.PlatformKind
import io.github.tks18.pfetl.household.platform.contract.currentPlatformInfo
import io.github.tks18.pfetl.household.platform.contract.platformAppDispatchers
import io.github.tks18.pfetl.household.platform.contract.platformHouseholdClock
import io.github.tks18.pfetl.household.platform.contract.platformIdGenerator
import kotlinx.coroutines.Dispatchers

/**
 * Manual constructor-based composition root for the read-only Windows Desktop companion.
 * Enforces read-only platform invariants and exposes zero mutation ports or services.
 */
class DesktopAppGraph(
    val versionName: String,
    val platformInfo: PlatformInfo,
    val clock: HouseholdClock,
    val idGenerator: IdGenerator,
    val dispatchers: AppDispatchers,
    val logger: AppLogger,
    val readOnlyDatabaseFactory: HouseholdReadOnlyDriverFactory = JvmReadOnlyDatabaseDriverFactory(),
) {
    init {
        require(versionName.isNotBlank()) { "versionName must not be blank." }
        require(platformInfo.kind == PlatformKind.DESKTOP_JVM) {
            "DesktopAppGraph requires DESKTOP_JVM PlatformInfo."
        }
        require(!platformInfo.isAuthoritativeWriter) {
            "DesktopAppGraph must remain strictly read-only."
        }
    }

    val bootstrapMetadata: BootstrapMetadata =
        BootstrapMetadata.create(
            versionName = versionName,
            platform = platformInfo,
        )

    fun openCurrencyReadSession(databasePath: String): AppResult<CurrencyReadSession> =
        openCurrencyReadSession(
            driverFactory = readOnlyDatabaseFactory,
            databasePath = databasePath,
            dispatchers = dispatchers,
        )

    fun openExchangeRateReadSession(databasePath: String): AppResult<ExchangeRateReadSession> =
        openExchangeRateReadSession(
            driverFactory = readOnlyDatabaseFactory,
            databasePath = databasePath,
            dispatchers = dispatchers,
        )

    fun openAccountGroupReadSession(databasePath: String): AppResult<AccountGroupReadSession> =
        openAccountGroupReadSession(
            driverFactory = readOnlyDatabaseFactory,
            databasePath = databasePath,
            dispatchers = dispatchers,
        )

    fun openAccountReadSession(databasePath: String): AppResult<AccountReadSession> =
        openAccountReadSession(
            driverFactory = readOnlyDatabaseFactory,
            databasePath = databasePath,
            dispatchers = dispatchers,
        )

    fun openTransactionReadSession(databasePath: String): AppResult<TransactionReadSession> =
        openTransactionReadSession(
            driverFactory = readOnlyDatabaseFactory,
            databasePath = databasePath,
            dispatchers = dispatchers,
        )

    fun openCategoryReadSession(databasePath: String): AppResult<CategoryReadSession> =
        openCategoryReadSession(
            driverFactory = readOnlyDatabaseFactory,
            databasePath = databasePath,
            dispatchers = dispatchers,
        )

    fun openTagReadSession(databasePath: String): AppResult<TagReadSession> =
        openTagReadSession(
            driverFactory = readOnlyDatabaseFactory,
            databasePath = databasePath,
            dispatchers = dispatchers,
        )

    fun createCurrencyConverter(
        currencies: CurrencyReadRepository,
        exchangeRates: ExchangeRateReadRepository,
    ): CurrencyConverter =
        CurrencyConverter(
            currencies = currencies,
            exchangeRates = exchangeRates,
        )

    fun createAccountBalanceService(
        accounts: AccountReadRepository,
        currencies: CurrencyReadRepository,
        transactions: TransactionReadRepository,
    ): AccountBalanceService =
        AccountBalanceService(
            accounts = accounts,
            currencies = currencies,
            transactions = transactions,
        )

    companion object {
        fun create(
            versionName: String,
            minLogLevel: LogLevel = LogLevel.INFO,
        ): DesktopAppGraph =
            DesktopAppGraph(
                versionName = versionName,
                platformInfo = currentPlatformInfo(),
                clock = platformHouseholdClock(),
                idGenerator = platformIdGenerator(),
                dispatchers = platformAppDispatchers(mainDispatcher = Dispatchers.Main.immediate),
                logger = platformAppLogger(minLevel = minLogLevel),
                readOnlyDatabaseFactory = JvmReadOnlyDatabaseDriverFactory(),
            )
    }
}

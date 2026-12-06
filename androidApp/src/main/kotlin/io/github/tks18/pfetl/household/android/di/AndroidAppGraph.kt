package io.github.tks18.pfetl.household.android.di

import android.content.Context
import androidx.lifecycle.ViewModelProvider
import io.github.tks18.pfetl.household.android.feature.transactions.expense.ExpenseEntryViewModel
import io.github.tks18.pfetl.household.android.feature.transactions.expense.loadExpenseEntryOptions
import io.github.tks18.pfetl.household.android.feature.transactions.income.IncomeEntryDependencies
import io.github.tks18.pfetl.household.android.feature.transactions.income.IncomeEntryViewModel
import io.github.tks18.pfetl.household.android.feature.transactions.transfer.TransferEntryViewModel
import io.github.tks18.pfetl.household.android.feature.transactions.transfer.TransferSavedRateHint
import io.github.tks18.pfetl.household.android.feature.transactions.transfer.loadTransferEntryOptions
import io.github.tks18.pfetl.household.android.feature.transactions.transfer.loadTransferForEdit
import io.github.tks18.pfetl.household.feature.accounts.application.AccountBalanceService
import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountReadRepository
import io.github.tks18.pfetl.household.feature.accounts.data.AccountGroupWriteSession
import io.github.tks18.pfetl.household.feature.accounts.data.AccountWriteSession
import io.github.tks18.pfetl.household.feature.accounts.data.openAccountGroupWriteSession
import io.github.tks18.pfetl.household.feature.accounts.data.openAccountWriteSession
import io.github.tks18.pfetl.household.feature.categories.application.port.CategoryReadRepository
import io.github.tks18.pfetl.household.feature.categories.data.CategoryWriteSession
import io.github.tks18.pfetl.household.feature.categories.data.openCategoryWriteSession
import io.github.tks18.pfetl.household.feature.currency.application.CurrencyConverter
import io.github.tks18.pfetl.household.feature.currency.application.port.CurrencyReadRepository
import io.github.tks18.pfetl.household.feature.currency.application.port.ExchangeRateReadRepository
import io.github.tks18.pfetl.household.feature.currency.data.CurrencyWriteSession
import io.github.tks18.pfetl.household.feature.currency.data.ExchangeRateWriteSession
import io.github.tks18.pfetl.household.feature.currency.data.openCurrencyWriteSession
import io.github.tks18.pfetl.household.feature.currency.data.openExchangeRateWriteSession
import io.github.tks18.pfetl.household.feature.tags.data.TagWriteSession
import io.github.tks18.pfetl.household.feature.tags.data.openTagWriteSession
import io.github.tks18.pfetl.household.feature.transactions.application.TransferService
import io.github.tks18.pfetl.household.feature.transactions.application.port.TransactionReadRepository
import io.github.tks18.pfetl.household.feature.transactions.application.port.TransferRepository
import io.github.tks18.pfetl.household.feature.transactions.data.TransactionWriteSession
import io.github.tks18.pfetl.household.feature.transactions.data.openTransactionWriteSession
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferPairId
import io.github.tks18.pfetl.household.foundation.BootstrapMetadata
import io.github.tks18.pfetl.household.foundation.concurrency.AppDispatchers
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.logging.AppLogger
import io.github.tks18.pfetl.household.foundation.logging.LogLevel
import io.github.tks18.pfetl.household.foundation.logging.platformAppLogger
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.map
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
import kotlinx.coroutines.withContext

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

    fun openCurrencySession(): AppResult<CurrencyWriteSession> {
        val driverFactory =
            databaseDriverFactory
                ?: return AppResult.Failure(
                    AppError.PlatformFailure(
                        capability = "householdDatabase",
                        message = "Android application context is required to open household.db.",
                    ),
                )
        return openCurrencyWriteSession(
            driverFactory = driverFactory,
            dispatchers = dispatchers,
            clock = clock,
        )
    }

    fun openExchangeRateSession(): AppResult<ExchangeRateWriteSession> {
        val driverFactory =
            databaseDriverFactory
                ?: return AppResult.Failure(
                    AppError.PlatformFailure(
                        capability = "householdDatabase",
                        message = "Android application context is required to open household.db.",
                    ),
                )
        return openExchangeRateWriteSession(
            driverFactory = driverFactory,
            dispatchers = dispatchers,
            clock = clock,
        )
    }

    fun openAccountGroupSession(): AppResult<AccountGroupWriteSession> {
        val driverFactory =
            databaseDriverFactory
                ?: return AppResult.Failure(
                    AppError.PlatformFailure(
                        capability = "householdDatabase",
                        message = "Android application context is required to open household.db.",
                    ),
                )
        return openAccountGroupWriteSession(
            driverFactory = driverFactory,
            dispatchers = dispatchers,
            idGenerator = idGenerator,
            clock = clock,
        )
    }

    fun openAccountSession(): AppResult<AccountWriteSession> {
        val driverFactory =
            databaseDriverFactory
                ?: return AppResult.Failure(
                    AppError.PlatformFailure(
                        capability = "householdDatabase",
                        message = "Android application context is required to open household.db.",
                    ),
                )
        return openAccountWriteSession(
            driverFactory = driverFactory,
            dispatchers = dispatchers,
            idGenerator = idGenerator,
            clock = clock,
        )
    }

    fun openTransactionSession(): AppResult<TransactionWriteSession> {
        val driverFactory =
            databaseDriverFactory
                ?: return AppResult.Failure(
                    AppError.PlatformFailure(
                        capability = "householdDatabase",
                        message = "Android application context is required to open household.db.",
                    ),
                )
        return openTransactionWriteSession(
            driverFactory = driverFactory,
            dispatchers = dispatchers,
            idGenerator = idGenerator,
            clock = clock,
        )
    }

    fun openCategorySession(): AppResult<CategoryWriteSession> {
        val driverFactory =
            databaseDriverFactory
                ?: return AppResult.Failure(
                    AppError.PlatformFailure(
                        capability = "householdDatabase",
                        message = "Android application context is required to open household.db.",
                    ),
                )
        return openCategoryWriteSession(
            driverFactory = driverFactory,
            dispatchers = dispatchers,
            idGenerator = idGenerator,
            clock = clock,
        )
    }

    fun openTagSession(): AppResult<TagWriteSession> {
        val driverFactory =
            databaseDriverFactory
                ?: return AppResult.Failure(
                    AppError.PlatformFailure(
                        capability = "householdDatabase",
                        message = "Android application context is required to open household.db.",
                    ),
                )
        return openTagWriteSession(
            driverFactory = driverFactory,
            dispatchers = dispatchers,
            idGenerator = idGenerator,
            clock = clock,
        )
    }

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

    fun createTransferService(
        transfers: TransferRepository,
        accounts: AccountReadRepository,
        currencies: CurrencyReadRepository,
        categories: CategoryReadRepository,
    ): TransferService =
        TransferService(
            transfers = transfers,
            accounts = accounts,
            currencies = currencies,
            idGenerator = idGenerator,
            clock = clock,
            getCategory = categories::get,
        )

    internal fun createIncomeEntryViewModelFactory(): ViewModelProvider.Factory =
        IncomeEntryViewModel.Factory(
            openDependencies = {
                openTransactionSession().map { session ->
                    IncomeEntryDependencies(
                        accounts = session.accounts,
                        currencies = session.currencies,
                        categories = session.categories,
                        createIncome = session.createIncome,
                        onClose = { session.close() },
                    )
                }
            },
            clock = clock,
        )

    internal fun createExpenseEntryViewModelFactory(): ViewModelProvider.Factory =
        ExpenseEntryViewModel.Factory(
            loadOptions = {
                withTransactionSession { session ->
                    loadExpenseEntryOptions(session.accounts, session.currencies, session.categories)
                }
            },
            createExpense = { command -> withTransactionSession { session -> session.createExpense(command) } },
            clock = clock,
        )

    internal fun createTransferEntryViewModelFactory(
        editingPairId: TransferPairId? = null,
        initialLoadError: String? = null,
    ): ViewModelProvider.Factory =
        TransferEntryViewModel.Factory(
            loadOptions = {
                withTransactionSession { session ->
                    loadTransferEntryOptions(
                        accounts = session.accounts,
                        currencies = session.currencies,
                        accountBalances = session.accountBalances,
                    )
                }
            },
            lookupDirectRate = { baseCurrencyId, quoteCurrencyId, asOfDate ->
                withContext(dispatchers.io) {
                    when (val session = openExchangeRateSession()) {
                        is AppResult.Success ->
                            session.value.use { fxSession ->
                                fxSession.exchangeRates
                                    .selectLatestEligible(
                                        baseCurrencyId = baseCurrencyId,
                                        quoteCurrencyId = quoteCurrencyId,
                                        asOfDate = asOfDate,
                                    ).map { fact ->
                                        fact?.let {
                                            TransferSavedRateHint(
                                                rate = it.rate,
                                                effectiveDate = it.effectiveDate,
                                            )
                                        }
                                    }
                            }

                        is AppResult.Failure -> session
                    }
                }
            },
            createTransfer = { command ->
                withTransactionSession { session ->
                    session.transferService.createTransfer(command)
                }
            },
            clock = clock,
            editingPairId = editingPairId,
            loadTransfer = { pairId ->
                withTransactionSession { session ->
                    loadTransferForEdit(
                        pairId = pairId,
                        transfers = session.transfers,
                        currencies = session.currencies,
                        accounts = session.accounts,
                    )
                }
            },
            updateTransfer = { command ->
                withTransactionSession { session ->
                    session.transferService.updateTransfer(command)
                }
            },
            deleteTransfer = { command ->
                withTransactionSession { session ->
                    session.transferService.deleteTransfer(command)
                }
            },
            initialLoadError = initialLoadError,
        )

    private suspend fun <T> withTransactionSession(
        block: suspend (TransactionWriteSession) -> AppResult<T>,
    ): AppResult<T> =
        withContext(dispatchers.io) {
            when (val session = openTransactionSession()) {
                is AppResult.Success -> session.value.use { block(it) }
                is AppResult.Failure -> session
            }
        }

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

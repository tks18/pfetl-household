package io.github.tks18.pfetl.household.feature.accounts.application

import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountReadRepository
import io.github.tks18.pfetl.household.feature.accounts.domain.Account
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountPosition
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountRawBalance
import io.github.tks18.pfetl.household.feature.currency.application.port.CurrencyReadRepository
import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.transactions.application.port.TransactionReadRepository
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.flatMap
import io.github.tks18.pfetl.household.foundation.result.map
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate

/**
 * Authoritative read-only service deriving account raw balances and classification positions
 * exclusively from persisted ledger `account_delta_minor` sums.
 *
 * Never mutates balances, never inspects `TransactionKind` or `AccountGroup`, never sums unlike
 * currencies, and remains unaffected by visibility, `includeInTotals`, lifecycle, or behavior.
 */
class AccountBalanceService(
    private val accounts: AccountReadRepository,
    private val currencies: CurrencyReadRepository,
    private val transactions: TransactionReadRepository,
) {
    suspend fun getRawBalance(
        accountId: AccountId,
        asOfDate: HouseholdDate? = null,
    ): AppResult<AccountRawBalance> =
        loadAccountAndCurrency(accountId).flatMap { (account, currency) ->
            transactions
                .selectRawBalanceMinorForAccount(
                    accountId = account.id,
                    asOfDate = asOfDate,
                ).map { rawMinor ->
                    AccountRawBalance(
                        accountId = account.id,
                        amount = MoneyAmount(minorUnits = rawMinor, currency = currency.code),
                        asOfDate = asOfDate,
                    )
                }
        }

    suspend fun getPosition(
        accountId: AccountId,
        asOfDate: HouseholdDate? = null,
    ): AppResult<AccountPosition> =
        loadAccountAndCurrency(accountId).flatMap { (account, currency) ->
            transactions
                .selectRawBalanceMinorForAccount(
                    accountId = account.id,
                    asOfDate = asOfDate,
                ).flatMap { rawMinor ->
                    AccountPosition.fromRaw(
                        accountId = account.id,
                        classification = account.classification,
                        rawBalance = MoneyAmount(minorUnits = rawMinor, currency = currency.code),
                        asOfDate = asOfDate,
                    )
                }
        }

    suspend fun getRawBalancesForAccounts(
        accountIds: Set<AccountId>,
        asOfDate: HouseholdDate? = null,
    ): AppResult<List<AccountRawBalance>> {
        if (accountIds.isEmpty()) {
            return AppResult.Success(emptyList())
        }
        return loadBatchContextForAccounts(accountIds, asOfDate).flatMap { context ->
            buildRawBalances(context = context, asOfDate = asOfDate)
        }
    }

    suspend fun getPositionsForAccounts(
        accountIds: Set<AccountId>,
        asOfDate: HouseholdDate? = null,
    ): AppResult<List<AccountPosition>> {
        if (accountIds.isEmpty()) {
            return AppResult.Success(emptyList())
        }
        return loadBatchContextForAccounts(accountIds, asOfDate).flatMap { context ->
            buildPositions(context = context, asOfDate = asOfDate)
        }
    }

    suspend fun getAllRawBalances(asOfDate: HouseholdDate? = null): AppResult<List<AccountRawBalance>> =
        loadBatchContextForAllAccounts(asOfDate).flatMap { context ->
            buildRawBalances(context = context, asOfDate = asOfDate)
        }

    suspend fun getAllPositions(asOfDate: HouseholdDate? = null): AppResult<List<AccountPosition>> =
        loadBatchContextForAllAccounts(asOfDate).flatMap { context ->
            buildPositions(context = context, asOfDate = asOfDate)
        }

    private suspend fun loadAccountAndCurrency(accountId: AccountId): AppResult<Pair<Account, Currency>> =
        accounts.get(accountId).flatMap { account ->
            if (account == null) {
                AppResult.Failure(
                    AppError.NotFound(
                        entityKind = "Account",
                        identifier = accountId.value,
                        message = "Account '${accountId.value}' does not exist.",
                    ),
                )
            } else {
                currencies.get(account.currencyId).flatMap { currency ->
                    if (currency == null) {
                        AppResult.Failure(
                            AppError.NotFound(
                                entityKind = "Currency",
                                identifier = account.currencyId.value,
                                message = "Currency '${account.currencyId.value}' does not exist.",
                            ),
                        )
                    } else {
                        AppResult.Success(account to currency)
                    }
                }
            }
        }

    private suspend fun loadBatchContextForAccounts(
        accountIds: Set<AccountId>,
        asOfDate: HouseholdDate?,
    ): AppResult<BatchBalanceContext> =
        accounts.listByIds(accountIds).flatMap { loadedAccounts ->
            val foundIds = loadedAccounts.map { account -> account.id }.toSet()
            val missingId = accountIds.firstOrNull { requestedId -> requestedId !in foundIds }
            if (missingId != null) {
                AppResult.Failure(
                    AppError.NotFound(
                        entityKind = "Account",
                        identifier = missingId.value,
                        message = "Account '${missingId.value}' does not exist.",
                    ),
                )
            } else {
                currencies.listAll().flatMap { allCurrencies ->
                    transactions.selectRawBalancesMinorForAccounts(accountIds, asOfDate).map { sumsByAccount ->
                        BatchBalanceContext(
                            accounts = loadedAccounts,
                            currenciesById = allCurrencies.associateBy { currency -> currency.id },
                            sumsByAccount = sumsByAccount,
                        )
                    }
                }
            }
        }

    private suspend fun loadBatchContextForAllAccounts(asOfDate: HouseholdDate?): AppResult<BatchBalanceContext> =
        accounts.listAll().flatMap { loadedAccounts ->
            if (loadedAccounts.isEmpty()) {
                AppResult.Success(
                    BatchBalanceContext(
                        accounts = emptyList(),
                        currenciesById = emptyMap(),
                        sumsByAccount = emptyMap(),
                    ),
                )
            } else {
                currencies.listAll().flatMap { allCurrencies ->
                    transactions.selectRawBalancesMinorForAllAccounts(asOfDate).map { sumsByAccount ->
                        BatchBalanceContext(
                            accounts = loadedAccounts,
                            currenciesById = allCurrencies.associateBy { currency -> currency.id },
                            sumsByAccount = sumsByAccount,
                        )
                    }
                }
            }
        }

    private fun buildRawBalances(
        context: BatchBalanceContext,
        asOfDate: HouseholdDate?,
    ): AppResult<List<AccountRawBalance>> {
        val result = ArrayList<AccountRawBalance>(context.accounts.size)
        for (account in context.accounts) {
            val currency =
                context.currenciesById[account.currencyId]
                    ?: return AppResult.Failure(
                        AppError.NotFound(
                            entityKind = "Currency",
                            identifier = account.currencyId.value,
                            message = "Currency '${account.currencyId.value}' does not exist.",
                        ),
                    )
            val rawMinor = context.sumsByAccount[account.id] ?: 0L
            result.add(
                AccountRawBalance(
                    accountId = account.id,
                    amount = MoneyAmount(minorUnits = rawMinor, currency = currency.code),
                    asOfDate = asOfDate,
                ),
            )
        }
        return AppResult.Success(result)
    }

    private fun buildPositions(
        context: BatchBalanceContext,
        asOfDate: HouseholdDate?,
    ): AppResult<List<AccountPosition>> {
        val result = ArrayList<AccountPosition>(context.accounts.size)
        for (account in context.accounts) {
            val currency =
                context.currenciesById[account.currencyId]
                    ?: return AppResult.Failure(
                        AppError.NotFound(
                            entityKind = "Currency",
                            identifier = account.currencyId.value,
                            message = "Currency '${account.currencyId.value}' does not exist.",
                        ),
                    )
            val rawMinor = context.sumsByAccount[account.id] ?: 0L
            when (
                val positionResult =
                    AccountPosition.fromRaw(
                        accountId = account.id,
                        classification = account.classification,
                        rawBalance = MoneyAmount(minorUnits = rawMinor, currency = currency.code),
                        asOfDate = asOfDate,
                    )
            ) {
                is AppResult.Success -> result.add(positionResult.value)
                is AppResult.Failure -> return positionResult
            }
        }
        return AppResult.Success(result)
    }

    private data class BatchBalanceContext(
        val accounts: List<Account>,
        val currenciesById: Map<CurrencyId, Currency>,
        val sumsByAccount: Map<AccountId, Long>,
    )
}

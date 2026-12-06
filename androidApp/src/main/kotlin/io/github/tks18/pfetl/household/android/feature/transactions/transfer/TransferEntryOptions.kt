package io.github.tks18.pfetl.household.android.feature.transactions.transfer

import io.github.tks18.pfetl.household.feature.accounts.application.AccountBalanceService
import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountReadRepository
import io.github.tks18.pfetl.household.feature.accounts.domain.Account
import io.github.tks18.pfetl.household.feature.currency.application.port.CurrencyReadRepository
import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.fold

internal suspend fun loadTransferEntryOptions(
    accounts: AccountReadRepository,
    currencies: CurrencyReadRepository,
    accountBalances: AccountBalanceService,
): AppResult<TransferEntryOptions> {
    val activeCurrencyList =
        currencies
            .listActive()
            .fold({ it }, { return AppResult.Failure(it) })
            .filter { it.isActive }
    val activeCurrencies = activeCurrencyList.associateBy { it.id }

    val selectableAccounts =
        accounts
            .listSelectable()
            .fold({ it }, { return AppResult.Failure(it) })
            .asSequence()
            .filter { it.isSelectableForNewActivity && activeCurrencies.containsKey(it.currencyId) }
            .sortedWith(compareBy<Account> { it.sortOrder }.thenBy { it.normalizedName })
            .toList()

    val accountIds = selectableAccounts.map { it.id }.toSet()
    val rawBalances =
        if (accountIds.isEmpty()) {
            emptyMap()
        } else {
            accountBalances
                .getRawBalancesForAccounts(accountIds)
                .fold({ it }, { return AppResult.Failure(it) })
                .associateBy { it.accountId }
        }

    val options =
        selectableAccounts.mapNotNull { account ->
            val currency = activeCurrencies[account.currencyId] ?: return@mapNotNull null
            val rawBalance =
                rawBalances[account.id]?.amount
                    ?: MoneyAmount(minorUnits = 0L, currency = currency.code)
            account.toTransferOption(currency = currency, rawBalance = rawBalance)
        }

    return AppResult.Success(TransferEntryOptions(accounts = options))
}

private fun Account.toTransferOption(
    currency: Currency,
    rawBalance: MoneyAmount,
): TransferAccountOption =
    TransferAccountOption(
        id = id,
        name = name,
        currencyId = currency.id,
        currencyCode = currency.code,
        currencySymbol = currency.symbol,
        decimalScale = currency.decimalScale,
        classification = classification,
        includeInTotals = includeInTotals,
        rawBalance = rawBalance,
    )

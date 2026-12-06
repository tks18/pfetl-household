package io.github.tks18.pfetl.household.android.feature.transactions.transfer

import androidx.compose.runtime.Immutable
import io.github.tks18.pfetl.household.feature.accounts.application.AccountBalanceService
import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountReadRepository
import io.github.tks18.pfetl.household.feature.accounts.domain.Account
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.currency.application.port.CurrencyReadRepository
import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.feature.transactions.application.port.TransferRepository
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferExchangeFact
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferPairId
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.result.fold
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate

@Immutable
internal data class TransferEditSeed(
    val transferPairId: TransferPairId,
    val sourceAccountId: AccountId,
    val destinationAccountId: AccountId,
    val sourceAccountName: String = "",
    val destinationAccountName: String = "",
    val sourceEnteredMinorUnits: Long,
    val sourceDecimalScale: Int,
    val destinationEnteredMinorUnits: Long,
    val destinationDecimalScale: Int,
    val financialDate: HouseholdDate,
    val occurredAt: EpochMillis?,
    val updatedAt: EpochMillis,
    val exchangeFact: TransferExchangeFact?,
)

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

internal suspend fun loadTransferForEdit(
    pairId: TransferPairId,
    transfers: TransferRepository,
    currencies: CurrencyReadRepository,
    accounts: AccountReadRepository,
): AppResult<TransferEditSeed?> {
    val persisted =
        transfers
            .getPair(pairId)
            .fold({ it }, { return AppResult.Failure(it) })
            ?: return AppResult.Success(null)
    if (persisted.isVoided) {
        return AppResult.Failure(
            AppError.Validation(
                field = "status",
                reason = ValidationReason.INVALID_STATE,
                message = "This transfer has already been deleted.",
            ),
        )
    }
    val sourceAccount =
        accounts
            .get(persisted.outLeg.accountId)
            .fold({ it }, { return AppResult.Failure(it) })
    val destinationAccount =
        accounts
            .get(persisted.inLeg.accountId)
            .fold({ it }, { return AppResult.Failure(it) })
    val sourceCurrency =
        currencies
            .get(persisted.outLeg.currencyId)
            .fold({ it }, { return AppResult.Failure(it) })
            ?: return AppResult.Failure(
                AppError.NotFound(
                    entityKind = "Currency",
                    identifier = persisted.outLeg.currencyId.value,
                    message = "Currency '${persisted.outLeg.currencyId.value}' does not exist.",
                ),
            )
    val destinationCurrency =
        currencies
            .get(persisted.inLeg.currencyId)
            .fold({ it }, { return AppResult.Failure(it) })
            ?: return AppResult.Failure(
                AppError.NotFound(
                    entityKind = "Currency",
                    identifier = persisted.inLeg.currencyId.value,
                    message = "Currency '${persisted.inLeg.currencyId.value}' does not exist.",
                ),
            )
    return AppResult.Success(
        TransferEditSeed(
            transferPairId = persisted.pair.id,
            sourceAccountId = persisted.outLeg.accountId,
            destinationAccountId = persisted.inLeg.accountId,
            sourceAccountName = sourceAccount?.name.orEmpty(),
            destinationAccountName = destinationAccount?.name.orEmpty(),
            sourceEnteredMinorUnits = persisted.outLeg.enteredMinorUnits,
            sourceDecimalScale = sourceCurrency.decimalScale,
            destinationEnteredMinorUnits = persisted.inLeg.enteredMinorUnits,
            destinationDecimalScale = destinationCurrency.decimalScale,
            financialDate = persisted.outLeg.financialDate,
            occurredAt = persisted.outLeg.occurredAt,
            updatedAt = persisted.pair.updatedAt,
            exchangeFact = persisted.exchangeFact,
        ),
    )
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

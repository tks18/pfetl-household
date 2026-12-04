package io.github.tks18.pfetl.household.feature.transactions.application

import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountReadRepository
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.currency.application.port.CurrencyReadRepository
import io.github.tks18.pfetl.household.feature.transactions.application.port.TransactionRepository
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionId
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionRecord
import io.github.tks18.pfetl.household.feature.transactions.domain.nextTransactionId
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.result.flatMap
import io.github.tks18.pfetl.household.foundation.result.map
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate

/**
 * Explicit command to record an account's initial opening balance in canonical raw book sign.
 */
data class SetOpeningBalanceCommand(
    val accountId: AccountId,
    val financialDate: HouseholdDate,
    val rawBookBalance: MoneyAmount,
    val occurredAt: EpochMillis? = null,
)

/**
 * Explicit command to update an existing opening balance while preserving [TransactionId] and currency.
 */
data class EditOpeningBalanceCommand(
    val accountId: AccountId,
    val financialDate: HouseholdDate,
    val rawBookBalance: MoneyAmount,
    val transactionId: TransactionId? = null,
    val occurredAt: EpochMillis? = null,
)

/**
 * Explicit use case to persist the single canonical `OPENING_BALANCE` ledger record for an active [Account].
 *
 * Requires an active account (`visibleInSelectors` and `includeInTotals` do not restrict eligibility),
 * enforces exact account currency matching, and never flips canonical raw ledger signs by classification.
 */
class SetOpeningBalanceUseCase(
    private val transactions: TransactionRepository,
    private val accounts: AccountReadRepository,
    private val currencies: CurrencyReadRepository,
    private val idGenerator: IdGenerator,
    private val clock: HouseholdClock,
) {
    suspend operator fun invoke(command: SetOpeningBalanceCommand): AppResult<TransactionRecord> =
        accounts
            .get(command.accountId)
            .flatMap { account ->
                when (account) {
                    null ->
                        AppResult.Failure(
                            AppError.NotFound(
                                entityKind = "Account",
                                identifier = command.accountId.value,
                                message = "Account '${command.accountId.value}' does not exist.",
                            ),
                        )

                    else -> account.requireActiveForNewFinancialActivity(field = "accountId")
                }
            }.flatMap { account ->
                currencies.get(account.currencyId).flatMap { currency ->
                    when {
                        currency == null ->
                            AppResult.Failure(
                                AppError.NotFound(
                                    entityKind = "Currency",
                                    identifier = account.currencyId.value,
                                    message = "Currency '${account.currencyId.value}' does not exist.",
                                ),
                            )

                        currency.code != command.rawBookBalance.currency ->
                            AppResult.Failure(
                                AppError.Validation(
                                    field = "rawBookBalance",
                                    reason = ValidationReason.INVALID_STATE,
                                    message =
                                        "Opening balance currency '${command.rawBookBalance.currency.value}' " +
                                            "does not match account currency '${currency.code.value}'.",
                                ),
                            )

                        else -> {
                            val now = clock.now()
                            val id = idGenerator.nextTransactionId()
                            TransactionRecord
                                .createOpeningBalance(
                                    id = id,
                                    financialDate = command.financialDate,
                                    occurredAt = command.occurredAt,
                                    accountId = account.id,
                                    currencyId = account.currencyId,
                                    rawBookBalance = command.rawBookBalance,
                                    createdAt = now,
                                    updatedAt = now,
                                ).flatMap { record ->
                                    transactions.insertOpeningBalance(record).map { record }
                                }
                        }
                    }
                }
            }
}

/**
 * Explicit use case to update an existing `OPENING_BALANCE` ledger record in-place while preserving
 * [TransactionId], [AccountId], and [CurrencyId]. Rejects edits on archived accounts.
 */
class EditOpeningBalanceUseCase(
    private val transactions: TransactionRepository,
    private val accounts: AccountReadRepository,
    private val currencies: CurrencyReadRepository,
    private val clock: HouseholdClock,
) {
    suspend operator fun invoke(command: EditOpeningBalanceCommand): AppResult<TransactionRecord> =
        accounts
            .get(command.accountId)
            .flatMap { account ->
                when (account) {
                    null ->
                        AppResult.Failure(
                            AppError.NotFound(
                                entityKind = "Account",
                                identifier = command.accountId.value,
                                message = "Account '${command.accountId.value}' does not exist.",
                            ),
                        )

                    else -> account.requireActiveForNewFinancialActivity(field = "accountId")
                }
            }.flatMap { account ->
                currencies.get(account.currencyId).flatMap { currency ->
                    when {
                        currency == null ->
                            AppResult.Failure(
                                AppError.NotFound(
                                    entityKind = "Currency",
                                    identifier = account.currencyId.value,
                                    message = "Currency '${account.currencyId.value}' does not exist.",
                                ),
                            )

                        currency.code != command.rawBookBalance.currency ->
                            AppResult.Failure(
                                AppError.Validation(
                                    field = "rawBookBalance",
                                    reason = ValidationReason.INVALID_STATE,
                                    message =
                                        "Opening balance currency '${command.rawBookBalance.currency.value}' " +
                                            "does not match account currency '${currency.code.value}'.",
                                ),
                            )

                        else ->
                            transactions.updateOpeningBalancePreservingId(
                                accountId = command.accountId,
                                expectedTransactionId = command.transactionId,
                                financialDate = command.financialDate,
                                occurredAt = command.occurredAt,
                                rawBookBalance = command.rawBookBalance,
                                updatedAt = clock.now(),
                            )
                    }
                }
            }
}

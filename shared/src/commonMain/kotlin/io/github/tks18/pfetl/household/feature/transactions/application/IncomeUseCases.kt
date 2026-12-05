package io.github.tks18.pfetl.household.feature.transactions.application

import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountReadRepository
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.categories.application.port.CategoryReadRepository
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryId
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryKind
import io.github.tks18.pfetl.household.feature.currency.application.port.CurrencyReadRepository
import io.github.tks18.pfetl.household.feature.transactions.application.port.TransactionRepository
import io.github.tks18.pfetl.household.feature.transactions.domain.CanonicalTransactionPolicy
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionId
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionKind
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionPolicy
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionRecord
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionStatus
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
 * Explicit command to create and post a canonical user-entered `INCOME` transaction.
 */
data class CreateIncomeCommand(
    val accountId: AccountId,
    val categoryId: CategoryId,
    val amount: MoneyAmount,
    val financialDate: HouseholdDate,
    val occurredAt: EpochMillis? = null,
)

/**
 * Stable identifier result returned only after the transaction commits successfully.
 */
data class CreatedTransaction(
    val transactionId: TransactionId,
)

/**
 * Canonical application use case for creating a `POSTED` `INCOME` transaction.
 *
 * Resolves account/currency/category state, enforces user-entry selector eligibility,
 * delegates sign/delta derivation strictly to [TransactionPolicy], stamps ID and timestamps
 * from injected ports, and returns [CreatedTransaction] only after atomic persistence succeeds.
 */
class CreateIncomeUseCase(
    private val transactions: TransactionRepository,
    private val accounts: AccountReadRepository,
    private val currencies: CurrencyReadRepository,
    private val categories: CategoryReadRepository,
    private val idGenerator: IdGenerator,
    private val clock: HouseholdClock,
    private val policy: TransactionPolicy = CanonicalTransactionPolicy,
) {
    suspend operator fun invoke(command: CreateIncomeCommand): AppResult<CreatedTransaction> =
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

                    else -> account.requireSelectableForNewUserEntry(field = "accountId")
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

                        currency.code != command.amount.currency ->
                            AppResult.Failure(
                                AppError.Validation(
                                    field = "enteredAmount",
                                    reason = ValidationReason.INVALID_STATE,
                                    message =
                                        "Transaction currency '${command.amount.currency.value}' does not match " +
                                            "account currency '${currency.code.value}'.",
                                ),
                            )

                        else ->
                            categories.get(command.categoryId).flatMap { category ->
                                when (category) {
                                    null ->
                                        AppResult.Failure(
                                            AppError.NotFound(
                                                entityKind = "Category",
                                                identifier = command.categoryId.value,
                                                message = "Category '${command.categoryId.value}' does not exist.",
                                            ),
                                        )

                                    else ->
                                        category
                                            .requireSelectableForNewUserEntry(
                                                expectedKind = CategoryKind.INCOME,
                                                field = "categoryId",
                                            ).flatMap { validCategory ->
                                                policy
                                                    .validateAndDerive(
                                                        kind = TransactionKind.INCOME,
                                                        enteredAmount = command.amount,
                                                        account = account,
                                                        accountCurrency = currency,
                                                        category = validCategory,
                                                    ).flatMap { semantics ->
                                                        val now = clock.now()
                                                        val id = idGenerator.nextTransactionId()
                                                        val record =
                                                            TransactionRecord(
                                                                id = id,
                                                                kind = TransactionKind.INCOME,
                                                                status = TransactionStatus.POSTED,
                                                                financialDate = command.financialDate,
                                                                occurredAt = command.occurredAt,
                                                                accountId = account.id,
                                                                currencyId = account.currencyId,
                                                                categoryId = validCategory.id,
                                                                enteredMinorUnits = command.amount.minorUnits,
                                                                accountDeltaMinor = semantics.accountDeltaMinor,
                                                                createdAt = now,
                                                                updatedAt = now,
                                                                voidedAt = null,
                                                            )
                                                        transactions.insert(record).map {
                                                            CreatedTransaction(transactionId = record.id)
                                                        }
                                                    }
                                            }
                                }
                            }
                    }
                }
            }
}

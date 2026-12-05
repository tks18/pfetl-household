package io.github.tks18.pfetl.household.feature.transactions.application

import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountReadRepository
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.categories.application.port.CategoryReadRepository
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryId
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryKind
import io.github.tks18.pfetl.household.feature.currency.application.port.CurrencyReadRepository
import io.github.tks18.pfetl.household.feature.transactions.application.port.TransactionRepository
import io.github.tks18.pfetl.household.feature.transactions.domain.CanonicalTransactionPolicy
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionPolicy
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate

/**
 * A signed expense in the account's currency. A negative amount records a rebate or correction.
 *
 * Expense analytics and budgets use the signed entered amount. Account balances use its checked negation.
 */
data class CreateExpenseCommand(
    val accountId: AccountId,
    val categoryId: CategoryId,
    val amount: MoneyAmount,
    val financialDate: HouseholdDate,
    val occurredAt: EpochMillis? = null,
)

/** Posts a non-zero expense using the canonical transaction policy and ledger. */
class CreateExpenseUseCase(
    transactions: TransactionRepository,
    accounts: AccountReadRepository,
    currencies: CurrencyReadRepository,
    categories: CategoryReadRepository,
    idGenerator: IdGenerator,
    clock: HouseholdClock,
    policy: TransactionPolicy = CanonicalTransactionPolicy,
) {
    private val postTransaction =
        PostCategorizedTransaction(transactions, accounts, currencies, categories, idGenerator, clock, policy)

    suspend operator fun invoke(command: CreateExpenseCommand): AppResult<CreatedTransaction> {
        if (command.amount.minorUnits == 0L) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "enteredAmountMinor",
                    reason = ValidationReason.OUT_OF_RANGE,
                    message = "Expense entered amount must be non-zero.",
                ),
            )
        }

        return postTransaction(
            categoryKind = CategoryKind.EXPENSE,
            accountId = command.accountId,
            categoryId = command.categoryId,
            amount = command.amount,
            financialDate = command.financialDate,
            occurredAt = command.occurredAt,
        )
    }
}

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
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate

/**
 * Explicit command to create a signed expense (positive spend or negative rebate/correction),
 * either directly in the account's currency or settled from a foreign currency.
 *
 * Expense analytics and budgets use the signed settled account-currency amount (and retain any
 * foreign-currency amount/rate provenance in `TransactionExchangeFact`). Account balances use its
 * checked negation.
 */
data class CreateExpenseCommand(
    val accountId: AccountId,
    val categoryId: CategoryId,
    val amountSpec: CategorizedAmountSpec,
    val financialDate: HouseholdDate,
    val occurredAt: EpochMillis? = null,
) {
    constructor(
        accountId: AccountId,
        categoryId: CategoryId,
        amount: MoneyAmount,
        financialDate: HouseholdDate,
        occurredAt: EpochMillis? = null,
    ) : this(
        accountId = accountId,
        categoryId = categoryId,
        amountSpec = CategorizedAmountSpec.AccountCurrency(amount),
        financialDate = financialDate,
        occurredAt = occurredAt,
    )
}

/** Posts a non-zero same-currency or cross-currency expense using canonical policy and ledger. */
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

    suspend operator fun invoke(command: CreateExpenseCommand): AppResult<CreatedTransaction> =
        postTransaction(
            categoryKind = CategoryKind.EXPENSE,
            accountId = command.accountId,
            categoryId = command.categoryId,
            amountSpec = command.amountSpec,
            financialDate = command.financialDate,
            occurredAt = command.occurredAt,
        )
}

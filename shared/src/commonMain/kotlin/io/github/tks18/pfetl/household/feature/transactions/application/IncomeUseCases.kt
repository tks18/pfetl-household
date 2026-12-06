package io.github.tks18.pfetl.household.feature.transactions.application

import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountReadRepository
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.categories.application.port.CategoryReadRepository
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryId
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryKind
import io.github.tks18.pfetl.household.feature.currency.application.port.CurrencyReadRepository
import io.github.tks18.pfetl.household.feature.transactions.application.port.TransactionRepository
import io.github.tks18.pfetl.household.feature.transactions.domain.CanonicalTransactionPolicy
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionExchangeFact
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionId
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionPolicy
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate

/**
 * Explicit command to create and post a canonical user-entered `INCOME` transaction,
 * supporting both account-currency and cross-currency inflows/corrections.
 */
data class CreateIncomeCommand(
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

/**
 * Stable identifier and optional cross-currency exchange provenance returned only after the
 * transaction commits successfully.
 */
data class CreatedTransaction(
    val transactionId: TransactionId,
    val exchangeFact: TransactionExchangeFact? = null,
)

/**
 * Canonical application use case for creating a `POSTED` `INCOME` transaction.
 *
 * Resolves account/currency/category state, enforces user-entry selector eligibility,
 * resolves any cross-currency specification into settled account-currency minor units + immutable
 * [TransactionExchangeFact], delegates sign/delta derivation strictly to [TransactionPolicy],
 * stamps ID and timestamps from injected ports, and returns [CreatedTransaction] only after
 * atomic persistence succeeds.
 */
class CreateIncomeUseCase(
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

    suspend operator fun invoke(command: CreateIncomeCommand): AppResult<CreatedTransaction> =
        postTransaction(
            categoryKind = CategoryKind.INCOME,
            accountId = command.accountId,
            categoryId = command.categoryId,
            amountSpec = command.amountSpec,
            financialDate = command.financialDate,
            occurredAt = command.occurredAt,
        )
}

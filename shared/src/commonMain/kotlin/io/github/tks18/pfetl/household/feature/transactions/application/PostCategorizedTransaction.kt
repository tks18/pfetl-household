package io.github.tks18.pfetl.household.feature.transactions.application

import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountReadRepository
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.categories.application.port.CategoryReadRepository
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryId
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryKind
import io.github.tks18.pfetl.household.feature.currency.application.port.CurrencyReadRepository
import io.github.tks18.pfetl.household.feature.transactions.application.port.TransactionRepository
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
import io.github.tks18.pfetl.household.foundation.result.fold
import io.github.tks18.pfetl.household.foundation.result.map
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate

/** Shared posting flow for income and expense after their entry-specific checks. */
internal class PostCategorizedTransaction(
    private val transactions: TransactionRepository,
    private val accounts: AccountReadRepository,
    private val currencies: CurrencyReadRepository,
    private val categories: CategoryReadRepository,
    private val idGenerator: IdGenerator,
    private val clock: HouseholdClock,
    private val policy: TransactionPolicy,
) {
    suspend operator fun invoke(
        categoryKind: CategoryKind,
        accountId: AccountId,
        categoryId: CategoryId,
        amount: MoneyAmount,
        financialDate: HouseholdDate,
        occurredAt: EpochMillis?,
    ): AppResult<CreatedTransaction> {
        val account =
            accounts.get(accountId).fold({ it }, { return AppResult.Failure(it) })
                ?: return AppResult.Failure(
                    AppError.NotFound(
                        entityKind = "Account",
                        identifier = accountId.value,
                        message = "Account '${accountId.value}' does not exist.",
                    ),
                )
        val accountEligibility = account.requireSelectableForNewUserEntry(field = "accountId")
        if (accountEligibility is AppResult.Failure) return accountEligibility

        val currency =
            currencies.get(account.currencyId).fold({ it }, { return AppResult.Failure(it) })
                ?: return AppResult.Failure(
                    AppError.NotFound(
                        entityKind = "Currency",
                        identifier = account.currencyId.value,
                        message = "Currency '${account.currencyId.value}' does not exist.",
                    ),
                )
        if (currency.code != amount.currency) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "enteredAmount",
                    reason = ValidationReason.INVALID_STATE,
                    message =
                        "Transaction currency '${amount.currency.value}' does not match " +
                            "account currency '${currency.code.value}'.",
                ),
            )
        }

        val category =
            categories.get(categoryId).fold({ it }, { return AppResult.Failure(it) })
                ?: return AppResult.Failure(
                    AppError.NotFound(
                        entityKind = "Category",
                        identifier = categoryId.value,
                        message = "Category '${categoryId.value}' does not exist.",
                    ),
                )
        val categoryEligibility =
            category.requireSelectableForNewUserEntry(expectedKind = categoryKind, field = "categoryId")
        if (categoryEligibility is AppResult.Failure) return categoryEligibility

        val kind =
            when (categoryKind) {
                CategoryKind.INCOME -> TransactionKind.INCOME
                CategoryKind.EXPENSE -> TransactionKind.EXPENSE
            }
        val semantics =
            policy
                .validateAndDerive(
                    kind = kind,
                    enteredAmount = amount,
                    account = account,
                    accountCurrency = currency,
                    category = category,
                ).fold({ it }, { return AppResult.Failure(it) })
        val now = clock.now()
        val record =
            TransactionRecord(
                id = idGenerator.nextTransactionId(),
                kind = kind,
                status = TransactionStatus.POSTED,
                financialDate = financialDate,
                occurredAt = occurredAt,
                accountId = account.id,
                currencyId = account.currencyId,
                categoryId = category.id,
                enteredMinorUnits = amount.minorUnits,
                accountDeltaMinor = semantics.accountDeltaMinor,
                createdAt = now,
                updatedAt = now,
            )
        return transactions.insert(record).map { CreatedTransaction(transactionId = record.id) }
    }
}

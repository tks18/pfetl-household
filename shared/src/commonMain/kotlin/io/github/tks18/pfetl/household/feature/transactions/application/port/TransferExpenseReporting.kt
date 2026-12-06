package io.github.tks18.pfetl.household.feature.transactions.application.port

import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.accounts.domain.TransferExpensePolicy
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate

/** Signed ordinary expense and separately classified outbound transfer totals in one currency. */
data class ExpenseReportingTotal(
    val ordinaryExpenses: MoneyAmount,
    val expenseLikeTransfers: MoneyAmount,
)

interface TransferExpenseReporting {
    suspend fun getPolicy(accountId: AccountId): AppResult<TransferExpensePolicy?>

    /** Inclusive financial date range. Transfer values are expressed in their source currency. */
    suspend fun expenseTotals(
        startDate: HouseholdDate,
        endDate: HouseholdDate,
    ): AppResult<List<ExpenseReportingTotal>>
}

interface TransferExpensePolicyRepository : TransferExpenseReporting {
    suspend fun setPolicy(
        accountId: AccountId,
        policy: TransferExpensePolicy,
    ): AppResult<Unit>
}

package io.github.tks18.pfetl.household.feature.transactions.data

import app.cash.sqldelight.db.SqlDriver
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountBehavior
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountClassification
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.accounts.domain.TransferExpensePolicy
import io.github.tks18.pfetl.household.feature.accounts.domain.TransferExpensePurpose
import io.github.tks18.pfetl.household.feature.transactions.application.port.ExpenseReportingTotal
import io.github.tks18.pfetl.household.feature.transactions.application.port.TransferExpensePolicyRepository
import io.github.tks18.pfetl.household.feature.transactions.application.port.TransferExpenseReporting
import io.github.tks18.pfetl.household.foundation.concurrency.AppDispatchers
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import io.github.tks18.pfetl.household.infrastructure.database.household.generated.HouseholdDatabase
import io.github.tks18.pfetl.household.infrastructure.database.runDatabaseCall
import kotlinx.coroutines.withContext

internal class SqlDelightTransferExpenseReporting(
    driver: SqlDriver,
    private val dispatchers: AppDispatchers,
) : TransferExpenseReporting {
    private val queries = HouseholdDatabase(driver).transferExpenseReportingQueries

    override suspend fun getPolicy(accountId: AccountId): AppResult<TransferExpensePolicy?> =
        withContext(dispatchers.io) {
            runDatabaseCall("transferExpense.getPolicy") {
                queries.selectPolicy(accountId.value).executeAsOneOrNull()?.let {
                    TransferExpensePolicy(
                        purpose = TransferExpensePurpose.valueOf(it.purpose),
                        enabled = it.enabled == 1L,
                    )
                }
            }
        }

    override suspend fun expenseTotals(
        startDate: HouseholdDate,
        endDate: HouseholdDate,
    ): AppResult<List<ExpenseReportingTotal>> {
        if (endDate < startDate) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "endDate",
                    reason = ValidationReason.OUT_OF_RANGE,
                    message = "Expense report end date must not precede its start date.",
                ),
            )
        }
        return withContext(dispatchers.io) {
            runDatabaseCall("transferExpense.expenseTotals") {
                queries
                    .selectExpenseTotals(startDate.toIsoString(), endDate.toIsoString())
                    .executeAsList()
                    .map {
                        val currency = CurrencyCode.fromTrusted(it.currency_code)
                        ExpenseReportingTotal(
                            ordinaryExpenses = MoneyAmount(requireNotNull(it.expense_minor), currency),
                            expenseLikeTransfers = MoneyAmount(requireNotNull(it.transfer_minor), currency),
                        )
                    }
            }
        }
    }
}

internal class SqlDelightTransferExpensePolicyRepository(
    driver: SqlDriver,
    private val dispatchers: AppDispatchers,
) : TransferExpensePolicyRepository,
    TransferExpenseReporting by SqlDelightTransferExpenseReporting(driver, dispatchers) {
    private val database = HouseholdDatabase(driver)

    override suspend fun setPolicy(
        accountId: AccountId,
        policy: TransferExpensePolicy,
    ): AppResult<Unit> =
        withContext(dispatchers.io) {
            runTransactionWriteCallWithResult(
                operation = "transferExpense.setPolicy",
                transactionId = null,
                accountId = accountId,
            ) {
                database.transactionWithResult {
                    val account =
                        database.accountQueries.selectAccountById(accountId.value).executeAsOneOrNull()
                            ?: rollback(
                                AppResult.Failure(
                                    AppError.NotFound("Account", accountId.value, "Account does not exist."),
                                ),
                            )
                    val classification = AccountClassification.valueOf(account.classification)
                    val behavior = AccountBehavior.valueOf(account.behavior)
                    if (!policy.purpose.supports(classification, behavior)) {
                        rollback(
                            AppResult.Failure(
                                AppError.Validation(
                                    field = "purpose",
                                    reason = ValidationReason.INVALID_STATE,
                                    message = "This account cannot use the selected transfer expense purpose.",
                                ),
                            ),
                        )
                    }
                    database.transferExpenseReportingQueries.savePolicy(
                        accountId = accountId.value,
                        purpose = policy.purpose.name,
                        enabled = if (policy.enabled) 1L else 0L,
                    )
                    AppResult.Success(Unit)
                }
            }
        }
}

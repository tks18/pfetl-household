package io.github.tks18.pfetl.household.android.debug

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.tks18.pfetl.household.android.di.AndroidAppGraph
import io.github.tks18.pfetl.household.android.feature.transactions.expense.loadExpenseEntryOptions
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryKind
import io.github.tks18.pfetl.household.feature.transactions.application.CreateIncomeCommand
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.infrastructure.database.DatabaseKind
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DemoLedgerTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun preparesRealEntryOptionsBalancesAndPairedTransfer() =
        runBlocking {
            val ledger = DemoLedger(context, temporaryFolder.newFolder())
            ledger.prepare()
            val graph = ledger.createGraph()

            graph.openTransactionSession().success().use { session ->
                val expenseOptions =
                    loadExpenseEntryOptions(session.accounts, session.currencies, session.categories).success()
                val incomeCategories = session.categories.listSelectableRoots(CategoryKind.INCOME).success()
                assertEquals(
                    setOf("Main Checking", "Cash Wallet", "Emergency Savings", "Travel Dollars", "Personal Loan"),
                    expenseOptions.accounts.map { it.name }.toSet(),
                )
                val travel = expenseOptions.accounts.single { it.name == "Travel Dollars" }
                assertFalse(travel.includeInTotals)
                assertEquals(CurrencyCode.fromTrusted("USD"), travel.currencyCode)
                assertEquals(
                    "Essentials",
                    expenseOptions.categories.single { it.name == "Groceries" }.parentName,
                )
                assertFalse(expenseOptions.categories.any { it.name == "Old Subscriptions" })
                assertEquals(
                    setOf("Salary", "Other Income"),
                    incomeCategories.map { it.name }.toSet(),
                )
                val pair = requireNotNull(session.transfers.getPair(demoTransferId).success())
                assertEquals(0L, pair.outLeg.accountDeltaMinor + pair.inLeg.accountDeltaMinor)
                val accounts = session.accounts.listSelectable().success()
                val accountsByName = accounts.associateBy { it.name }
                val checking = accountsByName.getValue("Main Checking")
                val loan = accountsByName.getValue("Personal Loan")
                val transactions = session.transactions
                assertEquals(6_580_000L, transactions.selectRawBalanceMinorForAccount(checking.id).success())
                assertEquals(-1_200_000L, transactions.selectRawBalanceMinorForAccount(loan.id).success())
            }
        }

    @Test
    fun reopeningPreservesManualEntriesAndResetLeavesRegularLedgerAlone() =
        runBlocking {
            val directory = temporaryFolder.newFolder()
            val ledger = DemoLedger(context, directory)
            val regular = AndroidAppGraph.create("test", applicationContext = context)
            val regularGroup =
                regular.openAccountGroupSession().success().use { session ->
                    session.createAccountGroup("Regular ledger", 0).success()
                }

            ledger.prepare()
            val demo = ledger.createGraph()
            assertNotEquals(
                regular.databaseDriverFactory?.databaseFilePath(DatabaseKind.HOUSEHOLD),
                demo.databaseDriverFactory?.databaseFilePath(DatabaseKind.HOUSEHOLD),
            )
            assertNotEquals(
                regular.databaseDriverFactory?.databaseFilePath(DatabaseKind.EVIDENCE),
                demo.databaseDriverFactory?.databaseFilePath(DatabaseKind.EVIDENCE),
            )
            val manualEntry =
                demo.openTransactionSession().success().use { session ->
                    val accounts = session.accounts.listSelectable().success()
                    val categories = session.categories.listSelectableRoots(CategoryKind.INCOME).success()
                    val account = accounts.single { it.name == "Main Checking" }
                    val category = categories.single { it.name == "Salary" }
                    session
                        .createIncome(
                            CreateIncomeCommand(
                                accountId = account.id,
                                categoryId = category.id,
                                amount = MoneyAmount(12_500L, CurrencyCode.fromTrusted("INR")),
                                financialDate = demo.clock.today(),
                            ),
                        ).success()
                }

            val reopened = DemoLedger(context, directory)
            reopened.prepare()
            val reopenedGraph = reopened.createGraph()
            reopenedGraph.openTransactionSession().success().use { session ->
                assertNotNull(session.transactions.get(manualEntry.transactionId).success())
                val accounts = session.accounts.listSelectable().success()
                assertEquals(5, accounts.size)
            }
            reopened.prepare(reset = true)
            reopenedGraph.openTransactionSession().success().use { session ->
                assertNull(session.transactions.get(manualEntry.transactionId).success())
                assertNotNull(session.transfers.getPair(demoTransferId).success())
            }
            regular.openAccountGroupSession().success().use { session ->
                val groups = session.accountGroups.listActive().success()
                assertEquals(listOf(regularGroup.id), groups.map { it.id })
            }
        }

    @Test
    fun recoversAnInterruptedFirstSeedBeforeOpeningTheLedger() =
        runBlocking {
            val ledger = DemoLedger(context, temporaryFolder.newFolder())
            val graph = ledger.createGraph()
            graph.openAccountGroupSession().success().use { session ->
                session.createAccountGroup("Interrupted fixture", 0).success()
            }

            ledger.prepare()

            graph.openAccountGroupSession().success().use { session ->
                val groups = session.accountGroups.listActive().success()
                assertEquals(setOf("Everyday", "Reserves"), groups.map { it.name }.toSet())
            }
            assertFalse(context.getDatabasePath(DatabaseKind.HOUSEHOLD.fileName).exists())
        }

    private fun <T> AppResult<T>.success(): T =
        when (this) {
            is AppResult.Success -> value
            is AppResult.Failure -> error(error.message)
        }
}

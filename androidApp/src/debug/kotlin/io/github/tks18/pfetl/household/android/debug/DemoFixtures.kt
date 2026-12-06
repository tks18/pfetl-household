package io.github.tks18.pfetl.household.android.debug

import io.github.tks18.pfetl.household.android.di.AndroidAppGraph
import io.github.tks18.pfetl.household.feature.accounts.domain.Account
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountBehavior
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountClassification
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryKind
import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyLifecycle
import io.github.tks18.pfetl.household.feature.currency.domain.ExchangeRateFact
import io.github.tks18.pfetl.household.feature.currency.domain.ExchangeRateId
import io.github.tks18.pfetl.household.feature.currency.domain.ExchangeRateSource
import io.github.tks18.pfetl.household.feature.currency.domain.SymbolPosition
import io.github.tks18.pfetl.household.feature.transactions.application.CreateExpenseCommand
import io.github.tks18.pfetl.household.feature.transactions.application.CreateIncomeCommand
import io.github.tks18.pfetl.household.feature.transactions.application.SetOpeningBalanceCommand
import io.github.tks18.pfetl.household.feature.transactions.data.TransactionWriteSession
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionId
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionKind
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionRecord
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionStatus
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferPair
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferPairId
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.ExactRate
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import java.time.LocalDate

private val inr = CurrencyCode.fromTrusted("INR")
private val usd = CurrencyCode.fromTrusted("USD")
private val rupeeId = CurrencyId.fromTrusted("d3300000-0000-4000-8000-000000000001")
private val dollarId = CurrencyId.fromTrusted("d3300000-0000-4000-8000-000000000002")
internal val demoTransferId = TransferPairId.fromTrusted("d3300000-0000-4000-8000-000000000004")

internal suspend fun seedDemoFixtures(graph: AndroidAppGraph) {
    val today = graph.clock.today()
    val localDate = LocalDate.of(today.year, today.month, today.dayOfMonth)
    val yesterday = localDate.minusDays(1).toHouseholdDate()
    val openingDate = localDate.minusDays(14).toHouseholdDate()

    graph.openCurrencySession().fixtureValue().use { session ->
        val rupees = Currency(rupeeId, inr, "Indian Rupee", "₹", 2, SymbolPosition.BEFORE, CurrencyLifecycle.ACTIVE, 0)
        val dollars = Currency(dollarId, usd, "US Dollar", "$", 2, SymbolPosition.BEFORE, CurrencyLifecycle.ACTIVE, 1)
        session.currencies.insert(rupees).fixtureValue()
        session.currencies.insert(dollars).fixtureValue()
    }
    graph.openExchangeRateSession().fixtureValue().use { session ->
        val rate =
            ExchangeRateFact(
                id = ExchangeRateId.fromTrusted("d3300000-0000-4000-8000-000000000003"),
                baseCurrencyId = dollarId,
                quoteCurrencyId = rupeeId,
                effectiveDate = openingDate,
                rate = ExactRate(unscaled = 85, scale = 0),
                source = ExchangeRateSource.MANUAL,
                createdAt = graph.clock.now(),
            )
        session.exchangeRates.insert(rate).fixtureValue()
    }

    val (everyday, reserves) =
        graph.openAccountGroupSession().fixtureValue().use { session ->
            session.createAccountGroup("Everyday", 0).fixtureValue() to
                session.createAccountGroup("Reserves", 1).fixtureValue()
        }
    val (checking, wallet, savings, travel, loan) =
        graph.openAccountSession().fixtureValue().use { session ->
            val asset = AccountClassification.ASSET
            val standard = AccountBehavior.STANDARD
            val checking =
                session.createAccount("Main Checking", everyday.id, rupeeId, asset, standard, 0).fixtureValue()
            val wallet = session.createAccount("Cash Wallet", everyday.id, rupeeId, asset, standard, 1).fixtureValue()
            val savings =
                session.createAccount("Emergency Savings", reserves.id, rupeeId, asset, standard, 0).fixtureValue()
            val travel =
                session.createAccount("Travel Dollars", reserves.id, dollarId, asset, standard, 1).fixtureValue()
            val excludedTravel = session.setAccountIncludeInTotals(travel.id, include = false).fixtureValue()
            listOf(
                checking,
                wallet,
                savings,
                excludedTravel,
                session
                    .createAccount("Personal Loan", reserves.id, rupeeId, AccountClassification.LIABILITY, standard, 2)
                    .fixtureValue(),
            )
        }

    val (salary, groceries, transport) =
        graph.openCategorySession().fixtureValue().use { session ->
            val salary = session.createCategory(CategoryKind.INCOME, "Salary").fixtureValue()
            session.createCategory(CategoryKind.INCOME, "Other Income", sortOrder = 1).fixtureValue()
            val essentials = session.createCategory(CategoryKind.EXPENSE, "Essentials").fixtureValue()
            val groceries =
                session.createCategory(CategoryKind.EXPENSE, "Groceries", parentId = essentials.id).fixtureValue()
            val transport =
                session
                    .createCategory(CategoryKind.EXPENSE, "Transport", parentId = essentials.id, sortOrder = 1)
                    .fixtureValue()
            session.createCategory(CategoryKind.EXPENSE, "Leisure", sortOrder = 1).fixtureValue()
            session
                .createCategory(CategoryKind.EXPENSE, "Old Subscriptions", sortOrder = 2, visibleInSelectors = false)
                .fixtureValue()
            Triple(salary, groceries, transport)
        }
    graph.openTagSession().fixtureValue().use { session ->
        session.createTag("Household").fixtureValue()
        session.createTag("Travel", sortOrder = 1).fixtureValue()
    }

    graph.openTransactionSession().fixtureValue().use { session ->
        for ((account, balance) in listOf(
            checking to MoneyAmount(2_500_000, inr),
            wallet to MoneyAmount(120_000, inr),
            savings to MoneyAmount(5_000_000, inr),
            travel to MoneyAmount(25_000, usd),
            loan to MoneyAmount(-1_200_000, inr),
        )) {
            session.setOpeningBalance(SetOpeningBalanceCommand(account.id, openingDate, balance)).fixtureValue()
        }
        val income = CreateIncomeCommand(checking.id, salary.id, MoneyAmount(4_500_000, inr), yesterday)
        session.createIncome(income).fixtureValue()

        val expenses =
            listOf(
                CreateExpenseCommand(checking.id, groceries.id, MoneyAmount(135_000, inr), yesterday),
                CreateExpenseCommand(checking.id, groceries.id, MoneyAmount(-15_000, inr), today),
                CreateExpenseCommand(wallet.id, transport.id, MoneyAmount(7_500, inr), today),
                CreateExpenseCommand(travel.id, transport.id, MoneyAmount(2_500, usd), today),
            )
        for (expense in expenses) {
            session.createExpense(expense).fixtureValue()
        }
        seedTransfer(graph, session, checking, savings, today)
    }
}

private suspend fun seedTransfer(
    graph: AndroidAppGraph,
    session: TransactionWriteSession,
    from: Account,
    to: Account,
    date: HouseholdDate,
) {
    val now = graph.clock.now()
    val amount = 300_000L
    val outLeg =
        TransactionRecord(
            id = TransactionId.fromTrusted("d3300000-0000-4000-8000-000000000005"),
            kind = TransactionKind.TRANSFER_OUT,
            status = TransactionStatus.POSTED,
            financialDate = date,
            accountId = from.id,
            currencyId = from.currencyId,
            enteredMinorUnits = amount,
            accountDeltaMinor = -amount,
            createdAt = now,
            updatedAt = now,
            transferPairId = demoTransferId,
        )
    val inLeg =
        outLeg.copy(
            id = TransactionId.fromTrusted("d3300000-0000-4000-8000-000000000006"),
            kind = TransactionKind.TRANSFER_IN,
            accountId = to.id,
            accountDeltaMinor = amount,
        )
    val pair = TransferPair(demoTransferId, outLeg.id, inLeg.id, now, now)
    session.transfers.insertPair(pair, outLeg, inLeg).fixtureValue()
}

private fun LocalDate.toHouseholdDate(): HouseholdDate = HouseholdDate(year, monthValue, dayOfMonth)

private fun <T> AppResult<T>.fixtureValue(): T =
    when (this) {
        is AppResult.Success -> value
        is AppResult.Failure -> error(error.message)
    }

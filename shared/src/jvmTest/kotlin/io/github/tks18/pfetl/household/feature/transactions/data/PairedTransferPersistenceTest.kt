package io.github.tks18.pfetl.household.feature.transactions.data

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.github.tks18.pfetl.household.feature.accounts.data.SqlDelightAccountGroupRepository
import io.github.tks18.pfetl.household.feature.accounts.domain.Account
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountBehavior
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountClassification
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroup
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroupId
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroupLifecycle
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountLifecycle
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountRawBalance
import io.github.tks18.pfetl.household.feature.categories.data.SqlDelightCategoryRepository
import io.github.tks18.pfetl.household.feature.categories.domain.Category
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryId
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryKind
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryLifecycle
import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyLifecycle
import io.github.tks18.pfetl.household.feature.currency.domain.SymbolPosition
import io.github.tks18.pfetl.household.feature.transactions.domain.PersistedTransfer
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionId
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionKind
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionRecord
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionStatus
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferPair
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferPairId
import io.github.tks18.pfetl.household.foundation.concurrency.StandardAppDispatchers
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import io.github.tks18.pfetl.household.foundation.time.TimeZoneId
import io.github.tks18.pfetl.household.infrastructure.database.DatabaseKind
import io.github.tks18.pfetl.household.infrastructure.database.HouseholdReadWriteDriverFactory
import io.github.tks18.pfetl.household.infrastructure.database.household.generated.HouseholdDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import java.sql.SQLException
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull

class PairedTransferPersistenceTest {
    private val dispatchers =
        StandardAppDispatchers(
            main = Dispatchers.Unconfined,
            default = Dispatchers.Unconfined,
            io = Dispatchers.Unconfined,
        )
    private val now = EpochMillis(1_000L)
    private val date = HouseholdDate(2026, 1, 2)
    private val clock =
        object : HouseholdClock {
            override fun now(): EpochMillis = now

            override fun today(): HouseholdDate = date

            override fun currentZoneId(): TimeZoneId = TimeZoneId.fromTrusted("UTC")
        }
    private val groupId = AccountGroupId.fromTrusted("10000000-0000-0000-0000-000000000001")
    private val source = AccountId.fromTrusted("20000000-0000-0000-0000-000000000001")
    private val destination = AccountId.fromTrusted("20000000-0000-0000-0000-000000000002")
    private val inrId = CurrencyId.fromTrusted("30000000-0000-0000-0000-000000000001")
    private val usdId = CurrencyId.fromTrusted("30000000-0000-0000-0000-000000000002")
    private val incomeCategory = CategoryId.fromTrusted("40000000-0000-0000-0000-000000000001")
    private val expenseCategory = CategoryId.fromTrusted("40000000-0000-0000-0000-000000000002")
    private val pairId = TransferPairId.fromTrusted("50000000-0000-0000-0000-000000000001")
    private val outId = TransactionId.fromTrusted("60000000-0000-0000-0000-000000000001")
    private val inId = TransactionId.fromTrusted("60000000-0000-0000-0000-000000000002")
    private val pair = TransferPair(pairId, outId, inId, now, now)
    private val outLeg =
        record(outId, TransactionKind.TRANSFER_OUT, source, 1_000L, -1_000L)
            .copy(transferPairId = pairId)
    private val inLeg =
        record(inId, TransactionKind.TRANSFER_IN, destination, 1_000L, 1_000L)
            .copy(transferPairId = pairId)

    @Test
    fun one_pair_round_trips_two_distinct_legs_and_only_changes_account_balances() =
        withFreshDatabase { driver, session ->
            val income =
                record(testId("000000000003"), TransactionKind.INCOME, source, 5_000L, 5_000L)
                    .copy(categoryId = incomeCategory)
            val expense =
                record(testId("000000000004"), TransactionKind.EXPENSE, source, 400L, -400L)
                    .copy(categoryId = expenseCategory)
            val opening = record(testId("000000000005"), TransactionKind.OPENING_BALANCE, destination, 250L, 250L)
            success(session.transactions.insert(income))
            success(session.transactions.insert(expense))
            success(session.transactions.insertOpeningBalance(opening))

            assertNull(success(session.transfers.getPair(pairId)))
            success(session.transfers.insertPair(pair, outLeg, inLeg))

            assertEquals(3, setOf(pair.id.value, outLeg.id.value, inLeg.id.value).size)
            assertEquals(1L, scalar(driver, "SELECT COUNT(*) FROM transfer_pair"))
            val legCount = scalar(driver, "SELECT COUNT(*) FROM transaction_record WHERE transfer_pair_id IS NOT NULL")
            assertEquals(2L, legCount)
            assertEquals(PersistedTransfer(pair, outLeg, inLeg), success(session.transfers.getPair(pairId)))
            assertEquals(outLeg, success(session.transactions.get(outId)))
            assertEquals(inLeg, success(session.transactions.get(inId)))
            assertEquals(3_600L, rawBalance(session, source))
            assertEquals(1_250L, rawBalance(session, destination))
            assertEquals(opening, success(session.transactions.getOpeningBalanceByAccount(destination)))
            assertNull(success(session.transactions.getOpeningBalanceByAccount(source)))
            assertEquals(5_000L, postedTotal(driver, TransactionKind.INCOME))
            assertEquals(400L, postedTotal(driver, TransactionKind.EXPENSE))
            assertEquals(250L, postedTotal(driver, TransactionKind.OPENING_BALANCE))

            val revised =
                income.copy(enteredMinorUnits = 5_100L, accountDeltaMinor = 5_100L, updatedAt = EpochMillis(2_000))
            assertEquals(revised, success(session.transactions.update(revised)))
            val voided = success(session.transactions.void(expense.id, EpochMillis(2_000)))
            assertEquals(TransactionStatus.VOIDED, voided.status)
            assertEquals(PersistedTransfer(pair, outLeg, inLeg), success(session.transfers.getPair(pairId)))
        }

    @Test
    fun malformed_duplicate_and_standalone_legs_are_rejected() =
        withFreshDatabase { driver, session ->
            val wrongKind = record(inId, TransactionKind.INCOME, destination, 1_000L, 1_000L)
            val malformed =
                listOf(
                    inLeg.copy(accountId = source),
                    inLeg.copy(currencyId = usdId),
                    inLeg.copy(enteredMinorUnits = 999L, accountDeltaMinor = 999L),
                    inLeg.copy(transferPairId = null),
                    inLeg.copy(id = testId("000000000009")),
                    success(inLeg.markVoided(EpochMillis(2_000))),
                    wrongKind,
                )
            for (candidate in malformed) {
                assertIs<AppError.Validation>(failure(session.transfers.insertPair(pair, outLeg, candidate)))
            }
            val wrongDenominationOut = outLeg.copy(currencyId = usdId)
            val wrongDenominationIn = inLeg.copy(currencyId = usdId)
            assertIs<AppError.Validation>(
                failure(session.transfers.insertPair(pair, wrongDenominationOut, wrongDenominationIn)),
            )
            assertIs<AppError.Validation>(failure(session.transactions.insert(outLeg)))
            assertEmptyTransfer(driver, session)

            success(session.transfers.insertPair(pair, outLeg, inLeg))
            assertIs<AppError.Conflict>(failure(session.transfers.insertPair(pair, outLeg, inLeg)))
            val otherId = TransferPairId.fromTrusted("50000000-0000-0000-0000-000000000002")
            val duplicateLegs =
                session.transfers.insertPair(
                    pair.copy(id = otherId),
                    outLeg.copy(transferPairId = otherId),
                    inLeg.copy(transferPairId = otherId),
                )
            assertIs<AppError.Conflict>(failure(duplicateLegs))
            val update = session.transactions.update(outLeg.copy(updatedAt = EpochMillis(2_000)))
            assertIs<AppError.Validation>(failure(update))
            assertIs<AppError.Validation>(failure(session.transactions.void(inId, EpochMillis(2_000))))
            assertEquals(PersistedTransfer(pair, outLeg, inLeg), success(session.transfers.getPair(pairId)))
        }

    @Test
    fun sqlite_rejects_malformed_pairs_even_through_generated_queries() =
        withFreshDatabase { driver, session ->
            val database = HouseholdDatabase(driver)
            assertFailsWith<SQLException> {
                database.transaction {
                    database.transactionQueries.insertRecord(outLeg)
                    database.transactionQueries.insertRecord(inLeg.copy(accountId = source))
                    database.transferPairQueries.insertTransferPair(pairId.value, outId.value, inId.value, 1_000, 1_000)
                }
            }
            assertEmptyTransfer(driver, session)

            // A standalone SQLite statement has no enclosing transaction to defer its foreign key to.
            assertFailsWith<SQLException> { database.transactionQueries.insertRecord(outLeg) }
            assertFailsWith<SQLException> {
                database.transactionQueries.insertRecord(outLeg.copy(transferPairId = null))
            }
            assertEmptyTransfer(driver, session)
        }

    @Test
    fun failures_after_one_or_two_legs_roll_back_all_rows_and_allow_retry() =
        withFreshDatabase { driver, session ->
            driver.execute(
                null,
                """
                CREATE TRIGGER reject_incoming_leg BEFORE INSERT ON transaction_record
                WHEN NEW.kind = 'TRANSFER_IN'
                BEGIN
                    SELECT RAISE(ABORT, 'simulated incoming write failure');
                END;
                """.trimIndent(),
                0,
            )
            assertIs<AppError.StorageFailure>(failure(session.transfers.insertPair(pair, outLeg, inLeg)))
            assertEmptyTransfer(driver, session)
            driver.execute(null, "DROP TRIGGER reject_incoming_leg", 0)

            driver.execute(
                null,
                """
                CREATE TRIGGER reject_pair BEFORE INSERT ON transfer_pair
                BEGIN
                    SELECT CASE WHEN (SELECT COUNT(*) FROM transaction_record) <> 2
                        THEN RAISE(ABORT, 'unexpected number of staged legs') END;
                    SELECT RAISE(ABORT, 'simulated pair write failure');
                END;
                """.trimIndent(),
                0,
            )
            val failure = assertIs<AppError.StorageFailure>(failure(session.transfers.insertPair(pair, outLeg, inLeg)))
            assertContains(failure.message, "simulated pair write failure")
            assertEmptyTransfer(driver, session)
            driver.execute(null, "DROP TRIGGER reject_pair", 0)

            success(session.transfers.insertPair(pair, outLeg, inLeg))
            assertEquals(PersistedTransfer(pair, outLeg, inLeg), success(session.transfers.getPair(pairId)))
        }

    @Test
    fun migration_preserves_ledger_history_and_existing_tag_links() =
        withVersion12Database { driver, session ->
            val oldId = testId("000000000003")
            insertLegacyRecord(driver, oldId, "INCOME", 5_000L)
            driver.execute(
                null,
                "INSERT INTO tag VALUES ('70000000-0000-0000-0000-000000000001', 'Test', 'test', 0, 'ACTIVE', 1, 1000, 1000)",
                0,
            )
            driver.execute(
                null,
                "INSERT INTO transaction_tag(transaction_id, tag_id) VALUES (?, '70000000-0000-0000-0000-000000000001')",
                1,
            ) { bindString(0, oldId.value) }

            migrateFrom12(driver)
            val oldRow = success(session.transactions.get(oldId))
            assertEquals(record(oldId, TransactionKind.INCOME, source, 5_000L, 5_000L), oldRow)
            assertEquals(1L, scalar(driver, "SELECT COUNT(*) FROM transaction_tag"))
            assertEquals(0L, scalar(driver, "SELECT COUNT(*) FROM pragma_foreign_key_check"))

            success(session.transfers.insertPair(pair, outLeg, inLeg))
            assertEquals(4_000L, rawBalance(session, source))
            assertEquals(1_000L, rawBalance(session, destination))
            assertEquals(0L, scalar(driver, "SELECT COUNT(*) FROM pragma_foreign_key_check"))
        }

    @Test
    fun migration_rejects_unpaired_legacy_legs_without_rewriting_history() =
        withVersion12Database { driver, _ ->
            insertLegacyRecord(driver, outId, "TRANSFER_OUT", -1_000L)
            assertFailsWith<SQLException> { migrateFrom12(driver) }
            assertEquals(1L, scalar(driver, "SELECT COUNT(*) FROM transaction_record WHERE kind = 'TRANSFER_OUT'"))
            assertEquals(0L, scalar(driver, "SELECT COUNT(*) FROM sqlite_master WHERE name = 'transfer_pair'"))
            assertEquals(0L, scalar(driver, "SELECT COUNT(*) FROM pragma_foreign_key_check"))
        }

    private suspend fun assertEmptyTransfer(
        driver: SqlDriver,
        session: TransactionWriteSession,
    ) {
        assertEquals(0L, scalar(driver, "SELECT COUNT(*) FROM transfer_pair"))
        assertEquals(0L, scalar(driver, "SELECT COUNT(*) FROM transaction_record"))
        assertEquals(0L, rawBalance(session, source))
        assertEquals(0L, rawBalance(session, destination))
        assertNull(success(session.transfers.getPair(pairId)))
    }

    private fun withFreshDatabase(block: suspend (SqlDriver, TransactionWriteSession) -> Unit) {
        runBlocking {
            openDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
                HouseholdDatabase.Schema.create(driver)
                block(driver, seed(driver))
            }
        }
    }

    private fun withVersion12Database(block: suspend (SqlDriver, TransactionWriteSession) -> Unit) {
        runBlocking {
            val snapshot = File("src/commonMain/sqldelight/household/schemas/12.db")
            val tempDir = Files.createTempDirectory("phase033-migration").toFile()
            try {
                val databaseFile = tempDir.resolve("household.db")
                snapshot.copyTo(databaseFile)
                openDriver("jdbc:sqlite:${databaseFile.absolutePath}").use { driver ->
                    block(driver, seed(driver))
                }
            } finally {
                tempDir.deleteRecursively()
            }
        }
    }

    private fun migrateFrom12(driver: SqlDriver) {
        HouseholdDatabase(driver).transaction {
            HouseholdDatabase.Schema.migrate(driver, 12, HouseholdDatabase.Schema.version)
        }
    }

    private fun openDriver(url: String): SqlDriver =
        JdbcSqliteDriver(url, Properties().apply { setProperty("foreign_keys", "true") })

    private suspend fun seed(driver: SqlDriver): TransactionWriteSession {
        val factory =
            object : HouseholdReadWriteDriverFactory {
                override fun databaseFilePath(kind: DatabaseKind): String = JdbcSqliteDriver.IN_MEMORY

                override fun openReadWriteDriver(kind: DatabaseKind): AppResult<SqlDriver> = AppResult.Success(driver)
            }
        val session =
            success(
                openTransactionWriteSession(
                    driverFactory = factory,
                    dispatchers = dispatchers,
                    idGenerator = { error("Using fixed test IDs") },
                    clock = clock,
                ),
            )
        val group = AccountGroup(groupId, "Household", 0, AccountGroupLifecycle.ACTIVE, now, now)
        success(SqlDelightAccountGroupRepository(driver, dispatchers).insert(group))
        success(session.currencies.insert(currency(inrId, "INR", "Rupee")))
        success(session.currencies.insert(currency(usdId, "USD", "Dollar")))
        success(session.accounts.insert(account(source, "Source", 0)))
        success(session.accounts.insert(account(destination, "Destination", 1)))
        val categories = SqlDelightCategoryRepository(driver, dispatchers)
        success(categories.insert(category(incomeCategory, CategoryKind.INCOME, "Pay")))
        success(categories.insert(category(expenseCategory, CategoryKind.EXPENSE, "Food")))
        return session
    }

    private fun currency(
        id: CurrencyId,
        code: String,
        name: String,
    ): Currency =
        Currency(id, CurrencyCode.fromTrusted(code), name, code, 2, SymbolPosition.BEFORE, CurrencyLifecycle.ACTIVE, 0)

    private fun account(
        id: AccountId,
        name: String,
        sortOrder: Int,
    ): Account =
        Account(
            id = id,
            name = name,
            groupId = groupId,
            currencyId = inrId,
            classification = AccountClassification.ASSET,
            behavior = AccountBehavior.STANDARD,
            sortOrder = sortOrder,
            lifecycle = AccountLifecycle.ACTIVE,
            visibleInSelectors = true,
            includeInTotals = true,
            createdAt = now,
            updatedAt = now,
        )

    private fun category(
        id: CategoryId,
        kind: CategoryKind,
        name: String,
    ): Category = Category(id, kind, name, null, 0, CategoryLifecycle.ACTIVE, true, now, now)

    private fun record(
        id: TransactionId,
        kind: TransactionKind,
        accountId: AccountId,
        entered: Long,
        delta: Long,
    ): TransactionRecord =
        TransactionRecord(
            id = id,
            kind = kind,
            status = TransactionStatus.POSTED,
            financialDate = date,
            accountId = accountId,
            currencyId = inrId,
            enteredMinorUnits = entered,
            accountDeltaMinor = delta,
            createdAt = now,
            updatedAt = now,
        )

    private fun insertLegacyRecord(
        driver: SqlDriver,
        id: TransactionId,
        kind: String,
        delta: Long,
    ) {
        driver.execute(
            null,
            """
            INSERT INTO transaction_record(
                transaction_id, kind, status, financial_date, account_id, currency_id,
                entered_minor_units, account_delta_minor, created_at_epoch_ms, updated_at_epoch_ms
            ) VALUES (?, ?, 'POSTED', ?, ?, ?, ?, ?, 1000, 1000)
            """.trimIndent(),
            7,
        ) {
            bindString(0, id.value)
            bindString(1, kind)
            bindString(2, date.toIsoString())
            bindString(3, source.value)
            bindString(4, inrId.value)
            bindLong(5, kotlin.math.abs(delta))
            bindLong(6, delta)
        }
    }

    private fun testId(suffix: String): TransactionId = TransactionId.fromTrusted("60000000-0000-0000-0000-$suffix")

    private suspend fun rawBalance(
        session: TransactionWriteSession,
        accountId: AccountId,
    ): Long =
        assertIs<AppResult.Success<AccountRawBalance>>(session.accountBalances.getRawBalance(accountId))
            .value.amount.minorUnits

    private fun postedTotal(
        driver: SqlDriver,
        kind: TransactionKind,
    ): Long =
        scalar(
            driver,
            "SELECT COALESCE(SUM(entered_minor_units), 0) FROM transaction_record " +
                "WHERE kind = '${kind.name}' AND status = 'POSTED'",
        )

    private fun scalar(
        driver: SqlDriver,
        sql: String,
    ): Long =
        driver
            .executeQuery(
                identifier = null,
                sql = sql,
                mapper = { cursor ->
                    check(cursor.next().value)
                    QueryResult.Value(requireNotNull(cursor.getLong(0)))
                },
                parameters = 0,
            ).value

    private fun <T> success(result: AppResult<T>): T = assertIs<AppResult.Success<T>>(result).value

    private fun failure(result: AppResult<*>): AppError = assertIs<AppResult.Failure>(result).error
}

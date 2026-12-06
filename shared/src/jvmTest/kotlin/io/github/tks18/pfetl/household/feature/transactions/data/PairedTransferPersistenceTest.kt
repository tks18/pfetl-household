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
import io.github.tks18.pfetl.household.feature.currency.data.SqlDelightExchangeRateRepository
import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyLifecycle
import io.github.tks18.pfetl.household.feature.currency.domain.ExchangeRateFact
import io.github.tks18.pfetl.household.feature.currency.domain.ExchangeRateId
import io.github.tks18.pfetl.household.feature.currency.domain.ExchangeRateSource
import io.github.tks18.pfetl.household.feature.currency.domain.RateDirection
import io.github.tks18.pfetl.household.feature.currency.domain.SymbolPosition
import io.github.tks18.pfetl.household.feature.transactions.domain.PersistedTransfer
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionId
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionKind
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionRecord
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionStatus
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferExchangeDerivation
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferExchangeFact
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferPair
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferPairId
import io.github.tks18.pfetl.household.foundation.concurrency.StandardAppDispatchers
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.ExactRate
import io.github.tks18.pfetl.household.foundation.money.ExactRoundingMode
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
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
    private val usdAccount = AccountId.fromTrusted("20000000-0000-0000-0000-000000000003")
    private val inrCode = CurrencyCode.fromTrusted("INR")
    private val usdCode = CurrencyCode.fromTrusted("USD")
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
                    database.transferPairQueries.insertTransferPair(
                        transferPairId = pairId.value,
                        transferOutTransactionId = outId.value,
                        transferInTransactionId = inId.value,
                        createdAtEpochMs = now.value,
                        updatedAtEpochMs = now.value,
                        fxSourceCurrencyId = null,
                        fxDestinationCurrencyId = null,
                        fxSourceMinorUnits = null,
                        fxDestinationMinorUnits = null,
                        fxRateUnscaled = null,
                        fxRateScale = null,
                        fxRateDirection = null,
                        fxDerivation = null,
                        fxRoundingMode = null,
                        fxRoundingDeltaMinor = null,
                    )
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
    fun cross_currency_pair_round_trips_exact_fact_updates_independent_balances_and_ignores_global_rates() =
        withFreshDatabase { driver, session ->
            val inrOpening = record(testId("000000000010"), TransactionKind.OPENING_BALANCE, source, 50_000L, 50_000L)
            val usdOpening =
                record(
                    id = testId("000000000011"),
                    kind = TransactionKind.OPENING_BALANCE,
                    accountId = usdAccount,
                    entered = 2_000L,
                    delta = 2_000L,
                    currencyId = usdId,
                )
            success(session.transactions.insertOpeningBalance(inrOpening))
            success(session.transactions.insertOpeningBalance(usdOpening))

            val pair1Id = TransferPairId.fromTrusted("50000000-0000-0000-0000-000000000010")
            val out1Id = testId("000000000012")
            val in1Id = testId("000000000013")
            val fact1 =
                TransferExchangeFact(
                    transferPairId = pair1Id,
                    sourceCurrencyId = inrId,
                    destinationCurrencyId = usdId,
                    sourceAmount = MoneyAmount(10_000L, inrCode),
                    destinationAmount = MoneyAmount(120L, usdCode),
                    exactRate = ExactRate(12L, 3),
                    rateDirection = RateDirection.DIRECT,
                    derivation = TransferExchangeDerivation.EXPLICIT_AMOUNTS,
                    roundingMode = ExactRoundingMode.HALF_UP,
                    roundingDeltaMinor = 0L,
                )
            val pair1 = TransferPair(pair1Id, out1Id, in1Id, now, now, fact1)
            val out1 =
                record(out1Id, TransactionKind.TRANSFER_OUT, source, 10_000L, -10_000L, inrId)
                    .copy(transferPairId = pair1Id)
            val in1 =
                record(in1Id, TransactionKind.TRANSFER_IN, usdAccount, 120L, 120L, usdId)
                    .copy(transferPairId = pair1Id)
            success(session.transfers.insertPair(pair1, out1, in1))

            val pair2Id = TransferPairId.fromTrusted("50000000-0000-0000-0000-000000000011")
            val out2Id = testId("000000000014")
            val in2Id = testId("000000000015")
            val fact2 =
                TransferExchangeFact(
                    transferPairId = pair2Id,
                    sourceCurrencyId = usdId,
                    destinationCurrencyId = inrId,
                    sourceAmount = MoneyAmount(500L, usdCode),
                    destinationAmount = MoneyAmount(41_763L, inrCode),
                    exactRate = ExactRate(83_525L, 3),
                    rateDirection = RateDirection.DIRECT,
                    derivation = TransferExchangeDerivation.SOURCE_AMOUNT_AND_RATE,
                    roundingMode = ExactRoundingMode.HALF_UP,
                    roundingDeltaMinor = 1L,
                )
            val pair2 = TransferPair(pair2Id, out2Id, in2Id, now, now, fact2)
            val out2 =
                record(out2Id, TransactionKind.TRANSFER_OUT, usdAccount, 500L, -500L, usdId)
                    .copy(transferPairId = pair2Id)
            val in2 =
                record(in2Id, TransactionKind.TRANSFER_IN, source, 41_763L, 41_763L, inrId)
                    .copy(transferPairId = pair2Id)
            success(session.transfers.insertPair(pair2, out2, in2))

            assertEquals(2L, scalar(driver, "SELECT COUNT(*) FROM transfer_pair"))
            assertEquals(6L, scalar(driver, "SELECT COUNT(*) FROM transaction_record"))
            assertEquals(PersistedTransfer(pair1, out1, in1), success(session.transfers.getPair(pair1Id)))
            assertEquals(PersistedTransfer(pair2, out2, in2), success(session.transfers.getPair(pair2Id)))

            // Mutating global currency-rate history must never change historical pair reconstruction.
            val rates = SqlDelightExchangeRateRepository(driver, dispatchers)
            success(
                rates.insert(
                    ExchangeRateFact(
                        id = ExchangeRateId.fromTrusted("80000000-0000-0000-0000-000000000001"),
                        baseCurrencyId = inrId,
                        quoteCurrencyId = usdId,
                        effectiveDate = date,
                        rate = ExactRate(99L, 2),
                        source = ExchangeRateSource.MANUAL,
                        createdAt = EpochMillis(5_000L),
                    ),
                ),
            )
            success(
                rates.insert(
                    ExchangeRateFact(
                        id = ExchangeRateId.fromTrusted("80000000-0000-0000-0000-000000000002"),
                        baseCurrencyId = usdId,
                        quoteCurrencyId = inrId,
                        effectiveDate = date,
                        rate = ExactRate(9_999L, 2),
                        source = ExchangeRateSource.MANUAL,
                        createdAt = EpochMillis(5_000L),
                    ),
                ),
            )
            assertEquals(PersistedTransfer(pair1, out1, in1), success(session.transfers.getPair(pair1Id)))
            assertEquals(PersistedTransfer(pair2, out2, in2), success(session.transfers.getPair(pair2Id)))

            // INR: 50_000 - 10_000 + 41_763 = 81_763; USD: 2_000 + 120 - 500 = 1_620
            assertEquals(81_763L, rawBalance(session, source))
            assertEquals(1_620L, rawBalance(session, usdAccount))
        }

    @Test
    fun sqlite_rejects_malformed_cross_currency_pairs_and_tampering_updates() =
        withFreshDatabase { driver, session ->
            val database = HouseholdDatabase(driver)
            val crossOut =
                record(outId, TransactionKind.TRANSFER_OUT, source, 10_000L, -10_000L, inrId)
                    .copy(transferPairId = pairId)
            val crossIn =
                record(inId, TransactionKind.TRANSFER_IN, usdAccount, 120L, 120L, usdId)
                    .copy(transferPairId = pairId)

            // Cross-currency legs with null FX columns must be rejected by BEFORE INSERT trigger.
            assertFailsWith<SQLException> {
                database.transaction {
                    database.transactionQueries.insertRecord(crossOut)
                    database.transactionQueries.insertRecord(crossIn)
                    database.transferPairQueries.insertTransferPair(
                        transferPairId = pairId.value,
                        transferOutTransactionId = outId.value,
                        transferInTransactionId = inId.value,
                        createdAtEpochMs = now.value,
                        updatedAtEpochMs = now.value,
                        fxSourceCurrencyId = null,
                        fxDestinationCurrencyId = null,
                        fxSourceMinorUnits = null,
                        fxDestinationMinorUnits = null,
                        fxRateUnscaled = null,
                        fxRateScale = null,
                        fxRateDirection = null,
                        fxDerivation = null,
                        fxRoundingMode = null,
                        fxRoundingDeltaMinor = null,
                    )
                }
            }

            // Cross-currency legs with INVERTED direction or mismatched amount must be rejected.
            assertFailsWith<SQLException> {
                database.transaction {
                    database.transactionQueries.insertRecord(crossOut)
                    database.transactionQueries.insertRecord(crossIn)
                    database.transferPairQueries.insertTransferPair(
                        transferPairId = pairId.value,
                        transferOutTransactionId = outId.value,
                        transferInTransactionId = inId.value,
                        createdAtEpochMs = now.value,
                        updatedAtEpochMs = now.value,
                        fxSourceCurrencyId = inrId.value,
                        fxDestinationCurrencyId = usdId.value,
                        fxSourceMinorUnits = 10_000L,
                        fxDestinationMinorUnits = 120L,
                        fxRateUnscaled = 12L,
                        fxRateScale = 3L,
                        fxRateDirection = "INVERTED",
                        fxDerivation = "EXPLICIT_AMOUNTS",
                        fxRoundingMode = "HALF_UP",
                        fxRoundingDeltaMinor = 0L,
                    )
                }
            }

            // Same-currency legs with non-null FX columns must be rejected.
            assertFailsWith<SQLException> {
                database.transaction {
                    database.transactionQueries.insertRecord(outLeg)
                    database.transactionQueries.insertRecord(inLeg)
                    database.transferPairQueries.insertTransferPair(
                        transferPairId = pairId.value,
                        transferOutTransactionId = outId.value,
                        transferInTransactionId = inId.value,
                        createdAtEpochMs = now.value,
                        updatedAtEpochMs = now.value,
                        fxSourceCurrencyId = inrId.value,
                        fxDestinationCurrencyId = inrId.value,
                        fxSourceMinorUnits = 1_000L,
                        fxDestinationMinorUnits = 1_000L,
                        fxRateUnscaled = 1L,
                        fxRateScale = 0L,
                        fxRateDirection = "DIRECT",
                        fxDerivation = "EXPLICIT_AMOUNTS",
                        fxRoundingMode = "HALF_UP",
                        fxRoundingDeltaMinor = 0L,
                    )
                }
            }
            assertEmptyTransfer(driver, session)

            // Valid cross-currency pair cannot be corrupted by direct SQL UPDATE.
            val fact =
                TransferExchangeFact(
                    transferPairId = pairId,
                    sourceCurrencyId = inrId,
                    destinationCurrencyId = usdId,
                    sourceAmount = MoneyAmount(10_000L, inrCode),
                    destinationAmount = MoneyAmount(120L, usdCode),
                    exactRate = ExactRate(12L, 3),
                    derivation = TransferExchangeDerivation.EXPLICIT_AMOUNTS,
                    roundingMode = ExactRoundingMode.HALF_UP,
                )
            val validPair = TransferPair(pairId, outId, inId, now, now, fact)
            success(session.transfers.insertPair(validPair, crossOut, crossIn))

            assertFailsWith<SQLException> {
                driver.execute(
                    null,
                    "UPDATE transfer_pair SET fx_rate_unscaled = 0 WHERE transfer_pair_id = '${pairId.value}'",
                    0,
                )
            }
            assertFailsWith<SQLException> {
                driver.execute(
                    null,
                    "UPDATE transfer_pair SET fx_source_minor_units = 999 WHERE transfer_pair_id = '${pairId.value}'",
                    0,
                )
            }
            assertEquals(PersistedTransfer(validPair, crossOut, crossIn), success(session.transfers.getPair(pairId)))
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

    @Test
    fun migration_from_13_preserves_same_currency_pairs_and_supports_cross_currency_facts() =
        withVersion13Database { driver, session ->
            // Create a valid Phase-033 same-currency transfer_pair under schema v13.
            val database = HouseholdDatabase(driver)
            database.transaction {
                database.transactionQueries.insertRecord(outLeg)
                database.transactionQueries.insertRecord(inLeg)
                driver.execute(
                    null,
                    """
                    INSERT INTO transfer_pair(
                        transfer_pair_id, transfer_out_transaction_id, transfer_in_transaction_id,
                        created_at_epoch_ms, updated_at_epoch_ms
                    ) VALUES (?, ?, ?, ?, ?)
                    """.trimIndent(),
                    5,
                ) {
                    bindString(0, pairId.value)
                    bindString(1, outId.value)
                    bindString(2, inId.value)
                    bindLong(3, now.value)
                    bindLong(4, now.value)
                }
            }

            migrateFrom13(driver)
            val preserved = success(session.transfers.getPair(pairId))
            assertEquals(PersistedTransfer(pair, outLeg, inLeg), preserved)
            assertNull(preserved?.exchangeFact)
            assertEquals(0L, scalar(driver, "SELECT COUNT(*) FROM pragma_foreign_key_check"))

            // Post-migration cross-currency insert succeeds and reconstructs exact exchange fact.
            val crossPairId = TransferPairId.fromTrusted("50000000-0000-0000-0000-000000000020")
            val crossOutId = testId("000000000021")
            val crossInId = testId("000000000022")
            val crossFact =
                TransferExchangeFact(
                    transferPairId = crossPairId,
                    sourceCurrencyId = inrId,
                    destinationCurrencyId = usdId,
                    sourceAmount = MoneyAmount(10_000L, inrCode),
                    destinationAmount = MoneyAmount(120L, usdCode),
                    exactRate = ExactRate(12L, 3),
                    derivation = TransferExchangeDerivation.EXPLICIT_AMOUNTS,
                    roundingMode = ExactRoundingMode.HALF_UP,
                )
            val crossPair = TransferPair(crossPairId, crossOutId, crossInId, now, now, crossFact)
            val crossOut =
                record(crossOutId, TransactionKind.TRANSFER_OUT, source, 10_000L, -10_000L, inrId)
                    .copy(transferPairId = crossPairId)
            val crossIn =
                record(crossInId, TransactionKind.TRANSFER_IN, usdAccount, 120L, 120L, usdId)
                    .copy(transferPairId = crossPairId)
            success(session.transfers.insertPair(crossPair, crossOut, crossIn))

            assertEquals(
                PersistedTransfer(crossPair, crossOut, crossIn),
                success(session.transfers.getPair(crossPairId)),
            )
            assertEquals(-11_000L, rawBalance(session, source))
            assertEquals(1_000L, rawBalance(session, destination))
            assertEquals(120L, rawBalance(session, usdAccount))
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
        assertEquals(0L, rawBalance(session, usdAccount))
        assertNull(success(session.transfers.getPair(pairId)))
    }

    @Test
    fun replace_pair_updates_atomically_transitions_currency_modes_preserves_ids_and_rolls_back_on_trigger() =
        withFreshDatabase { driver, session ->
            val income =
                record(testId("000000000020"), TransactionKind.INCOME, source, 10_000L, 10_000L)
                    .copy(categoryId = incomeCategory)
            val expense =
                record(testId("000000000021"), TransactionKind.EXPENSE, source, 1_000L, -1_000L)
                    .copy(categoryId = expenseCategory)
            val opening = record(testId("000000000022"), TransactionKind.OPENING_BALANCE, destination, 500L, 500L)
            success(session.transactions.insert(income))
            success(session.transactions.insert(expense))
            success(session.transactions.insertOpeningBalance(opening))

            success(session.transfers.insertPair(pair, outLeg, inLeg))
            assertEquals(8_000L, rawBalance(session, source))
            assertEquals(1_500L, rawBalance(session, destination))

            // 1. Same -> Cross currency with updated accounts/date/amount preserves IDs and createdAt
            val editTime1 = EpochMillis(2_000L)
            val newDate = HouseholdDate(2026, 1, 5)
            val fxFact =
                TransferExchangeFact(
                    transferPairId = pairId,
                    sourceCurrencyId = inrId,
                    destinationCurrencyId = usdId,
                    sourceAmount = MoneyAmount(2_500L, inrCode),
                    destinationAmount = MoneyAmount(30L, usdCode),
                    exactRate = ExactRate(12L, 3),
                    rateDirection = RateDirection.DIRECT,
                    derivation = TransferExchangeDerivation.EXPLICIT_AMOUNTS,
                    roundingMode = ExactRoundingMode.HALF_UP,
                    roundingDeltaMinor = 0L,
                )
            val editedPair1 = pair.copy(updatedAt = editTime1, exchangeFact = fxFact)
            val editedOut1 =
                outLeg.copy(
                    financialDate = newDate,
                    occurredAt = EpochMillis(55_000L),
                    enteredMinorUnits = 2_500L,
                    accountDeltaMinor = -2_500L,
                    updatedAt = editTime1,
                )
            val editedIn1 =
                inLeg.copy(
                    financialDate = newDate,
                    occurredAt = EpochMillis(55_000L),
                    accountId = usdAccount,
                    currencyId = usdId,
                    enteredMinorUnits = 30L,
                    accountDeltaMinor = 30L,
                    updatedAt = editTime1,
                )
            val replaced1 =
                success(
                    session.transfers.replacePair(
                        pair = editedPair1,
                        outLeg = editedOut1,
                        inLeg = editedIn1,
                        expectedUpdatedAt = now,
                    ),
                )
            assertEquals(PersistedTransfer(editedPair1, editedOut1, editedIn1), replaced1)
            assertEquals(replaced1, success(session.transfers.getPair(pairId)))
            assertEquals(1L, scalar(driver, "SELECT COUNT(*) FROM transfer_pair"))
            assertEquals(6_500L, rawBalance(session, source))
            assertEquals(500L, rawBalance(session, destination))
            assertEquals(30L, rawBalance(session, usdAccount))

            // Stale expectedUpdatedAt is rejected without mutating DB
            assertIs<AppError.Conflict>(
                failure(
                    session.transfers.replacePair(
                        pair = editedPair1.copy(updatedAt = EpochMillis(3_000L)),
                        outLeg = editedOut1.copy(updatedAt = EpochMillis(3_000L)),
                        inLeg = editedIn1.copy(updatedAt = EpochMillis(3_000L)),
                        expectedUpdatedAt = now,
                    ),
                ),
            )

            // 2. Cross -> Same currency atomically removes FX fact and updates balances
            val editTime2 = EpochMillis(3_000L)
            val editedPair2 = pair.copy(updatedAt = editTime2, exchangeFact = null)
            val editedOut2 =
                outLeg.copy(
                    accountId = destination,
                    enteredMinorUnits = 200L,
                    accountDeltaMinor = -200L,
                    updatedAt = editTime2,
                )
            val editedIn2 =
                inLeg.copy(
                    accountId = source,
                    enteredMinorUnits = 200L,
                    accountDeltaMinor = 200L,
                    updatedAt = editTime2,
                )
            val replaced2 =
                success(
                    session.transfers.replacePair(
                        pair = editedPair2,
                        outLeg = editedOut2,
                        inLeg = editedIn2,
                        expectedUpdatedAt = editTime1,
                    ),
                )
            assertNull(replaced2.exchangeFact)
            assertEquals(PersistedTransfer(editedPair2, editedOut2, editedIn2), replaced2)
            assertEquals(9_200L, rawBalance(session, source))
            assertEquals(300L, rawBalance(session, destination))
            assertEquals(0L, rawBalance(session, usdAccount))
            assertEquals(10_000L, postedTotal(driver, TransactionKind.INCOME))
            assertEquals(1_000L, postedTotal(driver, TransactionKind.EXPENSE))
            assertEquals(500L, postedTotal(driver, TransactionKind.OPENING_BALANCE))

            // 3. Injected failure on transfer_pair UPDATE rolls back both leg updates
            driver.execute(
                null,
                """
                CREATE TRIGGER abort_transfer_pair_update BEFORE UPDATE ON transfer_pair
                BEGIN
                    SELECT RAISE(ABORT, 'forced transfer update rollback');
                END;
                """.trimIndent(),
                0,
            )
            val editTime3 = EpochMillis(4_000L)
            val aborted =
                failure(
                    session.transfers.replacePair(
                        pair = editedPair2.copy(updatedAt = editTime3),
                        outLeg =
                            editedOut2.copy(
                                enteredMinorUnits = 999L,
                                accountDeltaMinor = -999L,
                                updatedAt = editTime3,
                            ),
                        inLeg =
                            editedIn2.copy(
                                enteredMinorUnits = 999L,
                                accountDeltaMinor = 999L,
                                updatedAt = editTime3,
                            ),
                        expectedUpdatedAt = editTime2,
                    ),
                )
            assertIs<AppError.StorageFailure>(aborted)
            assertEquals(
                PersistedTransfer(editedPair2, editedOut2, editedIn2),
                success(session.transfers.getPair(pairId)),
            )
            assertEquals(9_200L, rawBalance(session, source))
            assertEquals(300L, rawBalance(session, destination))
        }

    @Test
    fun void_pair_transitions_both_legs_atomically_retains_history_blocks_orphan_sql_and_reverts_balances() =
        withFreshDatabase { driver, session ->
            val openingSource =
                record(testId("000000000030"), TransactionKind.OPENING_BALANCE, source, 10_000L, 10_000L)
            val openingUsd =
                record(
                    id = testId("000000000031"),
                    kind = TransactionKind.OPENING_BALANCE,
                    accountId = usdAccount,
                    entered = 500L,
                    delta = 500L,
                    currencyId = usdId,
                )
            success(session.transactions.insertOpeningBalance(openingSource))
            success(session.transactions.insertOpeningBalance(openingUsd))

            val fxFact =
                TransferExchangeFact(
                    transferPairId = pairId,
                    sourceCurrencyId = inrId,
                    destinationCurrencyId = usdId,
                    sourceAmount = MoneyAmount(4_000L, inrCode),
                    destinationAmount = MoneyAmount(48L, usdCode),
                    exactRate = ExactRate(12L, 3),
                    rateDirection = RateDirection.DIRECT,
                    derivation = TransferExchangeDerivation.EXPLICIT_AMOUNTS,
                    roundingMode = ExactRoundingMode.HALF_UP,
                    roundingDeltaMinor = 0L,
                )
            val crossPair = TransferPair(pairId, outId, inId, now, now, fxFact)
            val crossOut =
                record(outId, TransactionKind.TRANSFER_OUT, source, 4_000L, -4_000L, inrId)
                    .copy(transferPairId = pairId)
            val crossIn =
                record(inId, TransactionKind.TRANSFER_IN, usdAccount, 48L, 48L, usdId)
                    .copy(transferPairId = pairId)
            success(session.transfers.insertPair(crossPair, crossOut, crossIn))
            assertEquals(6_000L, rawBalance(session, source))
            assertEquals(548L, rawBalance(session, usdAccount))

            // 1. Direct single-leg void through TransactionRepository is impossible
            assertIs<AppError.Validation>(failure(session.transactions.void(outId, EpochMillis(2_000L))))
            assertIs<AppError.Validation>(failure(session.transactions.void(inId, EpochMillis(2_000L))))

            // 2. Direct SQL DELETE on either leg or transfer_pair is blocked by ON DELETE RESTRICT FKs
            assertFailsWith<SQLException> {
                driver.execute(null, "DELETE FROM transaction_record WHERE transaction_id = '${outId.value}';", 0)
            }
            assertFailsWith<SQLException> {
                driver.execute(null, "DELETE FROM transaction_record WHERE transaction_id = '${inId.value}';", 0)
            }
            assertFailsWith<SQLException> {
                driver.execute(null, "DELETE FROM transfer_pair WHERE transfer_pair_id = '${pairId.value}';", 0)
            }

            // 3. Injected SQLite failure on second leg void rolls back the first leg void atomically
            driver.execute(
                null,
                """
                CREATE TRIGGER abort_second_leg_void BEFORE UPDATE ON transaction_record
                WHEN new.kind = 'TRANSFER_IN' AND new.status = 'VOIDED'
                BEGIN
                    SELECT RAISE(ABORT, 'forced transfer void rollback');
                END;
                """.trimIndent(),
                0,
            )
            val aborted =
                failure(
                    session.transfers.voidPair(
                        id = pairId,
                        voidedAt = EpochMillis(2_500L),
                        expectedUpdatedAt = now,
                    ),
                )
            assertIs<AppError.StorageFailure>(aborted)
            val afterAbort = success(session.transfers.getPair(pairId))
            assertEquals(TransactionStatus.POSTED, afterAbort?.outLeg?.status)
            assertEquals(TransactionStatus.POSTED, afterAbort?.inLeg?.status)
            assertEquals(6_000L, rawBalance(session, source))
            assertEquals(548L, rawBalance(session, usdAccount))

            // Drop fault-injection trigger and perform real atomic aggregate void
            driver.execute(null, "DROP TRIGGER abort_second_leg_void;", 0)
            val voidTime = EpochMillis(3_000L)
            val voided =
                success(
                    session.transfers.voidPair(
                        id = pairId,
                        voidedAt = voidTime,
                        expectedUpdatedAt = now,
                    ),
                )
            assertEquals(true, voided.isVoided)
            assertEquals(TransactionStatus.VOIDED, voided.outLeg.status)
            assertEquals(TransactionStatus.VOIDED, voided.inLeg.status)
            assertEquals(voidTime, voided.outLeg.voidedAt)
            assertEquals(voidTime, voided.inLeg.voidedAt)
            assertEquals(fxFact, voided.exchangeFact)

            // Pair row + both voided legs remain queryable for historical audit, while balances revert cleanly
            assertEquals(1L, scalar(driver, "SELECT COUNT(*) FROM transfer_pair"))
            assertEquals(
                2L,
                scalar(
                    driver,
                    "SELECT COUNT(*) FROM transaction_record WHERE transfer_pair_id = '${pairId.value}' AND status = 'VOIDED'",
                ),
            )
            assertEquals(voided, success(session.transfers.getPair(pairId)))
            assertEquals(10_000L, rawBalance(session, source))
            assertEquals(500L, rawBalance(session, usdAccount))

            // Already-voided pair rejects both re-voiding and editing
            assertIs<AppError.Validation>(
                failure(session.transfers.voidPair(pairId, EpochMillis(4_000L))),
            )
            assertIs<AppError.Validation>(
                failure(
                    session.transfers.replacePair(
                        pair = crossPair.copy(updatedAt = EpochMillis(4_000L)),
                        outLeg = crossOut.copy(updatedAt = EpochMillis(4_000L)),
                        inLeg = crossIn.copy(updatedAt = EpochMillis(4_000L)),
                    ),
                ),
            )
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
        withSchemaSnapshot(12, "phase033-migration", block)
    }

    private fun withVersion13Database(block: suspend (SqlDriver, TransactionWriteSession) -> Unit) {
        withSchemaSnapshot(13, "phase035-migration", block)
    }

    private fun withSchemaSnapshot(
        version: Int,
        tempPrefix: String,
        block: suspend (SqlDriver, TransactionWriteSession) -> Unit,
    ) {
        runBlocking {
            val snapshot = File("src/commonMain/sqldelight/household/schemas/$version.db")
            val tempDir = Files.createTempDirectory(tempPrefix).toFile()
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

    private fun migrateFrom13(driver: SqlDriver) {
        HouseholdDatabase(driver).transaction {
            HouseholdDatabase.Schema.migrate(driver, 13, HouseholdDatabase.Schema.version)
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
        success(session.accounts.insert(account(source, "Source", 0, inrId)))
        success(session.accounts.insert(account(destination, "Destination", 1, inrId)))
        success(session.accounts.insert(account(usdAccount, "USD Vault", 2, usdId)))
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
        currencyId: CurrencyId = inrId,
    ): Account =
        Account(
            id = id,
            name = name,
            groupId = groupId,
            currencyId = currencyId,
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
        currencyId: CurrencyId = inrId,
    ): TransactionRecord =
        TransactionRecord(
            id = id,
            kind = kind,
            status = TransactionStatus.POSTED,
            financialDate = date,
            accountId = accountId,
            currencyId = currencyId,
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

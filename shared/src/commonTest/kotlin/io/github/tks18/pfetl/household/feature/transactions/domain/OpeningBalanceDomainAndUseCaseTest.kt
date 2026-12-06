package io.github.tks18.pfetl.household.feature.transactions.domain

import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountReadRepository
import io.github.tks18.pfetl.household.feature.accounts.domain.Account
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountBehavior
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountClassification
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroupId
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountLedgerSemantics
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountLifecycle
import io.github.tks18.pfetl.household.feature.currency.application.port.CurrencyReadRepository
import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyLifecycle
import io.github.tks18.pfetl.household.feature.currency.domain.SymbolPosition
import io.github.tks18.pfetl.household.feature.transactions.application.EditOpeningBalanceCommand
import io.github.tks18.pfetl.household.feature.transactions.application.EditOpeningBalanceUseCase
import io.github.tks18.pfetl.household.feature.transactions.application.SetOpeningBalanceCommand
import io.github.tks18.pfetl.household.feature.transactions.application.SetOpeningBalanceUseCase
import io.github.tks18.pfetl.household.feature.transactions.application.port.TransactionRepository
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import io.github.tks18.pfetl.household.foundation.time.TimeZoneId
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OpeningBalanceDomainAndUseCaseTest {
    private val groupId = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000001")
    private val inrId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000001")
    private val usdId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000002")

    private val inr =
        Currency(
            id = inrId,
            code = CurrencyCode.fromTrusted("INR"),
            name = "Indian Rupee",
            symbol = "₹",
            decimalScale = 2,
            symbolPosition = SymbolPosition.BEFORE,
            lifecycle = CurrencyLifecycle.ACTIVE,
            sortOrder = 1,
        )
    private val usd =
        Currency(
            id = usdId,
            code = CurrencyCode.fromTrusted("USD"),
            name = "US Dollar",
            symbol = "$",
            decimalScale = 2,
            symbolPosition = SymbolPosition.BEFORE,
            lifecycle = CurrencyLifecycle.ACTIVE,
            sortOrder = 2,
        )

    private val assetAccountId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000001")
    private val liabilityAccountId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000002")
    private val hiddenActiveAccountId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000003")
    private val archivedAccountId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000004")

    private val assetAccount =
        Account(
            id = assetAccountId,
            name = "Household Cash",
            groupId = groupId,
            currencyId = inrId,
            classification = AccountClassification.ASSET,
            behavior = AccountBehavior.STANDARD,
            sortOrder = 0,
            lifecycle = AccountLifecycle.ACTIVE,
            visibleInSelectors = true,
            includeInTotals = true,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(500L),
        )
    private val liabilityAccount =
        Account(
            id = liabilityAccountId,
            name = "Sapphire Credit Card",
            groupId = groupId,
            currencyId = inrId,
            classification = AccountClassification.LIABILITY,
            behavior = AccountBehavior.CREDIT_CARD,
            sortOrder = 1,
            lifecycle = AccountLifecycle.ACTIVE,
            visibleInSelectors = true,
            includeInTotals = true,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(500L),
        )
    private val hiddenActiveAccount =
        Account(
            id = hiddenActiveAccountId,
            name = "Hidden Reserve",
            groupId = groupId,
            currencyId = usdId,
            classification = AccountClassification.ASSET,
            behavior = AccountBehavior.STANDARD,
            sortOrder = 2,
            lifecycle = AccountLifecycle.ACTIVE,
            visibleInSelectors = false,
            includeInTotals = false,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(500L),
        )
    private val archivedAccount =
        Account(
            id = archivedAccountId,
            name = "Closed Checking",
            groupId = groupId,
            currencyId = inrId,
            classification = AccountClassification.ASSET,
            behavior = AccountBehavior.DEBIT_CARD,
            sortOrder = 3,
            lifecycle = AccountLifecycle.ARCHIVED,
            visibleInSelectors = true,
            includeInTotals = true,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(500L),
        )

    @Test
    fun transaction_id_and_record_validation_enforce_canonical_invariants() {
        val parsed =
            assertIs<AppResult.Success<TransactionId>>(
                TransactionId.parse("40000000-0000-0000-0000-000000000001"),
            ).value
        assertEquals("40000000-0000-0000-0000-000000000001", parsed.value)
        assertIs<AppError.Validation>(assertIs<AppResult.Failure>(TransactionId.parse("bad")).error)
        assertFailsWith<IllegalArgumentException> { TransactionId.fromTrusted("bad") }

        val badTimestamp =
            TransactionRecord.createOpeningBalance(
                id = parsed,
                financialDate = HouseholdDate(2025, 1, 1),
                accountId = assetAccountId,
                currencyId = inrId,
                rawBookBalance = MoneyAmount(10_000L, inr.code),
                createdAt = EpochMillis(2_000L),
                updatedAt = EpochMillis(1_000L),
            )
        assertEquals(
            ValidationReason.INVALID_STATE,
            assertIs<AppError.Validation>(assertIs<AppResult.Failure>(badTimestamp).error).reason,
        )

        assertFailsWith<IllegalArgumentException> {
            TransactionRecord(
                id = parsed,
                kind = TransactionKind.OPENING_BALANCE,
                status = TransactionStatus.POSTED,
                financialDate = HouseholdDate(2025, 1, 1),
                occurredAt = null,
                accountId = assetAccountId,
                currencyId = inrId,
                categoryId = null,
                enteredMinorUnits = 5_000L,
                accountDeltaMinor = -5_000L,
                createdAt = EpochMillis(1_000L),
                updatedAt = EpochMillis(1_000L),
                voidedAt = null,
            )
        }
    }

    @Test
    fun asset_positive_opening_stores_positive_delta() {
        runSynchronousSuspend {
            val env = TestEnvironment()
            val record =
                assertIs<AppResult.Success<TransactionRecord>>(
                    env.setOpeningBalance(
                        SetOpeningBalanceCommand(
                            accountId = assetAccountId,
                            financialDate = HouseholdDate(2025, 1, 1),
                            rawBookBalance = MoneyAmount(1_000_000L, inr.code),
                        ),
                    ),
                ).value

            assertEquals(TransactionKind.OPENING_BALANCE, record.kind)
            assertEquals(1_000_000L, record.enteredMinorUnits)
            assertEquals(1_000_000L, record.accountDeltaMinor)
            assertEquals(inrId, record.currencyId)
        }
    }

    @Test
    fun asset_negative_opening_supported_as_overdraft_position() {
        runSynchronousSuspend {
            val env = TestEnvironment()
            val record =
                assertIs<AppResult.Success<TransactionRecord>>(
                    env.setOpeningBalance(
                        SetOpeningBalanceCommand(
                            accountId = assetAccountId,
                            financialDate = HouseholdDate(2025, 1, 1),
                            rawBookBalance = MoneyAmount(-25_000L, inr.code),
                        ),
                    ),
                ).value

            assertEquals(-25_000L, record.enteredMinorUnits)
            assertEquals(-25_000L, record.accountDeltaMinor)
        }
    }

    @Test
    fun liability_amount_owed_5000_is_representable_as_raw_minus_5000() {
        runSynchronousSuspend {
            val env = TestEnvironment()
            val record =
                assertIs<AppResult.Success<TransactionRecord>>(
                    env.setOpeningBalance(
                        SetOpeningBalanceCommand(
                            accountId = liabilityAccountId,
                            financialDate = HouseholdDate(2025, 1, 1),
                            rawBookBalance = MoneyAmount(-5_000L, inr.code),
                        ),
                    ),
                ).value

            assertEquals(-5_000L, record.accountDeltaMinor)
            val projection =
                AccountLedgerSemantics.project(
                    classification = AccountClassification.LIABILITY,
                    rawBalanceMinor = record.accountDeltaMinor,
                )
            val liabilityProjection =
                assertIs<io.github.tks18.pfetl.household.feature.accounts.domain.AccountLedgerProjection.Liability>(
                    projection,
                )
            assertEquals(5_000L, liabilityProjection.signedOutstandingMinor)
            assertEquals(-5_000L, liabilityProjection.netWorthContributionMinor)
        }
    }

    @Test
    fun liability_raw_minus_5000_not_sign_flipped_on_write() {
        runSynchronousSuspend {
            val env = TestEnvironment()
            val stored =
                assertIs<AppResult.Success<TransactionRecord>>(
                    env.setOpeningBalance(
                        SetOpeningBalanceCommand(
                            accountId = liabilityAccountId,
                            financialDate = HouseholdDate(2025, 1, 1),
                            rawBookBalance = MoneyAmount(-5_000L, inr.code),
                        ),
                    ),
                ).value

            assertEquals(-5_000L, stored.enteredMinorUnits)
            assertEquals(-5_000L, stored.accountDeltaMinor)
            assertEquals(
                stored,
                assertIs<AppResult.Success<TransactionRecord?>>(
                    env.transactions.getOpeningBalanceByAccount(liabilityAccountId),
                ).value,
            )
        }
    }

    @Test
    fun zero_opening_distinct_from_absent() {
        runSynchronousSuspend {
            val env = TestEnvironment()
            assertNull(
                assertIs<AppResult.Success<TransactionRecord?>>(
                    env.transactions.getOpeningBalanceByAccount(assetAccountId),
                ).value,
            )

            val recordedZero =
                assertIs<AppResult.Success<TransactionRecord>>(
                    env.setOpeningBalance(
                        SetOpeningBalanceCommand(
                            accountId = assetAccountId,
                            financialDate = HouseholdDate(2025, 1, 1),
                            rawBookBalance = MoneyAmount.zero(inr.code),
                        ),
                    ),
                ).value

            val fetched =
                assertIs<AppResult.Success<TransactionRecord?>>(
                    env.transactions.getOpeningBalanceByAccount(assetAccountId),
                ).value
            assertNotNull(fetched)
            assertEquals(recordedZero.id, fetched.id)
            assertEquals(0L, fetched.enteredMinorUnits)
            assertEquals(0L, fetched.accountDeltaMinor)
        }
    }

    @Test
    fun currency_mismatch_rejected() {
        runSynchronousSuspend {
            val env = TestEnvironment()
            val result =
                env.setOpeningBalance(
                    SetOpeningBalanceCommand(
                        accountId = assetAccountId,
                        financialDate = HouseholdDate(2025, 1, 1),
                        rawBookBalance = MoneyAmount(1_000L, usd.code),
                    ),
                )
            val error = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(result).error)
            assertEquals("rawBookBalance", error.field)
            assertEquals(ValidationReason.INVALID_STATE, error.reason)
            assertNull(
                assertIs<AppResult.Success<TransactionRecord?>>(
                    env.transactions.getOpeningBalanceByAccount(assetAccountId),
                ).value,
            )
        }
    }

    @Test
    fun archived_account_rejected() {
        runSynchronousSuspend {
            val env = TestEnvironment()
            val createResult =
                env.setOpeningBalance(
                    SetOpeningBalanceCommand(
                        accountId = archivedAccountId,
                        financialDate = HouseholdDate(2025, 1, 1),
                        rawBookBalance = MoneyAmount(1_000L, inr.code),
                    ),
                )
            val createError = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(createResult).error)
            assertEquals("accountId", createError.field)
            assertEquals(ValidationReason.INVALID_STATE, createError.reason)

            val editResult =
                env.editOpeningBalance(
                    EditOpeningBalanceCommand(
                        accountId = archivedAccountId,
                        financialDate = HouseholdDate(2025, 1, 2),
                        rawBookBalance = MoneyAmount(2_000L, inr.code),
                    ),
                )
            val editError = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(editResult).error)
            assertEquals("accountId", editError.field)
            assertEquals(ValidationReason.INVALID_STATE, editError.reason)
        }
    }

    @Test
    fun hidden_active_account_allowed_by_explicit_service() {
        runSynchronousSuspend {
            val env = TestEnvironment()
            val record =
                assertIs<AppResult.Success<TransactionRecord>>(
                    env.setOpeningBalance(
                        SetOpeningBalanceCommand(
                            accountId = hiddenActiveAccountId,
                            financialDate = HouseholdDate(2025, 1, 1),
                            rawBookBalance = MoneyAmount(45_000L, usd.code),
                        ),
                    ),
                ).value

            assertEquals(hiddenActiveAccountId, record.accountId)
            assertEquals(usdId, record.currencyId)
            assertEquals(45_000L, record.accountDeltaMinor)
        }
    }

    @Test
    fun second_opening_balance_rejected_atomically() {
        runSynchronousSuspend {
            val env = TestEnvironment()
            val first =
                assertIs<AppResult.Success<TransactionRecord>>(
                    env.setOpeningBalance(
                        SetOpeningBalanceCommand(
                            accountId = assetAccountId,
                            financialDate = HouseholdDate(2025, 1, 1),
                            rawBookBalance = MoneyAmount(10_000L, inr.code),
                        ),
                    ),
                ).value

            val second =
                env.setOpeningBalance(
                    SetOpeningBalanceCommand(
                        accountId = assetAccountId,
                        financialDate = HouseholdDate(2025, 1, 2),
                        rawBookBalance = MoneyAmount(20_000L, inr.code),
                    ),
                )
            val conflict = assertIs<AppError.Conflict>(assertIs<AppResult.Failure>(second).error)
            assertEquals("duplicate_opening_balance", conflict.reason)
            assertEquals(
                first,
                assertIs<AppResult.Success<TransactionRecord?>>(
                    env.transactions.getOpeningBalanceByAccount(assetAccountId),
                ).value,
            )
        }
    }

    @Test
    fun edit_preserves_transaction_id_and_account_currency() {
        runSynchronousSuspend {
            val env = TestEnvironment()
            val created =
                assertIs<AppResult.Success<TransactionRecord>>(
                    env.setOpeningBalance(
                        SetOpeningBalanceCommand(
                            accountId = liabilityAccountId,
                            financialDate = HouseholdDate(2025, 1, 1),
                            rawBookBalance = MoneyAmount(-5_000L, inr.code),
                        ),
                    ),
                ).value

            env.clock.nowMillis = EpochMillis(2_500L)
            val edited =
                assertIs<AppResult.Success<TransactionRecord>>(
                    env.editOpeningBalance(
                        EditOpeningBalanceCommand(
                            accountId = liabilityAccountId,
                            transactionId = created.id,
                            financialDate = HouseholdDate(2025, 1, 5),
                            rawBookBalance = MoneyAmount(-4_500L, inr.code),
                            occurredAt = EpochMillis(2_400L),
                        ),
                    ),
                ).value

            assertEquals(created.id, edited.id)
            assertEquals(created.currencyId, edited.currencyId)
            assertEquals(created.accountId, edited.accountId)
            assertEquals(created.createdAt, edited.createdAt)
            assertEquals(EpochMillis(2_500L), edited.updatedAt)
            assertEquals(HouseholdDate(2025, 1, 5), edited.financialDate)
            assertEquals(EpochMillis(2_400L), edited.occurredAt)
            assertEquals(-4_500L, edited.enteredMinorUnits)
            assertEquals(-4_500L, edited.accountDeltaMinor)

            val mismatchCurrencyEdit =
                env.editOpeningBalance(
                    EditOpeningBalanceCommand(
                        accountId = liabilityAccountId,
                        rawBookBalance = MoneyAmount(-4_500L, usd.code),
                        financialDate = HouseholdDate(2025, 1, 6),
                    ),
                )
            assertIs<AppError.Validation>(assertIs<AppResult.Failure>(mismatchCurrencyEdit).error)
        }
    }

    @Test
    fun opening_balance_kind_not_income_expense_transfer() {
        val kind = TransactionKind.OPENING_BALANCE
        assertTrue(kind.isOpeningBalance)
        assertFalse(kind.isIncome)
        assertFalse(kind.isExpense)
        assertFalse(kind.isTransfer)
        assertFalse(kind.countsAsAnalyticsIncomeOrExpense)
    }

    private inner class TestEnvironment {
        val clock = MutableFakeClock(EpochMillis(1_000L))
        private var counter = 1
        private val idGen =
            IdGenerator {
                val suffix = (counter++).toString().padStart(12, '0')
                "40000000-0000-0000-0000-$suffix"
            }

        val transactions = FakeTransactionRepository()
        private val accounts =
            object : AccountReadRepository {
                private val data =
                    mapOf(
                        assetAccountId to assetAccount,
                        liabilityAccountId to liabilityAccount,
                        hiddenActiveAccountId to hiddenActiveAccount,
                        archivedAccountId to archivedAccount,
                    )

                override suspend fun get(id: AccountId): AppResult<Account?> = AppResult.Success(data[id])

                override suspend fun listByIds(ids: Set<AccountId>): AppResult<List<Account>> =
                    AppResult.Success(data.values.filter { it.id in ids })

                override suspend fun listByGroup(groupId: AccountGroupId): AppResult<List<Account>> =
                    AppResult.Success(data.values.filter { it.groupId == groupId })

                override suspend fun listAll(): AppResult<List<Account>> = AppResult.Success(data.values.toList())

                override suspend fun listActive(): AppResult<List<Account>> =
                    AppResult.Success(data.values.filter { it.isActive })

                override suspend fun listSelectable(): AppResult<List<Account>> =
                    AppResult.Success(data.values.filter { it.isSelectableForNewActivity })

                override suspend fun listIncludedInTotals(): AppResult<List<Account>> =
                    AppResult.Success(data.values.filter { it.includeInTotals })

                override suspend fun listArchived(): AppResult<List<Account>> =
                    AppResult.Success(data.values.filter { it.isArchived })
            }
        private val currencies =
            object : CurrencyReadRepository {
                private val data = mapOf(inrId to inr, usdId to usd)

                override suspend fun get(id: CurrencyId): AppResult<Currency?> = AppResult.Success(data[id])

                override suspend fun getByCode(code: CurrencyCode): AppResult<Currency?> =
                    AppResult.Success(data.values.firstOrNull { it.code == code })

                override suspend fun listActive(): AppResult<List<Currency>> = AppResult.Success(data.values.toList())

                override suspend fun listAll(): AppResult<List<Currency>> = AppResult.Success(data.values.toList())
            }

        val setOpeningBalance = SetOpeningBalanceUseCase(transactions, accounts, currencies, idGen, clock)
        val editOpeningBalance = EditOpeningBalanceUseCase(transactions, accounts, currencies, clock)
    }

    private fun runSynchronousSuspend(block: suspend () -> Unit) {
        var completionResult: Result<Unit>? = null
        block.startCoroutine(
            Continuation(EmptyCoroutineContext) { result ->
                completionResult = result
            },
        )
        completionResult?.getOrThrow() ?: error("Suspend test body did not complete synchronously.")
    }

    private class MutableFakeClock(
        var nowMillis: EpochMillis,
    ) : HouseholdClock {
        override fun now(): EpochMillis = nowMillis

        override fun today(): HouseholdDate = HouseholdDate(2025, 1, 1)

        override fun currentZoneId(): TimeZoneId = TimeZoneId.fromTrusted("UTC")
    }

    private class FakeTransactionRepository : TransactionRepository {
        private val byId = linkedMapOf<TransactionId, TransactionRecord>()

        override suspend fun get(id: TransactionId): AppResult<TransactionRecord?> = AppResult.Success(byId[id])

        override suspend fun getExchangeFact(id: TransactionId): AppResult<TransactionExchangeFact?> =
            AppResult.Success(null)

        override suspend fun getWithExchangeFact(id: TransactionId): AppResult<PersistedCategorizedTransaction?> =
            AppResult.Success(byId[id]?.let { PersistedCategorizedTransaction(it) })

        override suspend fun getOpeningBalanceByAccount(accountId: AccountId): AppResult<TransactionRecord?> =
            AppResult.Success(
                byId.values.firstOrNull {
                    it.accountId == accountId &&
                        it.kind == TransactionKind.OPENING_BALANCE &&
                        it.status == TransactionStatus.POSTED
                },
            )

        override suspend fun selectRawBalanceMinorForAccount(
            accountId: AccountId,
            asOfDate: HouseholdDate?,
        ): AppResult<Long> =
            AppResult.Success(
                byId.values
                    .filter {
                        it.accountId == accountId &&
                            it.status == TransactionStatus.POSTED &&
                            (asOfDate == null || it.financialDate <= asOfDate)
                    }.sumOf { it.accountDeltaMinor },
            )

        override suspend fun selectRawBalancesMinorForAccounts(
            accountIds: Set<AccountId>,
            asOfDate: HouseholdDate?,
        ): AppResult<Map<AccountId, Long>> =
            AppResult.Success(
                byId.values
                    .filter {
                        it.accountId in accountIds &&
                            it.status == TransactionStatus.POSTED &&
                            (asOfDate == null || it.financialDate <= asOfDate)
                    }.groupBy { it.accountId }
                    .mapValues { (_, records) -> records.sumOf { it.accountDeltaMinor } },
            )

        override suspend fun selectRawBalancesMinorForAllAccounts(
            asOfDate: HouseholdDate?,
        ): AppResult<Map<AccountId, Long>> =
            AppResult.Success(
                byId.values
                    .filter {
                        it.status == TransactionStatus.POSTED &&
                            (asOfDate == null || it.financialDate <= asOfDate)
                    }.groupBy { it.accountId }
                    .mapValues { (_, records) -> records.sumOf { it.accountDeltaMinor } },
            )

        override suspend fun insert(record: TransactionRecord): AppResult<Unit> {
            if (byId.containsKey(record.id)) {
                return AppResult.Failure(
                    AppError.Conflict(
                        reason = "duplicate_transaction_id",
                        message = "Duplicate transaction id '${record.id.value}'",
                    ),
                )
            }
            if (record.kind == TransactionKind.OPENING_BALANCE && record.status == TransactionStatus.POSTED) {
                return insertOpeningBalance(record)
            }
            byId[record.id] = record
            return AppResult.Success(Unit)
        }

        override suspend fun insertWithExchangeFact(
            record: TransactionRecord,
            exchangeFact: TransactionExchangeFact?,
        ): AppResult<Unit> = insert(record)

        override suspend fun update(record: TransactionRecord): AppResult<TransactionRecord> {
            val existing =
                byId[record.id]
                    ?: return AppResult.Failure(
                        AppError.NotFound(
                            entityKind = "Transaction",
                            identifier = record.id.value,
                        ),
                    )
            if (existing.status != TransactionStatus.POSTED || record.status != TransactionStatus.POSTED) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "status",
                        reason = ValidationReason.INVALID_STATE,
                        message = "Only POSTED transactions can be updated.",
                    ),
                )
            }
            byId[record.id] = record
            return AppResult.Success(record)
        }

        override suspend fun updateWithExchangeFact(
            record: TransactionRecord,
            exchangeFact: TransactionExchangeFact?,
        ): AppResult<PersistedCategorizedTransaction> =
            when (val updated = update(record)) {
                is AppResult.Success -> AppResult.Success(PersistedCategorizedTransaction(updated.value, exchangeFact))
                is AppResult.Failure -> updated
            }

        override suspend fun void(
            id: TransactionId,
            voidedAt: EpochMillis,
        ): AppResult<TransactionRecord> {
            val existing =
                byId[id]
                    ?: return AppResult.Failure(
                        AppError.NotFound(
                            entityKind = "Transaction",
                            identifier = id.value,
                        ),
                    )
            return when (val voided = existing.markVoided(voidedAt)) {
                is AppResult.Success -> {
                    byId[id] = voided.value
                    voided
                }

                is AppResult.Failure -> voided
            }
        }

        override suspend fun insertOpeningBalance(record: TransactionRecord): AppResult<Unit> {
            val duplicate =
                byId.values.any {
                    it.accountId == record.accountId &&
                        it.kind == TransactionKind.OPENING_BALANCE &&
                        it.status == TransactionStatus.POSTED
                }
            if (duplicate) {
                return AppResult.Failure(
                    AppError.Conflict(
                        reason = "duplicate_opening_balance",
                        message = "Duplicate opening balance",
                    ),
                )
            }
            byId[record.id] = record
            return AppResult.Success(Unit)
        }

        override suspend fun updateOpeningBalancePreservingId(
            accountId: AccountId,
            expectedTransactionId: TransactionId?,
            financialDate: HouseholdDate,
            occurredAt: EpochMillis?,
            rawBookBalance: MoneyAmount,
            updatedAt: EpochMillis,
        ): AppResult<TransactionRecord> {
            val existing =
                byId.values.firstOrNull {
                    it.accountId == accountId && it.kind == TransactionKind.OPENING_BALANCE
                } ?: return AppResult.Failure(
                    AppError.NotFound(
                        entityKind = "OpeningBalance",
                        identifier = expectedTransactionId?.value ?: accountId.value,
                    ),
                )
            if (expectedTransactionId != null && existing.id != expectedTransactionId) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "transactionId",
                        reason = ValidationReason.INVALID_STATE,
                        message = "Mismatched transactionId",
                    ),
                )
            }
            val updated =
                existing.copy(
                    financialDate = financialDate,
                    occurredAt = occurredAt,
                    enteredMinorUnits = rawBookBalance.minorUnits,
                    accountDeltaMinor = rawBookBalance.minorUnits,
                    updatedAt = updatedAt,
                )
            byId[existing.id] = updated
            return AppResult.Success(updated)
        }
    }
}

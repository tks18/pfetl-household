package io.github.tks18.pfetl.household.feature.transactions.application

import io.github.tks18.pfetl.household.feature.accounts.application.AccountBalanceService
import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountReadRepository
import io.github.tks18.pfetl.household.feature.accounts.domain.Account
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountBehavior
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountClassification
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroupId
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountLifecycle
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountPosition
import io.github.tks18.pfetl.household.feature.currency.application.port.CurrencyReadRepository
import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyLifecycle
import io.github.tks18.pfetl.household.feature.currency.domain.SymbolPosition
import io.github.tks18.pfetl.household.feature.transactions.application.port.TransactionReadRepository
import io.github.tks18.pfetl.household.feature.transactions.application.port.TransferRepository
import io.github.tks18.pfetl.household.feature.transactions.domain.PersistedTransfer
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionId
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionKind
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionRecord
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionStatus
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferPair
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferPairId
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
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TransferServiceTest {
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
            sortOrder = 0,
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
            sortOrder = 1,
        )

    private val sourceId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000001")
    private val destinationId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000002")
    private val hiddenDestinationId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000003")
    private val archivedAccountId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000004")
    private val usdAccountId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000005")
    private val liabilityAccountId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000006")
    private val missingCurrencyAccountId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000007")
    private val missingCurrencyId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000099")

    private val baseCreatedAt = EpochMillis(500L)
    private val selectedDate = HouseholdDate(2026, 2, 14)
    private val occurredAt = EpochMillis(1_771_065_600_000L)

    private val sourceAccount =
        Account(
            id = sourceId,
            name = "Primary Checking",
            groupId = groupId,
            currencyId = inrId,
            classification = AccountClassification.ASSET,
            behavior = AccountBehavior.STANDARD,
            sortOrder = 0,
            lifecycle = AccountLifecycle.ACTIVE,
            visibleInSelectors = true,
            includeInTotals = true,
            createdAt = baseCreatedAt,
            updatedAt = baseCreatedAt,
        )
    private val destinationAccount =
        Account(
            id = destinationId,
            name = "Reserve Savings",
            groupId = groupId,
            currencyId = inrId,
            classification = AccountClassification.ASSET,
            behavior = AccountBehavior.STANDARD,
            sortOrder = 1,
            lifecycle = AccountLifecycle.ACTIVE,
            visibleInSelectors = true,
            includeInTotals = true,
            createdAt = baseCreatedAt,
            updatedAt = baseCreatedAt,
        )
    private val hiddenDestinationAccount =
        Account(
            id = hiddenDestinationId,
            name = "Hidden Vault",
            groupId = groupId,
            currencyId = inrId,
            classification = AccountClassification.ASSET,
            behavior = AccountBehavior.STANDARD,
            sortOrder = 2,
            lifecycle = AccountLifecycle.ACTIVE,
            visibleInSelectors = false,
            includeInTotals = false,
            createdAt = baseCreatedAt,
            updatedAt = baseCreatedAt,
        )
    private val archivedAccount =
        Account(
            id = archivedAccountId,
            name = "Closed Account",
            groupId = groupId,
            currencyId = inrId,
            classification = AccountClassification.ASSET,
            behavior = AccountBehavior.STANDARD,
            sortOrder = 3,
            lifecycle = AccountLifecycle.ARCHIVED,
            visibleInSelectors = true,
            includeInTotals = true,
            createdAt = baseCreatedAt,
            updatedAt = EpochMillis(600L),
        )
    private val usdAccount =
        Account(
            id = usdAccountId,
            name = "Travel USD",
            groupId = groupId,
            currencyId = usdId,
            classification = AccountClassification.ASSET,
            behavior = AccountBehavior.STANDARD,
            sortOrder = 4,
            lifecycle = AccountLifecycle.ACTIVE,
            visibleInSelectors = true,
            includeInTotals = true,
            createdAt = baseCreatedAt,
            updatedAt = baseCreatedAt,
        )
    private val liabilityAccount =
        Account(
            id = liabilityAccountId,
            name = "Household Card",
            groupId = groupId,
            currencyId = inrId,
            classification = AccountClassification.LIABILITY,
            behavior = AccountBehavior.CREDIT_CARD,
            sortOrder = 5,
            lifecycle = AccountLifecycle.ACTIVE,
            visibleInSelectors = true,
            includeInTotals = true,
            createdAt = baseCreatedAt,
            updatedAt = baseCreatedAt,
        )

    private val defaultCommand =
        CreateTransferCommand(
            sourceAccountId = sourceId,
            destinationAccountId = destinationId,
            amount = MoneyAmount(25_000L, inr.code),
            financialDate = selectedDate,
            occurredAt = occurredAt,
        )

    @Test
    fun valid_same_currency_transfer_creates_one_pair_and_two_canonical_legs() =
        runSynchronousSuspend {
            val env = Fixture()
            val created = assertIs<AppResult.Success<CreatedTransfer>>(env.service.createTransfer(defaultCommand)).value

            assertEquals(1, env.transfers.pairs.size)
            assertEquals(2, env.transfers.records.size)

            val persisted =
                assertNotNull(
                    assertIs<AppResult.Success<PersistedTransfer?>>(
                        env.transfers.getPair(created.transferPairId),
                    ).value,
                )
            assertEquals(created.pair, persisted.pair)
            assertEquals(created.outLeg, persisted.outLeg)
            assertEquals(created.inLeg, persisted.inLeg)
            assertEquals(created.outTransactionId, created.outLeg.id)
            assertEquals(created.inTransactionId, created.inLeg.id)

            assertEquals(TransactionKind.TRANSFER_OUT, created.outLeg.kind)
            assertEquals(TransactionStatus.POSTED, created.outLeg.status)
            assertEquals(sourceId, created.outLeg.accountId)
            assertEquals(inrId, created.outLeg.currencyId)
            assertNull(created.outLeg.categoryId)
            assertEquals(25_000L, created.outLeg.enteredMinorUnits)
            assertEquals(-25_000L, created.outLeg.accountDeltaMinor)
            assertEquals(selectedDate, created.outLeg.financialDate)
            assertEquals(occurredAt, created.outLeg.occurredAt)
            assertEquals(created.transferPairId, created.outLeg.transferPairId)

            assertEquals(TransactionKind.TRANSFER_IN, created.inLeg.kind)
            assertEquals(TransactionStatus.POSTED, created.inLeg.status)
            assertEquals(destinationId, created.inLeg.accountId)
            assertEquals(inrId, created.inLeg.currencyId)
            assertNull(created.inLeg.categoryId)
            assertEquals(25_000L, created.inLeg.enteredMinorUnits)
            assertEquals(25_000L, created.inLeg.accountDeltaMinor)
            assertEquals(selectedDate, created.inLeg.financialDate)
            assertEquals(occurredAt, created.inLeg.occurredAt)
            assertEquals(created.transferPairId, created.inLeg.transferPairId)
        }

    @Test
    fun zero_and_negative_amounts_are_rejected_without_id_generation_or_writes() =
        runSynchronousSuspend {
            for (invalidMinor in listOf(0L, -1L, -25_000L, Long.MIN_VALUE)) {
                val env = Fixture()
                val result =
                    env.service.createTransfer(
                        defaultCommand.copy(amount = MoneyAmount(invalidMinor, inr.code)),
                    )
                val error = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(result).error)
                assertEquals("enteredAmountMinor", error.field)
                assertEquals(ValidationReason.OUT_OF_RANGE, error.reason)
                assertZeroSideEffects(env)
            }
        }

    @Test
    fun same_account_transfer_is_rejected_without_id_generation_or_writes() =
        runSynchronousSuspend {
            val env = Fixture()
            val result =
                env.service.createTransfer(
                    defaultCommand.copy(destinationAccountId = sourceId),
                )
            val error = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(result).error)
            assertEquals("destinationAccountId", error.field)
            assertEquals(ValidationReason.INVALID_STATE, error.reason)
            assertZeroSideEffects(env)
        }

    @Test
    fun missing_source_or_destination_account_is_rejected_without_id_generation_or_writes() =
        runSynchronousSuspend {
            val missingId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000999")

            val missingSourceEnv = Fixture()
            val missingSourceError =
                assertIs<AppError.NotFound>(
                    assertIs<AppResult.Failure>(
                        missingSourceEnv.service.createTransfer(defaultCommand.copy(sourceAccountId = missingId)),
                    ).error,
                )
            assertEquals("Account", missingSourceError.entityKind)
            assertEquals(missingId.value, missingSourceError.identifier)
            assertZeroSideEffects(missingSourceEnv)

            val missingDestEnv = Fixture()
            val missingDestError =
                assertIs<AppError.NotFound>(
                    assertIs<AppResult.Failure>(
                        missingDestEnv.service.createTransfer(defaultCommand.copy(destinationAccountId = missingId)),
                    ).error,
                )
            assertEquals("Account", missingDestError.entityKind)
            assertEquals(missingId.value, missingDestError.identifier)
            assertZeroSideEffects(missingDestEnv)
        }

    @Test
    fun archived_source_or_destination_is_rejected_for_new_activity_without_id_generation_or_writes() =
        runSynchronousSuspend {
            val archivedSourceEnv = Fixture()
            val sourceError =
                assertIs<AppError.Validation>(
                    assertIs<AppResult.Failure>(
                        archivedSourceEnv.service.createTransfer(
                            defaultCommand.copy(sourceAccountId = archivedAccountId),
                        ),
                    ).error,
                )
            assertEquals("sourceAccountId", sourceError.field)
            assertEquals(ValidationReason.INVALID_STATE, sourceError.reason)
            assertZeroSideEffects(archivedSourceEnv)

            val archivedDestEnv = Fixture()
            val destError =
                assertIs<AppError.Validation>(
                    assertIs<AppResult.Failure>(
                        archivedDestEnv.service.createTransfer(
                            defaultCommand.copy(destinationAccountId = archivedAccountId),
                        ),
                    ).error,
                )
            assertEquals("destinationAccountId", destError.field)
            assertEquals(ValidationReason.INVALID_STATE, destError.reason)
            assertZeroSideEffects(archivedDestEnv)
        }

    @Test
    fun active_hidden_and_excluded_accounts_remain_eligible_for_transfers() =
        runSynchronousSuspend {
            val env = Fixture()
            val result =
                assertIs<AppResult.Success<CreatedTransfer>>(
                    env.service.createTransfer(defaultCommand.copy(destinationAccountId = hiddenDestinationId)),
                )
            assertEquals(hiddenDestinationId, result.value.inLeg.accountId)
            assertEquals(1, env.transfers.pairs.size)
        }

    @Test
    fun cross_currency_accounts_and_amount_currency_mismatch_are_rejected_without_id_generation_or_writes() =
        runSynchronousSuspend {
            val crossCurrencyEnv = Fixture()
            val crossCurrencyError =
                assertIs<AppError.Validation>(
                    assertIs<AppResult.Failure>(
                        crossCurrencyEnv.service.createTransfer(
                            defaultCommand.copy(destinationAccountId = usdAccountId),
                        ),
                    ).error,
                )
            assertEquals("destinationAccountId", crossCurrencyError.field)
            assertEquals(ValidationReason.INVALID_STATE, crossCurrencyError.reason)
            assertZeroSideEffects(crossCurrencyEnv)

            val wrongAmountCurrencyEnv = Fixture()
            val wrongAmountError =
                assertIs<AppError.Validation>(
                    assertIs<AppResult.Failure>(
                        wrongAmountCurrencyEnv.service.createTransfer(
                            defaultCommand.copy(amount = MoneyAmount(25_000L, usd.code)),
                        ),
                    ).error,
                )
            assertEquals("enteredAmount", wrongAmountError.field)
            assertEquals(ValidationReason.INVALID_STATE, wrongAmountError.reason)
            assertZeroSideEffects(wrongAmountCurrencyEnv)

            val missingCurrencyEnv =
                Fixture(
                    extraAccounts =
                        listOf(
                            sourceAccount.copy(
                                id = missingCurrencyAccountId,
                                currencyId = missingCurrencyId,
                            ),
                            destinationAccount.copy(
                                id = AccountId.fromTrusted("30000000-0000-0000-0000-000000000008"),
                                currencyId = missingCurrencyId,
                            ),
                        ),
                )
            val missingCurrencyError =
                assertIs<AppError.NotFound>(
                    assertIs<AppResult.Failure>(
                        missingCurrencyEnv.service.createTransfer(
                            defaultCommand.copy(
                                sourceAccountId = missingCurrencyAccountId,
                                destinationAccountId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000008"),
                            ),
                        ),
                    ).error,
                )
            assertEquals("Currency", missingCurrencyError.entityKind)
            assertZeroSideEffects(missingCurrencyEnv)
        }

    @Test
    fun three_generated_ids_are_distinct_and_colliding_ids_are_rejected() =
        runSynchronousSuspend {
            val env = Fixture()
            val created = assertIs<AppResult.Success<CreatedTransfer>>(env.service.createTransfer(defaultCommand)).value

            val distinctIds =
                setOf(
                    created.transferPairId.value,
                    created.outTransactionId.value,
                    created.inTransactionId.value,
                )
            assertEquals(3, distinctIds.size)
            assertEquals(3, env.idGenerator.generatedCount)

            val collidingEnv =
                Fixture(
                    fixedIds =
                        listOf(
                            "50000000-0000-0000-0000-000000000001",
                            "50000000-0000-0000-0000-000000000001",
                            "60000000-0000-0000-0000-000000000002",
                        ),
                )
            val collision =
                assertIs<AppError.Conflict>(
                    assertIs<AppResult.Failure>(collidingEnv.service.createTransfer(defaultCommand)).error,
                )
            assertEquals("duplicate_generated_transfer_identity", collision.reason)
            assertEquals(0, collidingEnv.transfers.insertAttempts)
            assertEquals(0, collidingEnv.transfers.pairs.size)
        }

    @Test
    fun one_captured_creation_instant_is_used_consistently_while_preserving_financial_date() =
        runSynchronousSuspend {
            val env = Fixture()
            val capturedInstant = EpochMillis(9_876_543_210L)
            env.clock.nowValues.addAll(
                listOf(
                    capturedInstant,
                    EpochMillis(9_999_999_999L),
                    EpochMillis(10_000_000_000L),
                ),
            )
            val backdatedDate = HouseholdDate(2024, 11, 5)
            val created =
                assertIs<AppResult.Success<CreatedTransfer>>(
                    env.service.createTransfer(defaultCommand.copy(financialDate = backdatedDate)),
                ).value

            assertEquals(1, env.clock.nowReadCount)
            assertEquals(capturedInstant, created.createdAt)
            assertEquals(capturedInstant, created.pair.createdAt)
            assertEquals(capturedInstant, created.pair.updatedAt)
            assertEquals(capturedInstant, created.outLeg.createdAt)
            assertEquals(capturedInstant, created.outLeg.updatedAt)
            assertEquals(capturedInstant, created.inLeg.createdAt)
            assertEquals(capturedInstant, created.inLeg.updatedAt)
            assertEquals(backdatedDate, created.outLeg.financialDate)
            assertEquals(backdatedDate, created.inLeg.financialDate)
        }

    @Test
    fun repository_failure_propagates_and_retry_after_validation_failure_creates_only_valid_transfer() =
        runSynchronousSuspend {
            val storageFailure = AppError.StorageFailure("transfer.insertPair", "Simulated disk I/O error.")
            val failingEnv = Fixture(insertFailure = storageFailure)
            val failed = assertIs<AppResult.Failure>(failingEnv.service.createTransfer(defaultCommand))
            assertEquals(storageFailure, failed.error)
            assertEquals(0, failingEnv.transfers.pairs.size)
            assertEquals(0, failingEnv.transfers.records.size)

            val retryEnv = Fixture()
            val rejected =
                assertIs<AppResult.Failure>(
                    retryEnv.service.createTransfer(defaultCommand.copy(amount = MoneyAmount(-500L, inr.code))),
                )
            assertIs<AppError.Validation>(rejected.error)
            assertZeroSideEffects(retryEnv)

            val succeeded =
                assertIs<AppResult.Success<CreatedTransfer>>(
                    retryEnv.service.createTransfer(defaultCommand),
                )
            assertEquals(1, retryEnv.transfers.pairs.size)
            assertEquals(2, retryEnv.transfers.records.size)
            assertEquals(
                succeeded.value.pair,
                retryEnv.transfers.pairs.values
                    .single(),
            )
        }

    @Test
    fun resulting_account_balances_move_by_minus_and_plus_n_with_net_balance_unchanged() =
        runSynchronousSuspend {
            val env = Fixture()
            env.seedBalance(sourceId, 100_000L)
            env.seedBalance(destinationId, 40_000L)
            env.seedBalance(liabilityAccountId, -15_000L)

            val initialNetWorth = netWorthInr(env)
            assertEquals(125_000L, initialNetWorth)

            // Asset -> Asset transfer of 30_000
            assertIs<AppResult.Success<CreatedTransfer>>(
                env.service.createTransfer(
                    defaultCommand.copy(
                        sourceAccountId = sourceId,
                        destinationAccountId = destinationId,
                        amount = MoneyAmount(30_000L, inr.code),
                    ),
                ),
            )
            assertEquals(70_000L, rawBalance(env, sourceId))
            assertEquals(70_000L, rawBalance(env, destinationId))
            assertEquals(initialNetWorth, netWorthInr(env))

            // Asset -> Liability (card payment) transfer of 15_000
            assertIs<AppResult.Success<CreatedTransfer>>(
                env.service.createTransfer(
                    defaultCommand.copy(
                        sourceAccountId = sourceId,
                        destinationAccountId = liabilityAccountId,
                        amount = MoneyAmount(15_000L, inr.code),
                    ),
                ),
            )
            assertEquals(55_000L, rawBalance(env, sourceId))
            assertEquals(0L, rawBalance(env, liabilityAccountId))
            val liabilityPosition =
                assertIs<AppResult.Success<AccountPosition>>(
                    env.balanceService.getPosition(liabilityAccountId),
                ).value
            assertEquals(0L, liabilityPosition.classificationAmount.minorUnits)
            assertEquals(initialNetWorth, netWorthInr(env))
        }

    private suspend fun rawBalance(
        env: Fixture,
        accountId: AccountId,
    ): Long =
        assertIs<AppResult.Success<*>>(env.balanceService.getRawBalance(accountId))
            .let { result ->
                assertIs<io.github.tks18.pfetl.household.feature.accounts.domain.AccountRawBalance>(result.value)
                    .amount.minorUnits
            }

    private suspend fun netWorthInr(env: Fixture): Long {
        val positions =
            assertIs<AppResult.Success<List<AccountPosition>>>(
                env.balanceService.getPositionsForAccounts(setOf(sourceId, destinationId, liabilityAccountId)),
            ).value
        return positions.sumOf { it.netWorthContribution.minorUnits }
    }

    private fun assertZeroSideEffects(env: Fixture) {
        assertEquals(0, env.idGenerator.generatedCount)
        assertEquals(0, env.clock.nowReadCount)
        assertEquals(0, env.transfers.insertAttempts)
        assertTrue(env.transfers.pairs.isEmpty())
        assertTrue(env.transfers.records.isEmpty())
    }

    private inner class Fixture(
        extraAccounts: List<Account> = emptyList(),
        fixedIds: List<String>? = null,
        insertFailure: AppError? = null,
    ) {
        private val accountMap =
            (
                listOf(
                    sourceAccount,
                    destinationAccount,
                    hiddenDestinationAccount,
                    archivedAccount,
                    usdAccount,
                    liabilityAccount,
                ) + extraAccounts
            ).associateBy { it.id }

        private val currencyMap = mapOf(inr.id to inr, usd.id to usd)

        val idGenerator = SequenceIdGenerator(fixedIds)
        val clock = RecordingClock()
        val transfers = FakeTransferRepository(insertFailure)

        private val accounts =
            object : AccountReadRepository {
                override suspend fun get(id: AccountId): AppResult<Account?> = AppResult.Success(accountMap[id])

                override suspend fun listByIds(ids: Set<AccountId>): AppResult<List<Account>> =
                    AppResult.Success(ids.mapNotNull(accountMap::get))

                override suspend fun listByGroup(groupId: AccountGroupId): AppResult<List<Account>> = unused()

                override suspend fun listAll(): AppResult<List<Account>> = AppResult.Success(accountMap.values.toList())

                override suspend fun listActive(): AppResult<List<Account>> = unused()

                override suspend fun listSelectable(): AppResult<List<Account>> = unused()

                override suspend fun listIncludedInTotals(): AppResult<List<Account>> = unused()

                override suspend fun listArchived(): AppResult<List<Account>> = unused()
            }

        private val currencies =
            object : CurrencyReadRepository {
                override suspend fun get(id: CurrencyId): AppResult<Currency?> = AppResult.Success(currencyMap[id])

                override suspend fun getByCode(code: CurrencyCode): AppResult<Currency?> = unused()

                override suspend fun listActive(): AppResult<List<Currency>> = unused()

                override suspend fun listAll(): AppResult<List<Currency>> =
                    AppResult.Success(
                        currencyMap.values
                            .toList(),
                    )
            }

        private val transactionsRead =
            object : TransactionReadRepository {
                override suspend fun get(id: TransactionId): AppResult<TransactionRecord?> =
                    AppResult.Success(transfers.records[id])

                override suspend fun getOpeningBalanceByAccount(accountId: AccountId): AppResult<TransactionRecord?> =
                    unused()

                override suspend fun selectRawBalanceMinorForAccount(
                    accountId: AccountId,
                    asOfDate: HouseholdDate?,
                ): AppResult<Long> =
                    AppResult.Success(
                        transfers.records.values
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
                        transfers.records.values
                            .filter {
                                it.accountId in accountIds &&
                                    it.status == TransactionStatus.POSTED &&
                                    (asOfDate == null || it.financialDate <= asOfDate)
                            }.groupBy { it.accountId }
                            .mapValues { (_, items) -> items.sumOf { it.accountDeltaMinor } },
                    )

                override suspend fun selectRawBalancesMinorForAllAccounts(
                    asOfDate: HouseholdDate?,
                ): AppResult<Map<AccountId, Long>> = unused()
            }

        val balanceService = AccountBalanceService(accounts, currencies, transactionsRead)
        val service =
            TransferService(
                transfers = transfers,
                accounts = accounts,
                currencies = currencies,
                idGenerator = idGenerator,
                clock = clock,
            )

        fun seedBalance(
            accountId: AccountId,
            rawMinor: Long,
        ) {
            val suffix =
                (transfers.records.size + 1)
                    .toString()
                    .padStart(12, '0')
            val id = TransactionId.fromTrusted("70000000-0000-0000-0000-$suffix")
            transfers.records[id] =
                TransactionRecord(
                    id = id,
                    kind = TransactionKind.OPENING_BALANCE,
                    status = TransactionStatus.POSTED,
                    financialDate = HouseholdDate(2026, 1, 1),
                    accountId = accountId,
                    currencyId = inrId,
                    enteredMinorUnits = rawMinor,
                    accountDeltaMinor = rawMinor,
                    createdAt = baseCreatedAt,
                    updatedAt = baseCreatedAt,
                )
        }
    }

    private class FakeTransferRepository(
        private val insertFailure: AppError? = null,
    ) : TransferRepository {
        val pairs = linkedMapOf<TransferPairId, TransferPair>()
        val records = linkedMapOf<TransactionId, TransactionRecord>()
        var insertAttempts: Int = 0

        override suspend fun insertPair(
            pair: TransferPair,
            outLeg: TransactionRecord,
            inLeg: TransactionRecord,
        ): AppResult<Unit> {
            insertAttempts++
            if (insertFailure != null) {
                return AppResult.Failure(insertFailure)
            }
            pairs[pair.id] = pair
            records[outLeg.id] = outLeg
            records[inLeg.id] = inLeg
            return AppResult.Success(Unit)
        }

        override suspend fun getPair(id: TransferPairId): AppResult<PersistedTransfer?> {
            val pair = pairs[id] ?: return AppResult.Success(null)
            val outLeg = records[pair.outTransactionId] ?: return AppResult.Success(null)
            val inLeg = records[pair.inTransactionId] ?: return AppResult.Success(null)
            return AppResult.Success(PersistedTransfer(pair, outLeg, inLeg))
        }
    }

    private class SequenceIdGenerator(
        private val fixedIds: List<String>? = null,
    ) : IdGenerator {
        var generatedCount: Int = 0
            private set

        override fun nextUuidString(): String {
            generatedCount++
            if (fixedIds != null) {
                return fixedIds[generatedCount - 1]
            }
            return "80000000-0000-4000-8000-${generatedCount.toString().padStart(12, '0')}"
        }
    }

    private class RecordingClock : HouseholdClock {
        val nowValues = ArrayDeque<EpochMillis>()
        var nowReadCount: Int = 0
            private set

        override fun now(): EpochMillis {
            nowReadCount++
            return if (nowValues.isNotEmpty()) nowValues.removeFirst() else EpochMillis(1_000_000L)
        }

        override fun today(): HouseholdDate = HouseholdDate(2026, 2, 15)

        override fun currentZoneId(): TimeZoneId = TimeZoneId.fromTrusted("UTC")
    }

    private fun unused(): Nothing = error("Unexpected repository call during transfer service test.")

    private fun runSynchronousSuspend(block: suspend () -> Unit) {
        var completionResult: Result<Unit>? = null
        block.startCoroutine(
            Continuation(EmptyCoroutineContext) { result ->
                completionResult = result
            },
        )
        completionResult?.getOrThrow() ?: error("Suspend test body did not complete synchronously.")
    }
}

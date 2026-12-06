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
import io.github.tks18.pfetl.household.feature.currency.domain.RateDirection
import io.github.tks18.pfetl.household.feature.currency.domain.SymbolPosition
import io.github.tks18.pfetl.household.feature.transactions.application.port.TransactionReadRepository
import io.github.tks18.pfetl.household.feature.transactions.application.port.TransferRepository
import io.github.tks18.pfetl.household.feature.transactions.domain.PersistedCategorizedTransaction
import io.github.tks18.pfetl.household.feature.transactions.domain.PersistedTransfer
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionExchangeFact
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionId
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionKind
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionRecord
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionStatus
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferExchangeDerivation
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferPair
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferPairId
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.ExactRate
import io.github.tks18.pfetl.household.foundation.money.ExactRoundingMode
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
    private val jpyId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000003")
    private val bhdId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000004")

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
    private val jpy =
        Currency(
            id = jpyId,
            code = CurrencyCode.fromTrusted("JPY"),
            name = "Japanese Yen",
            symbol = "¥",
            decimalScale = 0,
            symbolPosition = SymbolPosition.BEFORE,
            lifecycle = CurrencyLifecycle.ACTIVE,
            sortOrder = 2,
        )
    private val bhd =
        Currency(
            id = bhdId,
            code = CurrencyCode.fromTrusted("BHD"),
            name = "Bahraini Dinar",
            symbol = "BD",
            decimalScale = 3,
            symbolPosition = SymbolPosition.BEFORE,
            lifecycle = CurrencyLifecycle.ACTIVE,
            sortOrder = 3,
        )

    private val sourceId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000001")
    private val destinationId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000002")
    private val hiddenDestinationId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000003")
    private val archivedAccountId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000004")
    private val usdAccountId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000005")
    private val liabilityAccountId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000006")
    private val missingCurrencyAccountId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000007")
    private val jpyAccountId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000009")
    private val bhdAccountId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000010")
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
    private val jpyAccount =
        Account(
            id = jpyAccountId,
            name = "Tokyo JPY",
            groupId = groupId,
            currencyId = jpyId,
            classification = AccountClassification.ASSET,
            behavior = AccountBehavior.STANDARD,
            sortOrder = 6,
            lifecycle = AccountLifecycle.ACTIVE,
            visibleInSelectors = true,
            includeInTotals = true,
            createdAt = baseCreatedAt,
            updatedAt = baseCreatedAt,
        )
    private val bhdAccount =
        Account(
            id = bhdAccountId,
            name = "Manama BHD",
            groupId = groupId,
            currencyId = bhdId,
            classification = AccountClassification.ASSET,
            behavior = AccountBehavior.STANDARD,
            sortOrder = 7,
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
            amountSpec = TransferAmountSpec.SameCurrency(MoneyAmount(25_000L, inr.code)),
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
            assertNull(created.exchangeFact)
            assertNull(persisted.exchangeFact)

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
                        defaultCommand.copy(
                            amountSpec = TransferAmountSpec.SameCurrency(MoneyAmount(invalidMinor, inr.code)),
                        ),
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
    fun same_currency_spec_with_cross_currency_accounts_and_amount_currency_mismatch_are_rejected() =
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
                            defaultCommand.copy(
                                amountSpec = TransferAmountSpec.SameCurrency(MoneyAmount(25_000L, usd.code)),
                            ),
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
    fun cross_currency_explicit_amounts_create_pair_with_derived_exact_rate_and_no_phantom_rows() =
        runSynchronousSuspend {
            val env = Fixture()
            // 10,000.00 INR -> 120.00 USD => exact rate 0.012
            val inrToUsd =
                assertIs<AppResult.Success<CreatedTransfer>>(
                    env.service.createTransfer(
                        CreateTransferCommand(
                            sourceAccountId = sourceId,
                            destinationAccountId = usdAccountId,
                            amountSpec =
                                TransferAmountSpec.CrossCurrencyAmounts(
                                    sourceAmount = MoneyAmount(1_000_000L, inr.code),
                                    destinationAmount = MoneyAmount(12_000L, usd.code),
                                ),
                            financialDate = selectedDate,
                            occurredAt = occurredAt,
                        ),
                    ),
                ).value

            assertEquals(1, env.transfers.pairs.size)
            assertEquals(2, env.transfers.records.size)
            assertEquals(inrId, inrToUsd.outLeg.currencyId)
            assertEquals(1_000_000L, inrToUsd.outLeg.enteredMinorUnits)
            assertEquals(-1_000_000L, inrToUsd.outLeg.accountDeltaMinor)
            assertEquals(usdId, inrToUsd.inLeg.currencyId)
            assertEquals(12_000L, inrToUsd.inLeg.enteredMinorUnits)
            assertEquals(12_000L, inrToUsd.inLeg.accountDeltaMinor)

            val inrFact = assertNotNull(inrToUsd.exchangeFact)
            assertEquals(inrToUsd.transferPairId, inrFact.transferPairId)
            assertEquals(inrId, inrFact.sourceCurrencyId)
            assertEquals(usdId, inrFact.destinationCurrencyId)
            assertEquals(MoneyAmount(1_000_000L, inr.code), inrFact.sourceAmount)
            assertEquals(MoneyAmount(12_000L, usd.code), inrFact.destinationAmount)
            assertEquals(ExactRate(12L, 3), inrFact.exactRate)
            assertEquals(RateDirection.DIRECT, inrFact.rateDirection)
            assertEquals(TransferExchangeDerivation.EXPLICIT_AMOUNTS, inrFact.derivation)
            assertEquals(ExactRoundingMode.HALF_UP, inrFact.roundingMode)
            assertEquals(0L, inrFact.roundingDeltaMinor)

            // 100.00 USD -> 8,350.00 INR => exact rate 83.5
            val usdToInr =
                assertIs<AppResult.Success<CreatedTransfer>>(
                    env.service.createTransfer(
                        CreateTransferCommand(
                            sourceAccountId = usdAccountId,
                            destinationAccountId = destinationId,
                            amountSpec =
                                TransferAmountSpec.CrossCurrencyAmounts(
                                    sourceAmount = MoneyAmount(10_000L, usd.code),
                                    destinationAmount = MoneyAmount(835_000L, inr.code),
                                ),
                            financialDate = selectedDate,
                        ),
                    ),
                ).value
            val usdFact = assertNotNull(usdToInr.exchangeFact)
            assertEquals(ExactRate(835L, 1), usdFact.exactRate)
            assertEquals(TransferExchangeDerivation.EXPLICIT_AMOUNTS, usdFact.derivation)

            // Non-terminating ratio: 300.00 INR -> 1.00 USD rounds deterministically at MAX_SCALE
            val repeating =
                assertIs<AppResult.Success<CreatedTransfer>>(
                    env.service.createTransfer(
                        CreateTransferCommand(
                            sourceAccountId = sourceId,
                            destinationAccountId = usdAccountId,
                            amountSpec =
                                TransferAmountSpec.CrossCurrencyAmounts(
                                    sourceAmount = MoneyAmount(30_000L, inr.code),
                                    destinationAmount = MoneyAmount(100L, usd.code),
                                    rateRoundingMode = ExactRoundingMode.HALF_UP,
                                ),
                            financialDate = selectedDate,
                        ),
                    ),
                ).value
            assertEquals(ExactRate(3_333_333_333L, 12), assertNotNull(repeating.exchangeFact).exactRate)
        }

    @Test
    fun cross_currency_by_rate_rounds_deterministically_across_scales_and_updates_balances_independently() =
        runSynchronousSuspend {
            val env = Fixture()
            env.seedBalance(sourceId, 500_000L, inrId)
            env.seedBalance(usdAccountId, 20_000L, usdId)
            env.seedBalance(jpyAccountId, 0L, jpyId)
            env.seedBalance(bhdAccountId, 0L, bhdId)

            // 100.40 INR (10_040 minor) * 0.0125 (125 * 10^-4) = 125.5 minor USD -> HALF_UP = 126 minor ($1.26)
            val halfUpUsd =
                assertIs<AppResult.Success<CreatedTransfer>>(
                    env.service.createTransfer(
                        CreateTransferCommand(
                            sourceAccountId = sourceId,
                            destinationAccountId = usdAccountId,
                            amountSpec =
                                TransferAmountSpec.CrossCurrencyByRate(
                                    sourceAmount = MoneyAmount(10_040L, inr.code),
                                    destinationCurrency = usd.code,
                                    rate = ExactRate(125L, 4),
                                    roundingMode = ExactRoundingMode.HALF_UP,
                                ),
                            financialDate = selectedDate,
                        ),
                    ),
                ).value
            val halfUpFact = assertNotNull(halfUpUsd.exchangeFact)
            assertEquals(126L, halfUpUsd.inLeg.enteredMinorUnits)
            assertEquals(126L, halfUpFact.destinationAmount.minorUnits)
            assertEquals(ExactRate(125L, 4), halfUpFact.exactRate)
            assertEquals(TransferExchangeDerivation.SOURCE_AMOUNT_AND_RATE, halfUpFact.derivation)
            assertEquals(ExactRoundingMode.HALF_UP, halfUpFact.roundingMode)
            assertEquals(1L, halfUpFact.roundingDeltaMinor)

            // 101.20 INR (10_120 minor) * 0.0125 = 126.5 minor USD -> HALF_EVEN = 126 minor (tie to even)
            val halfEvenUsd =
                assertIs<AppResult.Success<CreatedTransfer>>(
                    env.service.createTransfer(
                        CreateTransferCommand(
                            sourceAccountId = sourceId,
                            destinationAccountId = usdAccountId,
                            amountSpec =
                                TransferAmountSpec.CrossCurrencyByRate(
                                    sourceAmount = MoneyAmount(10_120L, inr.code),
                                    destinationCurrency = usd.code,
                                    rate = ExactRate(125L, 4),
                                    roundingMode = ExactRoundingMode.HALF_EVEN,
                                ),
                            financialDate = selectedDate,
                        ),
                    ),
                ).value
            assertEquals(126L, halfEvenUsd.inLeg.enteredMinorUnits)
            assertEquals(0L, assertNotNull(halfEvenUsd.exchangeFact).roundingDeltaMinor)

            // USD (scale 2) -> JPY (scale 0): 10.00 USD * 151.25 = 1512.5 JPY -> HALF_UP = 1513 JPY
            val usdToJpy =
                assertIs<AppResult.Success<CreatedTransfer>>(
                    env.service.createTransfer(
                        CreateTransferCommand(
                            sourceAccountId = usdAccountId,
                            destinationAccountId = jpyAccountId,
                            amountSpec =
                                TransferAmountSpec.CrossCurrencyByRate(
                                    sourceAmount = MoneyAmount(1_000L, usd.code),
                                    destinationCurrency = jpy.code,
                                    rate = ExactRate(15_125L, 2),
                                    roundingMode = ExactRoundingMode.HALF_UP,
                                ),
                            financialDate = selectedDate,
                        ),
                    ),
                ).value
            assertEquals(1_513L, usdToJpy.inLeg.enteredMinorUnits)
            assertEquals(1L, assertNotNull(usdToJpy.exchangeFact).roundingDeltaMinor)

            // JPY (scale 0) -> BHD (scale 3): 1000 JPY * 0.0025 = 2.500 BHD -> 2_500 minor BHD (exact)
            val jpyToBhd =
                assertIs<AppResult.Success<CreatedTransfer>>(
                    env.service.createTransfer(
                        CreateTransferCommand(
                            sourceAccountId = jpyAccountId,
                            destinationAccountId = bhdAccountId,
                            amountSpec =
                                TransferAmountSpec.CrossCurrencyByRate(
                                    sourceAmount = MoneyAmount(1_000L, jpy.code),
                                    destinationCurrency = bhd.code,
                                    rate = ExactRate(25L, 4),
                                    roundingMode = ExactRoundingMode.UNNECESSARY,
                                ),
                            financialDate = selectedDate,
                        ),
                    ),
                ).value
            assertEquals(2_500L, jpyToBhd.inLeg.enteredMinorUnits)
            assertEquals(0L, assertNotNull(jpyToBhd.exchangeFact).roundingDeltaMinor)

            // Only seeded (4) + 2*4 transfer legs = 12 records total; zero phantom rows.
            assertEquals(4, env.transfers.pairs.size)
            assertEquals(12, env.transfers.records.size)

            // Independent per-currency balances:
            // INR: 500_000 - 10_040 - 10_120 = 479_840
            // USD: 20_000 + 126 + 126 - 1_000 = 19_252
            // JPY: 0 + 1_513 - 1_000 = 513
            // BHD: 2_500
            assertEquals(479_840L, rawBalance(env, sourceId))
            assertEquals(19_252L, rawBalance(env, usdAccountId))
            assertEquals(513L, rawBalance(env, jpyAccountId))
            assertEquals(2_500L, rawBalance(env, bhdAccountId))
        }

    @Test
    fun cross_currency_invalid_specs_directions_currencies_overflow_and_zero_target_are_rejected() =
        runSynchronousSuspend {
            val cases =
                listOf(
                    // Zero / negative amounts in CrossCurrencyAmounts
                    CreateTransferCommand(
                        sourceAccountId = sourceId,
                        destinationAccountId = usdAccountId,
                        amountSpec =
                            TransferAmountSpec.CrossCurrencyAmounts(
                                sourceAmount = MoneyAmount(0L, inr.code),
                                destinationAmount = MoneyAmount(100L, usd.code),
                            ),
                        financialDate = selectedDate,
                    ) to ("sourceAmountMinor" to ValidationReason.OUT_OF_RANGE),
                    CreateTransferCommand(
                        sourceAccountId = sourceId,
                        destinationAccountId = usdAccountId,
                        amountSpec =
                            TransferAmountSpec.CrossCurrencyAmounts(
                                sourceAmount = MoneyAmount(10_000L, inr.code),
                                destinationAmount = MoneyAmount(-10L, usd.code),
                            ),
                        financialDate = selectedDate,
                    ) to ("destinationAmountMinor" to ValidationReason.OUT_OF_RANGE),
                    // Same currency in CrossCurrencyAmounts
                    CreateTransferCommand(
                        sourceAccountId = sourceId,
                        destinationAccountId = usdAccountId,
                        amountSpec =
                            TransferAmountSpec.CrossCurrencyAmounts(
                                sourceAmount = MoneyAmount(10_000L, inr.code),
                                destinationAmount = MoneyAmount(10_000L, inr.code),
                            ),
                        financialDate = selectedDate,
                    ) to ("destinationAmount" to ValidationReason.INVALID_STATE),
                    // Zero / negative in CrossCurrencyByRate
                    CreateTransferCommand(
                        sourceAccountId = sourceId,
                        destinationAccountId = usdAccountId,
                        amountSpec =
                            TransferAmountSpec.CrossCurrencyByRate(
                                sourceAmount = MoneyAmount(0L, inr.code),
                                destinationCurrency = usd.code,
                                rate = ExactRate(12L, 3),
                            ),
                        financialDate = selectedDate,
                    ) to ("sourceAmountMinor" to ValidationReason.OUT_OF_RANGE),
                    // Same currency in CrossCurrencyByRate
                    CreateTransferCommand(
                        sourceAccountId = sourceId,
                        destinationAccountId = usdAccountId,
                        amountSpec =
                            TransferAmountSpec.CrossCurrencyByRate(
                                sourceAmount = MoneyAmount(10_000L, inr.code),
                                destinationCurrency = inr.code,
                                rate = ExactRate(1L, 0),
                            ),
                        financialDate = selectedDate,
                    ) to ("destinationCurrency" to ValidationReason.INVALID_STATE),
                    // Inverted rateDirection
                    CreateTransferCommand(
                        sourceAccountId = sourceId,
                        destinationAccountId = usdAccountId,
                        amountSpec =
                            TransferAmountSpec.CrossCurrencyByRate(
                                sourceAmount = MoneyAmount(10_000L, inr.code),
                                destinationCurrency = usd.code,
                                rate = ExactRate(8_350L, 2),
                                rateDirection = RateDirection.INVERTED,
                            ),
                        financialDate = selectedDate,
                    ) to ("rateDirection" to ValidationReason.INVALID_STATE),
                    // Equal rateBaseCurrency and rateQuoteCurrency
                    CreateTransferCommand(
                        sourceAccountId = sourceId,
                        destinationAccountId = usdAccountId,
                        amountSpec =
                            TransferAmountSpec.CrossCurrencyByRate(
                                sourceAmount = MoneyAmount(10_000L, inr.code),
                                destinationCurrency = usd.code,
                                rate = ExactRate(12L, 3),
                                rateBaseCurrency = inr.code,
                                rateQuoteCurrency = inr.code,
                            ),
                        financialDate = selectedDate,
                    ) to ("rateQuoteCurrency" to ValidationReason.INVALID_STATE),
                    // Inverted/mismatched rate currency pair (USD -> INR instead of INR -> USD)
                    CreateTransferCommand(
                        sourceAccountId = sourceId,
                        destinationAccountId = usdAccountId,
                        amountSpec =
                            TransferAmountSpec.CrossCurrencyByRate(
                                sourceAmount = MoneyAmount(10_000L, inr.code),
                                destinationCurrency = usd.code,
                                rate = ExactRate(835L, 1),
                                rateBaseCurrency = usd.code,
                                rateQuoteCurrency = inr.code,
                            ),
                        financialDate = selectedDate,
                    ) to ("rateCurrencyPair" to ValidationReason.INVALID_STATE),
                    // Same-currency accounts given CrossCurrencyAmounts
                    CreateTransferCommand(
                        sourceAccountId = sourceId,
                        destinationAccountId = destinationId,
                        amountSpec =
                            TransferAmountSpec.CrossCurrencyAmounts(
                                sourceAmount = MoneyAmount(10_000L, inr.code),
                                destinationAmount = MoneyAmount(120L, usd.code),
                            ),
                        financialDate = selectedDate,
                    ) to ("amountSpec" to ValidationReason.INVALID_STATE),
                    // Same-currency accounts given CrossCurrencyByRate
                    CreateTransferCommand(
                        sourceAccountId = sourceId,
                        destinationAccountId = destinationId,
                        amountSpec =
                            TransferAmountSpec.CrossCurrencyByRate(
                                sourceAmount = MoneyAmount(10_000L, inr.code),
                                destinationCurrency = usd.code,
                                rate = ExactRate(12L, 3),
                            ),
                        financialDate = selectedDate,
                    ) to ("amountSpec" to ValidationReason.INVALID_STATE),
                    // Source currency mismatch against source account
                    CreateTransferCommand(
                        sourceAccountId = sourceId,
                        destinationAccountId = usdAccountId,
                        amountSpec =
                            TransferAmountSpec.CrossCurrencyAmounts(
                                sourceAmount = MoneyAmount(10_000L, jpy.code),
                                destinationAmount = MoneyAmount(100L, usd.code),
                            ),
                        financialDate = selectedDate,
                    ) to ("sourceAmount" to ValidationReason.INVALID_STATE),
                    // Destination currency mismatch against destination account
                    CreateTransferCommand(
                        sourceAccountId = sourceId,
                        destinationAccountId = usdAccountId,
                        amountSpec =
                            TransferAmountSpec.CrossCurrencyByRate(
                                sourceAmount = MoneyAmount(10_000L, inr.code),
                                destinationCurrency = jpy.code,
                                rate = ExactRate(18L, 1),
                            ),
                        financialDate = selectedDate,
                    ) to ("destinationCurrency" to ValidationReason.INVALID_STATE),
                    // UNNECESSARY rounding when rate derivation is non-terminating
                    CreateTransferCommand(
                        sourceAccountId = sourceId,
                        destinationAccountId = usdAccountId,
                        amountSpec =
                            TransferAmountSpec.CrossCurrencyAmounts(
                                sourceAmount = MoneyAmount(30_000L, inr.code),
                                destinationAmount = MoneyAmount(100L, usd.code),
                                rateRoundingMode = ExactRoundingMode.UNNECESSARY,
                            ),
                        financialDate = selectedDate,
                    ) to ("exactRate" to ValidationReason.INVALID_STATE),
                    // UNNECESSARY rounding when target minor units require rounding
                    CreateTransferCommand(
                        sourceAccountId = sourceId,
                        destinationAccountId = usdAccountId,
                        amountSpec =
                            TransferAmountSpec.CrossCurrencyByRate(
                                sourceAmount = MoneyAmount(10_040L, inr.code),
                                destinationCurrency = usd.code,
                                rate = ExactRate(125L, 4),
                                roundingMode = ExactRoundingMode.UNNECESSARY,
                            ),
                        financialDate = selectedDate,
                    ) to ("destinationAmount" to ValidationReason.INVALID_STATE),
                    // Conversion rounds down to zero minor units
                    CreateTransferCommand(
                        sourceAccountId = sourceId,
                        destinationAccountId = usdAccountId,
                        amountSpec =
                            TransferAmountSpec.CrossCurrencyByRate(
                                sourceAmount = MoneyAmount(1L, inr.code),
                                destinationCurrency = usd.code,
                                rate = ExactRate(1L, 3),
                                roundingMode = ExactRoundingMode.HALF_UP,
                            ),
                        financialDate = selectedDate,
                    ) to ("destinationAmount" to ValidationReason.OUT_OF_RANGE),
                    // Target minor-unit Long overflow
                    CreateTransferCommand(
                        sourceAccountId = usdAccountId,
                        destinationAccountId = sourceId,
                        amountSpec =
                            TransferAmountSpec.CrossCurrencyByRate(
                                sourceAmount = MoneyAmount(Long.MAX_VALUE / 2L, usd.code),
                                destinationCurrency = inr.code,
                                rate = ExactRate(10L, 0),
                            ),
                        financialDate = selectedDate,
                    ) to ("destinationAmount" to ValidationReason.OUT_OF_RANGE),
                )

            for ((command, expected) in cases) {
                val env = Fixture()
                val failure = assertIs<AppResult.Failure>(env.service.createTransfer(command))
                val error = assertIs<AppError.Validation>(failure.error)
                assertEquals(expected.first, error.field, "Unexpected error field for $command")
                assertEquals(expected.second, error.reason, "Unexpected error reason for $command")
                assertZeroSideEffects(env)
            }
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
                    retryEnv.service.createTransfer(
                        defaultCommand.copy(
                            amountSpec = TransferAmountSpec.SameCurrency(MoneyAmount(-500L, inr.code)),
                        ),
                    ),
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
                        amountSpec = TransferAmountSpec.SameCurrency(MoneyAmount(30_000L, inr.code)),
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
                        amountSpec = TransferAmountSpec.SameCurrency(MoneyAmount(15_000L, inr.code)),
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

    @Test
    fun update_transfer_edits_amount_accounts_date_and_preserves_identities_and_balances() =
        runSynchronousSuspend {
            val env = Fixture()
            env.seedBalance(sourceId, 100_000L)
            env.seedBalance(destinationId, 20_000L)
            env.seedBalance(liabilityAccountId, -15_000L)
            env.clock.nowValues.addLast(EpochMillis(1_000L))
            env.clock.nowValues.addLast(EpochMillis(2_500L))

            val created =
                assertIs<AppResult.Success<CreatedTransfer>>(
                    env.service.createTransfer(
                        CreateTransferCommand(
                            sourceAccountId = sourceId,
                            destinationAccountId = destinationId,
                            amountSpec = TransferAmountSpec.SameCurrency(MoneyAmount(30_000L, inr.code)),
                            financialDate = selectedDate,
                            occurredAt = occurredAt,
                        ),
                    ),
                ).value
            assertEquals(70_000L, rawBalance(env, sourceId))
            assertEquals(50_000L, rawBalance(env, destinationId))

            val newDate = HouseholdDate(2026, 2, 16)
            val newOccurredAt = EpochMillis(1_771_200_000_000L)
            val updated =
                assertIs<AppResult.Success<UpdatedTransfer>>(
                    env.service.updateTransfer(
                        UpdateTransferCommand(
                            transferPairId = created.transferPairId,
                            sourceAccountId = destinationId,
                            destinationAccountId = liabilityAccountId,
                            amountSpec = TransferAmountSpec.SameCurrency(MoneyAmount(10_000L, inr.code)),
                            financialDate = newDate,
                            occurredAt = newOccurredAt,
                            expectedUpdatedAt = created.pair.updatedAt,
                        ),
                    ),
                ).value

            assertEquals(created.transferPairId, updated.transferPairId)
            assertEquals(created.outTransactionId, updated.outTransactionId)
            assertEquals(created.inTransactionId, updated.inTransactionId)
            assertEquals(EpochMillis(1_000L), updated.createdAt)
            assertEquals(EpochMillis(2_500L), updated.updatedAt)
            assertEquals(newDate, updated.outLeg.financialDate)
            assertEquals(newOccurredAt, updated.outLeg.occurredAt)
            assertEquals(newDate, updated.inLeg.financialDate)
            assertEquals(newOccurredAt, updated.inLeg.occurredAt)
            assertEquals(destinationId, updated.outLeg.accountId)
            assertEquals(liabilityAccountId, updated.inLeg.accountId)
            assertEquals(-10_000L, updated.outLeg.accountDeltaMinor)
            assertEquals(10_000L, updated.inLeg.accountDeltaMinor)
            assertNull(updated.exchangeFact)
            assertEquals(100_000L, rawBalance(env, sourceId))
            assertEquals(10_000L, rawBalance(env, destinationId))
            assertEquals(-5_000L, rawBalance(env, liabilityAccountId))
        }

    @Test
    fun update_transfer_transitions_same_and_cross_currency_modes_atomically() =
        runSynchronousSuspend {
            val env = Fixture()
            env.seedBalance(sourceId, 100_000L, inrId)
            env.seedBalance(destinationId, 50_000L, inrId)
            env.seedBalance(usdAccountId, 1_000L, usdId)
            env.clock.nowValues.addLast(EpochMillis(1_000L))
            env.clock.nowValues.addLast(EpochMillis(2_000L))
            env.clock.nowValues.addLast(EpochMillis(3_000L))

            val created =
                assertIs<AppResult.Success<CreatedTransfer>>(
                    env.service.createTransfer(
                        CreateTransferCommand(
                            sourceAccountId = sourceId,
                            destinationAccountId = destinationId,
                            amountSpec = TransferAmountSpec.SameCurrency(MoneyAmount(25_000L, inr.code)),
                            financialDate = selectedDate,
                        ),
                    ),
                ).value
            assertNull(created.exchangeFact)

            // Same -> Cross currency creates exchange fact and keeps pair/leg IDs
            val rate = assertIs<AppResult.Success<ExactRate>>(ExactRate.parse("0.012")).value
            val cross =
                assertIs<AppResult.Success<UpdatedTransfer>>(
                    env.service.updateTransfer(
                        UpdateTransferCommand(
                            transferPairId = created.transferPairId,
                            sourceAccountId = sourceId,
                            destinationAccountId = usdAccountId,
                            amountSpec =
                                TransferAmountSpec.CrossCurrencyByRate(
                                    sourceAmount = MoneyAmount(20_000L, inr.code),
                                    destinationCurrency = usd.code,
                                    rate = rate,
                                ),
                            financialDate = selectedDate,
                            expectedUpdatedAt = created.pair.updatedAt,
                        ),
                    ),
                ).value
            assertEquals(created.transferPairId, cross.transferPairId)
            assertEquals(created.outTransactionId, cross.outTransactionId)
            assertEquals(created.inTransactionId, cross.inTransactionId)
            assertNotNull(cross.exchangeFact)
            assertEquals(240L, cross.inLeg.enteredMinorUnits)
            assertEquals(80_000L, rawBalance(env, sourceId))
            assertEquals(50_000L, rawBalance(env, destinationId))
            assertEquals(1_240L, rawBalance(env, usdAccountId))

            // Cross -> Same currency removes exchange fact and restores same-currency legs
            val sameAgain =
                assertIs<AppResult.Success<UpdatedTransfer>>(
                    env.service.updateTransfer(
                        UpdateTransferCommand(
                            transferPairId = created.transferPairId,
                            sourceAccountId = sourceId,
                            destinationAccountId = destinationId,
                            amountSpec = TransferAmountSpec.SameCurrency(MoneyAmount(15_000L, inr.code)),
                            financialDate = selectedDate,
                            expectedUpdatedAt = cross.updatedAt,
                        ),
                    ),
                ).value
            assertEquals(created.transferPairId, sameAgain.transferPairId)
            assertEquals(created.outTransactionId, sameAgain.outTransactionId)
            assertEquals(created.inTransactionId, sameAgain.inTransactionId)
            assertNull(sameAgain.exchangeFact)
            assertEquals(85_000L, rawBalance(env, sourceId))
            assertEquals(65_000L, rawBalance(env, destinationId))
            assertEquals(1_000L, rawBalance(env, usdAccountId))
        }

    @Test
    fun update_transfer_rejects_invalid_stale_and_injected_failures_without_mutating_original() =
        runSynchronousSuspend {
            val env =
                Fixture(
                    injectBetweenLegUpdatesFailure = AppError.StorageFailure("transfer.replacePair", "disk full"),
                )
            env.seedBalance(sourceId, 100_000L, inrId)
            env.seedBalance(destinationId, 20_000L, inrId)
            env.clock.nowValues.addLast(EpochMillis(1_000L))
            env.clock.nowValues.addLast(EpochMillis(2_000L))

            val created =
                assertIs<AppResult.Success<CreatedTransfer>>(
                    env.service.createTransfer(
                        CreateTransferCommand(
                            sourceAccountId = sourceId,
                            destinationAccountId = destinationId,
                            amountSpec = TransferAmountSpec.SameCurrency(MoneyAmount(10_000L, inr.code)),
                            financialDate = selectedDate,
                        ),
                    ),
                ).value
            val beforeSnapshot =
                assertIs<AppResult.Success<PersistedTransfer?>>(
                    env.transfers.getPair(created.transferPairId),
                ).value

            // Missing pair
            val missing =
                assertIs<AppResult.Failure>(
                    env.service.updateTransfer(
                        UpdateTransferCommand(
                            transferPairId = TransferPairId.fromTrusted("90000000-0000-4000-8000-000000000999"),
                            sourceAccountId = sourceId,
                            destinationAccountId = destinationId,
                            amountSpec = TransferAmountSpec.SameCurrency(MoneyAmount(5_000L, inr.code)),
                            financialDate = selectedDate,
                        ),
                    ),
                )
            assertIs<AppError.NotFound>(missing.error)

            // Invalid zero amount
            val invalidAmount =
                assertIs<AppResult.Failure>(
                    env.service.updateTransfer(
                        UpdateTransferCommand(
                            transferPairId = created.transferPairId,
                            sourceAccountId = sourceId,
                            destinationAccountId = destinationId,
                            amountSpec = TransferAmountSpec.SameCurrency(MoneyAmount(0L, inr.code)),
                            financialDate = selectedDate,
                        ),
                    ),
                )
            assertIs<AppError.Validation>(invalidAmount.error)

            // Same account
            val sameAccount =
                assertIs<AppResult.Failure>(
                    env.service.updateTransfer(
                        UpdateTransferCommand(
                            transferPairId = created.transferPairId,
                            sourceAccountId = sourceId,
                            destinationAccountId = sourceId,
                            amountSpec = TransferAmountSpec.SameCurrency(MoneyAmount(5_000L, inr.code)),
                            financialDate = selectedDate,
                        ),
                    ),
                )
            assertIs<AppError.Validation>(sameAccount.error)

            // Archived account
            val archived =
                assertIs<AppResult.Failure>(
                    env.service.updateTransfer(
                        UpdateTransferCommand(
                            transferPairId = created.transferPairId,
                            sourceAccountId = sourceId,
                            destinationAccountId = archivedAccountId,
                            amountSpec = TransferAmountSpec.SameCurrency(MoneyAmount(5_000L, inr.code)),
                            financialDate = selectedDate,
                        ),
                    ),
                )
            assertIs<AppError.Validation>(archived.error)

            // Stale expectedUpdatedAt
            val stale =
                assertIs<AppResult.Failure>(
                    env.service.updateTransfer(
                        UpdateTransferCommand(
                            transferPairId = created.transferPairId,
                            sourceAccountId = sourceId,
                            destinationAccountId = destinationId,
                            amountSpec = TransferAmountSpec.SameCurrency(MoneyAmount(5_000L, inr.code)),
                            financialDate = selectedDate,
                            expectedUpdatedAt = EpochMillis(999L),
                        ),
                    ),
                )
            assertIs<AppError.Conflict>(stale.error)

            // Injected failure between leg updates rolls back entire aggregate
            val injected =
                assertIs<AppResult.Failure>(
                    env.service.updateTransfer(
                        UpdateTransferCommand(
                            transferPairId = created.transferPairId,
                            sourceAccountId = sourceId,
                            destinationAccountId = destinationId,
                            amountSpec = TransferAmountSpec.SameCurrency(MoneyAmount(40_000L, inr.code)),
                            financialDate = selectedDate,
                            expectedUpdatedAt = created.pair.updatedAt,
                        ),
                    ),
                )
            assertIs<AppError.StorageFailure>(injected.error)

            assertEquals(
                beforeSnapshot,
                assertIs<AppResult.Success<PersistedTransfer?>>(env.transfers.getPair(created.transferPairId)).value,
            )
            assertEquals(90_000L, rawBalance(env, sourceId))
            assertEquals(30_000L, rawBalance(env, destinationId))
        }

    @Test
    fun delete_transfer_voids_pair_and_both_legs_retains_exchange_fact_and_reverts_balances_exactly() =
        runSynchronousSuspend {
            val env = Fixture()
            env.seedBalance(sourceId, 100_000L, inrId)
            env.seedBalance(usdAccountId, 2_000L, usdId)
            env.clock.nowValues.addLast(EpochMillis(1_000L))
            env.clock.nowValues.addLast(EpochMillis(2_500L))

            val created =
                assertIs<AppResult.Success<CreatedTransfer>>(
                    env.service.createTransfer(
                        CreateTransferCommand(
                            sourceAccountId = sourceId,
                            destinationAccountId = usdAccountId,
                            amountSpec =
                                TransferAmountSpec.CrossCurrencyAmounts(
                                    sourceAmount = MoneyAmount(25_000L, inr.code),
                                    destinationAmount = MoneyAmount(300L, usd.code),
                                ),
                            financialDate = selectedDate,
                            occurredAt = occurredAt,
                        ),
                    ),
                ).value
            assertEquals(75_000L, rawBalance(env, sourceId))
            assertEquals(2_300L, rawBalance(env, usdAccountId))

            val deleted =
                assertIs<AppResult.Success<DeletedTransfer>>(
                    env.service.deleteTransfer(
                        DeleteTransferCommand(
                            transferPairId = created.transferPairId,
                            expectedUpdatedAt = created.pair.updatedAt,
                        ),
                    ),
                ).value

            assertEquals(created.transferPairId, deleted.transferPairId)
            assertEquals(created.outTransactionId, deleted.outTransactionId)
            assertEquals(created.inTransactionId, deleted.inTransactionId)
            assertEquals(EpochMillis(2_500L), deleted.voidedAt)
            assertEquals(TransactionStatus.VOIDED, deleted.outLeg.status)
            assertEquals(TransactionStatus.VOIDED, deleted.inLeg.status)
            assertEquals(created.exchangeFact, deleted.exchangeFact)

            // Balances return exactly to pre-transfer state while historical pair remains readable
            assertEquals(100_000L, rawBalance(env, sourceId))
            assertEquals(2_000L, rawBalance(env, usdAccountId))
            val persisted =
                assertIs<AppResult.Success<PersistedTransfer?>>(
                    env.transfers.getPair(created.transferPairId),
                ).value
            assertNotNull(persisted)
            assertTrue(persisted.isVoided)
            assertEquals(created.exchangeFact, persisted.exchangeFact)
        }

    @Test
    fun delete_transfer_rejects_missing_already_voided_stale_and_injected_failures_without_partial_void() =
        runSynchronousSuspend {
            // Missing pair
            val missingEnv = Fixture()
            val missing =
                assertIs<AppResult.Failure>(
                    missingEnv.service.deleteTransfer(
                        DeleteTransferCommand(TransferPairId.fromTrusted("90000000-0000-4000-8000-000000000999")),
                    ),
                )
            assertIs<AppError.NotFound>(missing.error)

            // Injected failure between leg voids rolls back cleanly
            val rollbackEnv =
                Fixture(
                    injectBetweenLegVoidsFailure = AppError.StorageFailure("transfer.voidPair", "disk I/O failed"),
                )
            rollbackEnv.seedBalance(sourceId, 50_000L)
            rollbackEnv.seedBalance(destinationId, 10_000L)
            rollbackEnv.clock.nowValues.addLast(EpochMillis(1_000L))
            rollbackEnv.clock.nowValues.addLast(EpochMillis(2_000L))
            val created =
                assertIs<AppResult.Success<CreatedTransfer>>(
                    rollbackEnv.service.createTransfer(
                        CreateTransferCommand(
                            sourceAccountId = sourceId,
                            destinationAccountId = destinationId,
                            amountSpec = TransferAmountSpec.SameCurrency(MoneyAmount(15_000L, inr.code)),
                            financialDate = selectedDate,
                        ),
                    ),
                ).value

            // Stale expectedUpdatedAt rejected
            val stale =
                assertIs<AppResult.Failure>(
                    rollbackEnv.service.deleteTransfer(
                        DeleteTransferCommand(
                            transferPairId = created.transferPairId,
                            expectedUpdatedAt = EpochMillis(500L),
                        ),
                    ),
                )
            assertIs<AppError.Conflict>(stale.error)

            // Injected failure leaves both legs POSTED
            val injected =
                assertIs<AppResult.Failure>(
                    rollbackEnv.service.deleteTransfer(
                        DeleteTransferCommand(
                            transferPairId = created.transferPairId,
                            expectedUpdatedAt = created.pair.updatedAt,
                        ),
                    ),
                )
            assertIs<AppError.StorageFailure>(injected.error)
            val stillPosted =
                assertIs<AppResult.Success<PersistedTransfer?>>(
                    rollbackEnv.transfers.getPair(created.transferPairId),
                ).value
            assertNotNull(stillPosted)
            assertEquals(TransactionStatus.POSTED, stillPosted.outLeg.status)
            assertEquals(TransactionStatus.POSTED, stillPosted.inLeg.status)
            assertEquals(35_000L, rawBalance(rollbackEnv, sourceId))
            assertEquals(25_000L, rawBalance(rollbackEnv, destinationId))

            // Double-void rejected once voided cleanly
            val cleanEnv = Fixture()
            cleanEnv.seedBalance(sourceId, 50_000L)
            cleanEnv.seedBalance(destinationId, 10_000L)
            cleanEnv.clock.nowValues.addLast(EpochMillis(1_000L))
            cleanEnv.clock.nowValues.addLast(EpochMillis(2_000L))
            cleanEnv.clock.nowValues.addLast(EpochMillis(3_000L))
            val cleanCreated =
                assertIs<AppResult.Success<CreatedTransfer>>(
                    cleanEnv.service.createTransfer(
                        CreateTransferCommand(
                            sourceAccountId = sourceId,
                            destinationAccountId = destinationId,
                            amountSpec = TransferAmountSpec.SameCurrency(MoneyAmount(15_000L, inr.code)),
                            financialDate = selectedDate,
                        ),
                    ),
                ).value
            assertIs<AppResult.Success<DeletedTransfer>>(
                cleanEnv.service.deleteTransfer(DeleteTransferCommand(cleanCreated.transferPairId)),
            )
            val secondDelete =
                assertIs<AppResult.Failure>(
                    cleanEnv.service.deleteTransfer(DeleteTransferCommand(cleanCreated.transferPairId)),
                )
            assertIs<AppError.Validation>(secondDelete.error)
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
        replaceFailure: AppError? = null,
        injectBetweenLegUpdatesFailure: AppError? = null,
        injectBetweenLegVoidsFailure: AppError? = null,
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
                    jpyAccount,
                    bhdAccount,
                ) + extraAccounts
            ).associateBy { it.id }

        private val currencyMap =
            mapOf(
                inr.id to inr,
                usd.id to usd,
                jpy.id to jpy,
                bhd.id to bhd,
            )

        val idGenerator = SequenceIdGenerator(fixedIds)
        val clock = RecordingClock()
        val transfers =
            FakeTransferRepository(
                insertFailure = insertFailure,
                replaceFailure = replaceFailure,
                injectBetweenLegUpdatesFailure = injectBetweenLegUpdatesFailure,
                injectBetweenLegVoidsFailure = injectBetweenLegVoidsFailure,
            )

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

                override suspend fun getExchangeFact(id: TransactionId): AppResult<TransactionExchangeFact?> = unused()

                override suspend fun getWithExchangeFact(
                    id: TransactionId,
                ): AppResult<PersistedCategorizedTransaction?> = unused()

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
                getCategory = { AppResult.Success(null) },
            )

        fun seedBalance(
            accountId: AccountId,
            rawMinor: Long,
            currencyId: CurrencyId = inrId,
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
                    currencyId = currencyId,
                    enteredMinorUnits = rawMinor,
                    accountDeltaMinor = rawMinor,
                    createdAt = baseCreatedAt,
                    updatedAt = baseCreatedAt,
                )
        }
    }

    private class FakeTransferRepository(
        private val insertFailure: AppError? = null,
        private val replaceFailure: AppError? = null,
        private val injectBetweenLegUpdatesFailure: AppError? = null,
        private val injectBetweenLegVoidsFailure: AppError? = null,
    ) : TransferRepository {
        val pairs = linkedMapOf<TransferPairId, TransferPair>()
        val records = linkedMapOf<TransactionId, TransactionRecord>()
        var insertAttempts: Int = 0
        var replaceAttempts: Int = 0
        var voidAttempts: Int = 0

        override suspend fun insertPair(
            pair: TransferPair,
            outLeg: TransactionRecord,
            inLeg: TransactionRecord,
            fee: TransactionRecord?,
        ): AppResult<Unit> {
            insertAttempts++
            if (insertFailure != null) {
                return AppResult.Failure(insertFailure)
            }
            pairs[pair.id] = pair
            records[outLeg.id] = outLeg
            records[inLeg.id] = inLeg
            if (fee != null) records[fee.id] = fee
            return AppResult.Success(Unit)
        }

        override suspend fun replacePair(
            pair: TransferPair,
            outLeg: TransactionRecord,
            inLeg: TransactionRecord,
            expectedUpdatedAt: EpochMillis?,
            fee: TransactionRecord?,
        ): AppResult<PersistedTransfer> {
            replaceAttempts++
            val validation = pair.validateLegs(outLeg, inLeg)
            if (validation is AppResult.Failure) return validation
            val existingPair =
                pairs[pair.id]
                    ?: return AppResult.Failure(
                        AppError.NotFound(
                            entityKind = "TransferPair",
                            identifier = pair.id.value,
                            message = "Transfer '${pair.id.value}' does not exist.",
                        ),
                    )
            if (expectedUpdatedAt != null && existingPair.updatedAt != expectedUpdatedAt) {
                return AppResult.Failure(
                    AppError.Conflict(
                        reason = "stale_transfer_pair",
                        message = "Transfer '${pair.id.value}' changed after it was loaded.",
                    ),
                )
            }
            if (replaceFailure != null) {
                return AppResult.Failure(replaceFailure)
            }
            val snapshotPairs = LinkedHashMap(pairs)
            val snapshotRecords = LinkedHashMap(records)
            records[outLeg.id] = outLeg
            if (injectBetweenLegUpdatesFailure != null) {
                pairs.clear()
                pairs.putAll(snapshotPairs)
                records.clear()
                records.putAll(snapshotRecords)
                return AppResult.Failure(injectBetweenLegUpdatesFailure)
            }
            records[inLeg.id] = inLeg
            pairs[pair.id] = pair
            if (fee != null) records[fee.id] = fee
            return AppResult.Success(PersistedTransfer(pair, outLeg, inLeg, fee))
        }

        override suspend fun voidPair(
            id: TransferPairId,
            voidedAt: EpochMillis,
            expectedUpdatedAt: EpochMillis?,
        ): AppResult<PersistedTransfer> {
            voidAttempts++
            val existingPair =
                pairs[id]
                    ?: return AppResult.Failure(
                        AppError.NotFound(
                            entityKind = "TransferPair",
                            identifier = id.value,
                            message = "Transfer '${id.value}' does not exist.",
                        ),
                    )
            if (expectedUpdatedAt != null && existingPair.updatedAt != expectedUpdatedAt) {
                return AppResult.Failure(
                    AppError.Conflict(
                        reason = "stale_transfer_pair",
                        message = "Transfer '${id.value}' changed after it was loaded.",
                    ),
                )
            }
            val outLeg = records[existingPair.outTransactionId] ?: error("Missing out leg for '${id.value}'.")
            val inLeg = records[existingPair.inTransactionId] ?: error("Missing in leg for '${id.value}'.")
            val voidedOut =
                when (val result = outLeg.markVoided(voidedAt)) {
                    is AppResult.Success -> result.value
                    is AppResult.Failure -> return result
                }
            val voidedIn =
                when (val result = inLeg.markVoided(voidedAt)) {
                    is AppResult.Success -> result.value
                    is AppResult.Failure -> return result
                }
            val snapshotRecords = LinkedHashMap(records)
            records[voidedOut.id] = voidedOut
            if (injectBetweenLegVoidsFailure != null) {
                records.clear()
                records.putAll(snapshotRecords)
                return AppResult.Failure(injectBetweenLegVoidsFailure)
            }
            records[voidedIn.id] = voidedIn
            return AppResult.Success(PersistedTransfer(existingPair, voidedOut, voidedIn))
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

package io.github.tks18.pfetl.household.feature.transactions.application

import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountReadRepository
import io.github.tks18.pfetl.household.feature.accounts.domain.Account
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.categories.domain.Category
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryId
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryKind
import io.github.tks18.pfetl.household.feature.currency.application.port.CurrencyReadRepository
import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.RateDirection
import io.github.tks18.pfetl.household.feature.transactions.application.port.TransferRepository
import io.github.tks18.pfetl.household.feature.transactions.domain.CanonicalTransactionPolicy
import io.github.tks18.pfetl.household.feature.transactions.domain.PersistedTransfer
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionKind
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionPolicy
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionRecord
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionStatus
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferExchangeDerivation
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferExchangeFact
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferPair
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferPairId
import io.github.tks18.pfetl.household.feature.transactions.domain.nextTransactionId
import io.github.tks18.pfetl.household.feature.transactions.domain.nextTransferPairId
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.money.ExactRate
import io.github.tks18.pfetl.household.foundation.money.ExactRoundingMode
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.result.fold
import io.github.tks18.pfetl.household.foundation.result.map
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate

/**
 * Canonical application service for creating and atomically replacing validated same-currency
 * and cross-currency transfers as one [TransferPair] with outgoing (`TRANSFER_OUT`) and incoming
 * (`TRANSFER_IN`) ledger legs and, for cross-currency transfers, a [TransferExchangeFact].
 */
class TransferService(
    private val transfers: TransferRepository,
    private val accounts: AccountReadRepository,
    private val currencies: CurrencyReadRepository,
    private val idGenerator: IdGenerator,
    private val clock: HouseholdClock,
    private val getCategory: suspend (CategoryId) -> AppResult<Category?>,
    private val policy: TransactionPolicy = CanonicalTransactionPolicy,
) {
    suspend fun createTransfer(command: CreateTransferCommand): AppResult<CreatedTransfer> {
        val prepared =
            validateAndResolveTransfer(
                sourceAccountId = command.sourceAccountId,
                destinationAccountId = command.destinationAccountId,
                amountSpec = command.amountSpec,
            ).fold({ it }, { return AppResult.Failure(it) })

        val pairId = idGenerator.nextTransferPairId()
        val outTransactionId = idGenerator.nextTransactionId()
        val inTransactionId = idGenerator.nextTransactionId()
        if (outTransactionId == inTransactionId ||
            pairId.value == outTransactionId.value ||
            pairId.value == inTransactionId.value
        ) {
            return AppResult.Failure(
                AppError.Conflict(
                    reason = "duplicate_generated_transfer_identity",
                    message = "Generated transfer pair and leg identifiers must be distinct.",
                ),
            )
        }

        val createdAt = clock.now()
        val fee =
            command.fee?.let {
                prepareFee(it, command.financialDate, command.occurredAt, createdAt)
                    .fold({ it }, { return AppResult.Failure(it) })
            }
        if (fee != null && (fee.id == outTransactionId || fee.id == inTransactionId || fee.id.value == pairId.value)) {
            return AppResult.Failure(
                AppError.Conflict(
                    reason = "duplicate_generated_transfer_identity",
                    message = "Generated transfer fee identifier must be distinct from its pair and legs.",
                ),
            )
        }
        val pair =
            TransferPair(
                id = pairId,
                outTransactionId = outTransactionId,
                inTransactionId = inTransactionId,
                createdAt = createdAt,
                updatedAt = createdAt,
                exchangeFact = buildExchangeFact(pairId, prepared.resolved),
                feeTransactionId = fee?.id,
            )
        val outLeg =
            TransactionRecord(
                id = outTransactionId,
                kind = TransactionKind.TRANSFER_OUT,
                status = TransactionStatus.POSTED,
                financialDate = command.financialDate,
                occurredAt = command.occurredAt,
                accountId = prepared.source.id,
                currencyId = prepared.source.currencyId,
                categoryId = null,
                enteredMinorUnits = prepared.resolved.sourceAmount.minorUnits,
                accountDeltaMinor = prepared.resolved.outDeltaMinor,
                createdAt = createdAt,
                updatedAt = createdAt,
                voidedAt = null,
                transferPairId = pairId,
            )
        val inLeg =
            TransactionRecord(
                id = inTransactionId,
                kind = TransactionKind.TRANSFER_IN,
                status = TransactionStatus.POSTED,
                financialDate = command.financialDate,
                occurredAt = command.occurredAt,
                accountId = prepared.destination.id,
                currencyId = prepared.destination.currencyId,
                categoryId = null,
                enteredMinorUnits = prepared.resolved.destinationAmount.minorUnits,
                accountDeltaMinor = prepared.resolved.inDeltaMinor,
                createdAt = createdAt,
                updatedAt = createdAt,
                voidedAt = null,
                transferPairId = pairId,
            )

        return transfers.insertPair(pair = pair, outLeg = outLeg, inLeg = inLeg, fee = fee).map {
            CreatedTransfer(
                pair = pair,
                outLeg = outLeg,
                inLeg = inLeg,
                fee = fee,
            )
        }
    }

    suspend fun updateTransfer(command: UpdateTransferCommand): AppResult<UpdatedTransfer> {
        validateAmountSpecShape(command.amountSpec)?.let { return AppResult.Failure(it) }

        if (command.sourceAccountId == command.destinationAccountId) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "destinationAccountId",
                    reason = ValidationReason.INVALID_STATE,
                    message = "Source and destination accounts must differ.",
                ),
            )
        }

        val existing =
            transfers.getPair(command.transferPairId).fold({ it }, { return AppResult.Failure(it) })
                ?: return AppResult.Failure(
                    AppError.NotFound(
                        entityKind = "TransferPair",
                        identifier = command.transferPairId.value,
                        message = "Transfer '${command.transferPairId.value}' does not exist.",
                    ),
                )

        if (existing.outLeg.status != TransactionStatus.POSTED ||
            existing.inLeg.status != TransactionStatus.POSTED
        ) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "status",
                    reason = ValidationReason.INVALID_STATE,
                    message = "Voided transfer '${command.transferPairId.value}' cannot be edited.",
                ),
            )
        }

        if (command.expectedUpdatedAt != null && existing.pair.updatedAt != command.expectedUpdatedAt) {
            return AppResult.Failure(
                AppError.Conflict(
                    reason = "stale_transfer_pair",
                    message = "This transfer changed after it was loaded. Reload before saving.",
                ),
            )
        }

        val prepared =
            resolveAccountsAndAmounts(
                sourceAccountId = command.sourceAccountId,
                destinationAccountId = command.destinationAccountId,
                amountSpec = command.amountSpec,
            ).fold({ it }, { return AppResult.Failure(it) })

        val now = clock.now()
        if (now < existing.pair.createdAt ||
            now < existing.outLeg.createdAt ||
            now < existing.inLeg.createdAt
        ) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "updatedAt",
                    reason = ValidationReason.INVALID_STATE,
                    message = "Transfer updatedAt must not precede createdAt.",
                ),
            )
        }

        val priorUpdate = existing.pair.updatedAt.value
        if (priorUpdate == Long.MAX_VALUE) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "updatedAt",
                    reason = ValidationReason.OUT_OF_RANGE,
                    message = "Transfer update timestamp cannot be advanced.",
                ),
            )
        }
        val updatedAt = EpochMillis(maxOf(now.value, priorUpdate + 1))
        val fee =
            when (val change = command.feeChange) {
                TransferFeeChange.Keep ->
                    existing.fee?.copy(
                        financialDate = command.financialDate,
                        occurredAt = command.occurredAt,
                        updatedAt = maxOf(updatedAt, existing.fee.updatedAt),
                    )

                TransferFeeChange.Remove -> null

                is TransferFeeChange.Set ->
                    prepareFee(change.fee, command.financialDate, command.occurredAt, updatedAt, existing.fee)
                        .fold({ it }, { return AppResult.Failure(it) })
            }
        val updatedPair =
            TransferPair(
                id = existing.pair.id,
                outTransactionId = existing.pair.outTransactionId,
                inTransactionId = existing.pair.inTransactionId,
                createdAt = existing.pair.createdAt,
                updatedAt = updatedAt,
                exchangeFact = buildExchangeFact(existing.pair.id, prepared.resolved),
                feeTransactionId = fee?.id,
            )
        val updatedOutLeg =
            existing.outLeg.copy(
                financialDate = command.financialDate,
                occurredAt = command.occurredAt,
                accountId = prepared.source.id,
                currencyId = prepared.source.currencyId,
                categoryId = null,
                enteredMinorUnits = prepared.resolved.sourceAmount.minorUnits,
                accountDeltaMinor = prepared.resolved.outDeltaMinor,
                updatedAt = updatedAt,
                voidedAt = null,
            )
        val updatedInLeg =
            existing.inLeg.copy(
                financialDate = command.financialDate,
                occurredAt = command.occurredAt,
                accountId = prepared.destination.id,
                currencyId = prepared.destination.currencyId,
                categoryId = null,
                enteredMinorUnits = prepared.resolved.destinationAmount.minorUnits,
                accountDeltaMinor = prepared.resolved.inDeltaMinor,
                updatedAt = updatedAt,
                voidedAt = null,
            )

        return transfers
            .replacePair(
                pair = updatedPair,
                outLeg = updatedOutLeg,
                inLeg = updatedInLeg,
                expectedUpdatedAt = existing.pair.updatedAt,
                fee = fee,
            ).map { persisted ->
                UpdatedTransfer(
                    pair = persisted.pair,
                    outLeg = persisted.outLeg,
                    inLeg = persisted.inLeg,
                    fee = persisted.fee,
                )
            }
    }

    /**
     * Logically voids a posted transfer aggregate (`POSTED -> VOIDED`) while retaining pair
     * identity, both leg records, and any owned exchange fact as historical truth.
     */
    suspend fun deleteTransfer(command: DeleteTransferCommand): AppResult<DeletedTransfer> {
        val existing =
            transfers.getPair(command.transferPairId).fold({ it }, { return AppResult.Failure(it) })
                ?: return AppResult.Failure(
                    AppError.NotFound(
                        entityKind = "TransferPair",
                        identifier = command.transferPairId.value,
                        message = "Transfer '${command.transferPairId.value}' does not exist.",
                    ),
                )

        preflightDeletion(existing)?.let { return AppResult.Failure(it) }

        if (command.expectedUpdatedAt != null && existing.pair.updatedAt != command.expectedUpdatedAt) {
            return AppResult.Failure(
                AppError.Conflict(
                    reason = "stale_transfer_pair",
                    message = "This transfer changed after it was loaded. Reload before deleting.",
                ),
            )
        }

        val voidedAt = clock.now()
        if (voidedAt < existing.pair.createdAt ||
            voidedAt < existing.outLeg.createdAt ||
            voidedAt < existing.inLeg.createdAt
        ) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "voidedAt",
                    reason = ValidationReason.INVALID_STATE,
                    message = "Transfer voidedAt must not precede createdAt.",
                ),
            )
        }

        return transfers
            .voidPair(
                id = command.transferPairId,
                voidedAt = maxOf(voidedAt, existing.pair.updatedAt),
                expectedUpdatedAt = existing.pair.updatedAt,
            ).map { persisted ->
                DeletedTransfer(
                    pair = persisted.pair,
                    outLeg = persisted.outLeg,
                    inLeg = persisted.inLeg,
                    fee = persisted.fee,
                )
            }
    }

    private fun preflightDeletion(existing: PersistedTransfer): AppError? {
        if (existing.outLeg.status != TransactionStatus.POSTED ||
            existing.inLeg.status != TransactionStatus.POSTED
        ) {
            return AppError.Validation(
                field = "status",
                reason = ValidationReason.INVALID_STATE,
                message = "Transfer '${existing.pair.id.value}' is already voided.",
            )
        }
        return null
    }

    private suspend fun validateAndResolveTransfer(
        sourceAccountId: AccountId,
        destinationAccountId: AccountId,
        amountSpec: TransferAmountSpec,
    ): AppResult<PreparedTransfer> {
        validateAmountSpecShape(amountSpec)?.let { return AppResult.Failure(it) }

        if (sourceAccountId == destinationAccountId) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "destinationAccountId",
                    reason = ValidationReason.INVALID_STATE,
                    message = "Source and destination accounts must differ.",
                ),
            )
        }

        return resolveAccountsAndAmounts(
            sourceAccountId = sourceAccountId,
            destinationAccountId = destinationAccountId,
            amountSpec = amountSpec,
        )
    }

    private suspend fun resolveAccountsAndAmounts(
        sourceAccountId: AccountId,
        destinationAccountId: AccountId,
        amountSpec: TransferAmountSpec,
    ): AppResult<PreparedTransfer> {
        val source =
            loadActiveAccount(
                accountId = sourceAccountId,
                field = "sourceAccountId",
                roleLabel = "Source",
            ).fold({ it }, { return AppResult.Failure(it) })

        val destination =
            loadActiveAccount(
                accountId = destinationAccountId,
                field = "destinationAccountId",
                roleLabel = "Destination",
            ).fold({ it }, { return AppResult.Failure(it) })

        val resolved =
            if (source.currencyId == destination.currencyId) {
                resolveSameCurrency(
                    spec = amountSpec,
                    source = source,
                    destination = destination,
                ).fold({ it }, { return AppResult.Failure(it) })
            } else {
                resolveCrossCurrency(
                    spec = amountSpec,
                    source = source,
                    destination = destination,
                ).fold({ it }, { return AppResult.Failure(it) })
            }
        return AppResult.Success(PreparedTransfer(source = source, destination = destination, resolved = resolved))
    }

    private fun buildExchangeFact(
        pairId: TransferPairId,
        resolved: ResolvedTransfer,
    ): TransferExchangeFact? =
        resolved.exchangeTemplate?.let { template ->
            TransferExchangeFact(
                transferPairId = pairId,
                sourceCurrencyId = template.sourceCurrencyId,
                destinationCurrencyId = template.destinationCurrencyId,
                sourceAmount = resolved.sourceAmount,
                destinationAmount = resolved.destinationAmount,
                exactRate = template.exactRate,
                rateDirection = RateDirection.DIRECT,
                derivation = template.derivation,
                roundingMode = template.roundingMode,
                roundingDeltaMinor = template.roundingDeltaMinor,
            )
        }

    private fun validateAmountSpecShape(spec: TransferAmountSpec): AppError.Validation? =
        when (spec) {
            is TransferAmountSpec.SameCurrency ->
                if (spec.amount.minorUnits <= 0L) {
                    AppError.Validation(
                        field = "enteredAmountMinor",
                        reason = ValidationReason.OUT_OF_RANGE,
                        message = "Transfer amount must be strictly positive.",
                    )
                } else {
                    null
                }

            is TransferAmountSpec.CrossCurrencyAmounts ->
                when {
                    spec.sourceAmount.minorUnits <= 0L ->
                        AppError.Validation(
                            field = "sourceAmountMinor",
                            reason = ValidationReason.OUT_OF_RANGE,
                            message = "Transfer source amount must be strictly positive.",
                        )

                    spec.destinationAmount.minorUnits <= 0L ->
                        AppError.Validation(
                            field = "destinationAmountMinor",
                            reason = ValidationReason.OUT_OF_RANGE,
                            message = "Transfer destination amount must be strictly positive.",
                        )

                    spec.sourceAmount.currency == spec.destinationAmount.currency ->
                        AppError.Validation(
                            field = "destinationAmount",
                            reason = ValidationReason.INVALID_STATE,
                            message = "Cross-currency transfer requires distinct source and destination currencies.",
                        )

                    else -> null
                }

            is TransferAmountSpec.CrossCurrencyByRate ->
                when {
                    spec.sourceAmount.minorUnits <= 0L ->
                        AppError.Validation(
                            field = "sourceAmountMinor",
                            reason = ValidationReason.OUT_OF_RANGE,
                            message = "Transfer source amount must be strictly positive.",
                        )

                    spec.sourceAmount.currency == spec.destinationCurrency ->
                        AppError.Validation(
                            field = "destinationCurrency",
                            reason = ValidationReason.INVALID_STATE,
                            message = "Cross-currency transfer requires distinct source and destination currencies.",
                        )

                    spec.rateDirection != RateDirection.DIRECT ->
                        AppError.Validation(
                            field = "rateDirection",
                            reason = ValidationReason.INVALID_STATE,
                            message =
                                "Transfer exchange rate direction must be DIRECT " +
                                    "(1 source currency = rate destination currency).",
                        )

                    spec.rateBaseCurrency == spec.rateQuoteCurrency ->
                        AppError.Validation(
                            field = "rateQuoteCurrency",
                            reason = ValidationReason.INVALID_STATE,
                            message = "Exchange rate base and quote currencies must differ.",
                        )

                    spec.rateBaseCurrency != spec.sourceAmount.currency ||
                        spec.rateQuoteCurrency != spec.destinationCurrency ->
                        AppError.Validation(
                            field = "rateCurrencyPair",
                            reason = ValidationReason.INVALID_STATE,
                            message =
                                "Rate currency pair '${spec.rateBaseCurrency.value} -> " +
                                    "${spec.rateQuoteCurrency.value}' must match transfer direction " +
                                    "'${spec.sourceAmount.currency.value} -> ${spec.destinationCurrency.value}'.",
                        )

                    else -> null
                }
        }

    private suspend fun resolveSameCurrency(
        spec: TransferAmountSpec,
        source: Account,
        destination: Account,
    ): AppResult<ResolvedTransfer> {
        if (spec !is TransferAmountSpec.SameCurrency) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "amountSpec",
                    reason = ValidationReason.INVALID_STATE,
                    message =
                        "Same-currency accounts sharing currency '${source.currencyId.value}' cannot use " +
                            "a cross-currency specification or exchange fact.",
                ),
            )
        }

        val currency =
            loadCurrency(source.currencyId).fold({ it }, { return AppResult.Failure(it) })
        if (currency.code != spec.amount.currency) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "enteredAmount",
                    reason = ValidationReason.INVALID_STATE,
                    message =
                        "Transfer currency '${spec.amount.currency.value}' does not match " +
                            "account currency '${currency.code.value}'.",
                ),
            )
        }

        val outSemantics =
            policy
                .validateAndDerive(
                    kind = TransactionKind.TRANSFER_OUT,
                    enteredAmount = spec.amount,
                    account = source,
                    accountCurrency = currency,
                    category = null,
                ).fold({ it }, { return AppResult.Failure(it) })
        val inSemantics =
            policy
                .validateAndDerive(
                    kind = TransactionKind.TRANSFER_IN,
                    enteredAmount = spec.amount,
                    account = destination,
                    accountCurrency = currency,
                    category = null,
                ).fold({ it }, { return AppResult.Failure(it) })

        return AppResult.Success(
            ResolvedTransfer(
                sourceAmount = spec.amount,
                destinationAmount = spec.amount,
                outDeltaMinor = outSemantics.accountDeltaMinor,
                inDeltaMinor = inSemantics.accountDeltaMinor,
                exchangeTemplate = null,
            ),
        )
    }

    private suspend fun resolveCrossCurrency(
        spec: TransferAmountSpec,
        source: Account,
        destination: Account,
    ): AppResult<ResolvedTransfer> {
        if (spec is TransferAmountSpec.SameCurrency) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "destinationAccountId",
                    reason = ValidationReason.INVALID_STATE,
                    message =
                        "Source account currency '${source.currencyId.value}' does not match " +
                            "destination account currency '${destination.currencyId.value}'.",
                ),
            )
        }

        val sourceCurrency = loadCurrency(source.currencyId).fold({ it }, { return AppResult.Failure(it) })
        val destinationCurrency = loadCurrency(destination.currencyId).fold({ it }, { return AppResult.Failure(it) })
        if (sourceCurrency.code == destinationCurrency.code) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "destinationAccountId",
                    reason = ValidationReason.INVALID_STATE,
                    message = "Cross-currency transfer requires distinct source and destination currency codes.",
                ),
            )
        }

        val sourceAmount: MoneyAmount
        val destinationAmount: MoneyAmount
        val template: ExchangeTemplate

        when (spec) {
            is TransferAmountSpec.CrossCurrencyAmounts -> {
                if (spec.sourceAmount.currency != sourceCurrency.code) {
                    return AppResult.Failure(
                        AppError.Validation(
                            field = "sourceAmount",
                            reason = ValidationReason.INVALID_STATE,
                            message =
                                "Source transfer currency '${spec.sourceAmount.currency.value}' does not match " +
                                    "source account currency '${sourceCurrency.code.value}'.",
                        ),
                    )
                }
                if (spec.destinationAmount.currency != destinationCurrency.code) {
                    return AppResult.Failure(
                        AppError.Validation(
                            field = "destinationAmount",
                            reason = ValidationReason.INVALID_STATE,
                            message =
                                "Destination transfer currency '${spec.destinationAmount.currency.value}' does not " +
                                    "match destination account currency '${destinationCurrency.code.value}'.",
                        ),
                    )
                }
                val derivedRate =
                    try {
                        ExactRate.deriveFromAmounts(
                            sourceMinorUnits = spec.sourceAmount.minorUnits,
                            sourceScale = sourceCurrency.decimalScale,
                            destinationMinorUnits = spec.destinationAmount.minorUnits,
                            destinationScale = destinationCurrency.decimalScale,
                            roundingMode = spec.rateRoundingMode,
                        )
                    } catch (arithmetic: ArithmeticException) {
                        val message = arithmetic.message ?: "Exact rate derivation failed."
                        val reason =
                            if (message.contains("Rounding necessary", ignoreCase = true)) {
                                ValidationReason.INVALID_STATE
                            } else {
                                ValidationReason.OUT_OF_RANGE
                            }
                        return AppResult.Failure(
                            AppError.Validation(
                                field = "exactRate",
                                reason = reason,
                                message = message,
                            ),
                        )
                    }
                sourceAmount = spec.sourceAmount
                destinationAmount = spec.destinationAmount
                template =
                    ExchangeTemplate(
                        sourceCurrencyId = sourceCurrency.id,
                        destinationCurrencyId = destinationCurrency.id,
                        exactRate = derivedRate,
                        derivation = TransferExchangeDerivation.EXPLICIT_AMOUNTS,
                        roundingMode = spec.rateRoundingMode,
                        roundingDeltaMinor = 0L,
                    )
            }

            is TransferAmountSpec.CrossCurrencyByRate -> {
                if (spec.sourceAmount.currency != sourceCurrency.code) {
                    return AppResult.Failure(
                        AppError.Validation(
                            field = "sourceAmount",
                            reason = ValidationReason.INVALID_STATE,
                            message =
                                "Source transfer currency '${spec.sourceAmount.currency.value}' does not match " +
                                    "source account currency '${sourceCurrency.code.value}'.",
                        ),
                    )
                }
                if (spec.destinationCurrency != destinationCurrency.code) {
                    return AppResult.Failure(
                        AppError.Validation(
                            field = "destinationCurrency",
                            reason = ValidationReason.INVALID_STATE,
                            message =
                                "Destination currency '${spec.destinationCurrency.value}' does not match " +
                                    "destination account currency '${destinationCurrency.code.value}'.",
                        ),
                    )
                }
                val conversion =
                    try {
                        spec.rate.convertMinorUnitsDirect(
                            amountMinorUnits = spec.sourceAmount.minorUnits,
                            sourceScale = sourceCurrency.decimalScale,
                            targetScale = destinationCurrency.decimalScale,
                            roundingMode = spec.roundingMode,
                        )
                    } catch (arithmetic: ArithmeticException) {
                        val message = arithmetic.message ?: "Cross-currency transfer conversion failed."
                        val reason =
                            if (message.contains("Rounding necessary", ignoreCase = true)) {
                                ValidationReason.INVALID_STATE
                            } else {
                                ValidationReason.OUT_OF_RANGE
                            }
                        return AppResult.Failure(
                            AppError.Validation(
                                field = "destinationAmount",
                                reason = reason,
                                message = message,
                            ),
                        )
                    }
                if (conversion.targetMinorUnits <= 0L) {
                    return AppResult.Failure(
                        AppError.Validation(
                            field = "destinationAmount",
                            reason = ValidationReason.OUT_OF_RANGE,
                            message =
                                "Converted destination amount cannot be represented as a positive minor-unit " +
                                    "value in '${destinationCurrency.code.value}'.",
                        ),
                    )
                }
                sourceAmount = spec.sourceAmount
                destinationAmount =
                    MoneyAmount(
                        minorUnits = conversion.targetMinorUnits,
                        currency = destinationCurrency.code,
                    )
                template =
                    ExchangeTemplate(
                        sourceCurrencyId = sourceCurrency.id,
                        destinationCurrencyId = destinationCurrency.id,
                        exactRate = spec.rate,
                        derivation = TransferExchangeDerivation.SOURCE_AMOUNT_AND_RATE,
                        roundingMode = spec.roundingMode,
                        roundingDeltaMinor = conversion.roundingDeltaMinor,
                    )
            }
        }

        val outSemantics =
            policy
                .validateAndDerive(
                    kind = TransactionKind.TRANSFER_OUT,
                    enteredAmount = sourceAmount,
                    account = source,
                    accountCurrency = sourceCurrency,
                    category = null,
                ).fold({ it }, { return AppResult.Failure(it) })
        val inSemantics =
            policy
                .validateAndDerive(
                    kind = TransactionKind.TRANSFER_IN,
                    enteredAmount = destinationAmount,
                    account = destination,
                    accountCurrency = destinationCurrency,
                    category = null,
                ).fold({ it }, { return AppResult.Failure(it) })

        return AppResult.Success(
            ResolvedTransfer(
                sourceAmount = sourceAmount,
                destinationAmount = destinationAmount,
                outDeltaMinor = outSemantics.accountDeltaMinor,
                inDeltaMinor = inSemantics.accountDeltaMinor,
                exchangeTemplate = template,
            ),
        )
    }

    private suspend fun prepareFee(
        spec: TransferFeeSpec,
        financialDate: HouseholdDate,
        occurredAt: EpochMillis?,
        updatedAt: EpochMillis,
        existing: TransactionRecord? = null,
    ): AppResult<TransactionRecord> {
        if (spec.amount.minorUnits <= 0) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "feeAmount",
                    reason = ValidationReason.OUT_OF_RANGE,
                    message = "Transfer fee must be greater than zero.",
                ),
            )
        }
        val account =
            loadActiveAccount(spec.accountId, field = "feeAccountId", roleLabel = "Fee")
                .fold({ it }, { return AppResult.Failure(it) })
        if (existing?.accountId != account.id) {
            val selectable = account.requireSelectableForNewUserEntry(field = "feeAccountId")
            if (selectable is AppResult.Failure) return selectable
        }
        val currency = loadCurrency(account.currencyId).fold({ it }, { return AppResult.Failure(it) })
        val category =
            getCategory(spec.categoryId).fold({ it }, { return AppResult.Failure(it) })
                ?: return AppResult.Failure(
                    AppError.NotFound(
                        entityKind = "Category",
                        identifier = spec.categoryId.value,
                        message = "Transfer fee category does not exist.",
                    ),
                )
        val eligible =
            category.requireSelectableForNewUserEntry(expectedKind = CategoryKind.EXPENSE, field = "feeCategoryId")
        if (eligible is AppResult.Failure) return eligible
        val delta =
            policy
                .validateAndDerive(TransactionKind.EXPENSE, spec.amount, account, currency, category)
                .fold({ it.accountDeltaMinor }, { return AppResult.Failure(it) })
        return AppResult.Success(
            TransactionRecord(
                id = existing?.id ?: idGenerator.nextTransactionId(),
                kind = TransactionKind.EXPENSE,
                status = TransactionStatus.POSTED,
                financialDate = financialDate,
                occurredAt = occurredAt,
                accountId = account.id,
                currencyId = currency.id,
                categoryId = category.id,
                enteredMinorUnits = spec.amount.minorUnits,
                accountDeltaMinor = delta,
                createdAt = existing?.createdAt ?: updatedAt,
                updatedAt = if (existing == null) updatedAt else maxOf(existing.updatedAt, updatedAt),
            ),
        )
    }

    private suspend fun loadCurrency(currencyId: CurrencyId): AppResult<Currency> {
        val currency = currencies.get(currencyId).fold({ it }, { return AppResult.Failure(it) })
        return if (currency != null) {
            AppResult.Success(currency)
        } else {
            AppResult.Failure(
                AppError.NotFound(
                    entityKind = "Currency",
                    identifier = currencyId.value,
                    message = "Currency '${currencyId.value}' does not exist.",
                ),
            )
        }
    }

    private suspend fun loadActiveAccount(
        accountId: AccountId,
        field: String,
        roleLabel: String,
    ): AppResult<Account> {
        val account =
            accounts.get(accountId).fold({ it }, { return AppResult.Failure(it) })
                ?: return AppResult.Failure(
                    AppError.NotFound(
                        entityKind = "Account",
                        identifier = accountId.value,
                        message = "$roleLabel account '${accountId.value}' does not exist.",
                    ),
                )
        return account.requireActiveForNewFinancialActivity(field = field)
    }

    private data class PreparedTransfer(
        val source: Account,
        val destination: Account,
        val resolved: ResolvedTransfer,
    )

    private data class ResolvedTransfer(
        val sourceAmount: MoneyAmount,
        val destinationAmount: MoneyAmount,
        val outDeltaMinor: Long,
        val inDeltaMinor: Long,
        val exchangeTemplate: ExchangeTemplate?,
    )

    private data class ExchangeTemplate(
        val sourceCurrencyId: CurrencyId,
        val destinationCurrencyId: CurrencyId,
        val exactRate: ExactRate,
        val derivation: TransferExchangeDerivation,
        val roundingMode: ExactRoundingMode,
        val roundingDeltaMinor: Long,
    )
}

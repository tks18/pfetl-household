package io.github.tks18.pfetl.household.feature.transactions.data

import app.cash.sqldelight.db.SqlDriver
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.RateDirection
import io.github.tks18.pfetl.household.feature.transactions.application.port.TransferRepository
import io.github.tks18.pfetl.household.feature.transactions.domain.PersistedTransfer
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionId
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionRecord
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferExchangeDerivation
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferExchangeFact
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferPair
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferPairId
import io.github.tks18.pfetl.household.foundation.concurrency.AppDispatchers
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.ExactRate
import io.github.tks18.pfetl.household.foundation.money.ExactRoundingMode
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.infrastructure.database.household.SelectTransferPair
import io.github.tks18.pfetl.household.infrastructure.database.household.generated.HouseholdDatabase
import io.github.tks18.pfetl.household.infrastructure.database.runDatabaseCall
import kotlinx.coroutines.withContext

internal class SqlDelightTransferRepository(
    driver: SqlDriver,
    private val dispatchers: AppDispatchers,
) : TransferRepository {
    private val database = HouseholdDatabase(driver)

    override suspend fun insertPair(
        pair: TransferPair,
        outLeg: TransactionRecord,
        inLeg: TransactionRecord,
    ): AppResult<Unit> =
        withContext(dispatchers.io) {
            val validation = pair.validateLegs(outLeg, inLeg)
            if (validation is AppResult.Failure) return@withContext validation

            runTransactionWriteCallWithResult(
                operation = "transfer.insertPair",
                transactionId = null,
                accountId = null,
            ) {
                database.transactionWithResult {
                    val transactions = database.transactionQueries
                    val pairs = database.transferPairQueries
                    if (pairs.selectTransferPair(pair.id.value).executeAsOneOrNull() != null ||
                        transactions.selectTransactionById(outLeg.id.value).executeAsOneOrNull() != null ||
                        transactions.selectTransactionById(inLeg.id.value).executeAsOneOrNull() != null
                    ) {
                        rollback(
                            AppResult.Failure(
                                AppError.Conflict(
                                    reason = "duplicate_transfer_identity",
                                    message = "The pair ID or a transfer leg ID is already in use.",
                                ),
                            ),
                        )
                    }

                    val fact = pair.exchangeFact
                    transactions.insertRecord(outLeg)
                    transactions.insertRecord(inLeg)
                    pairs.insertTransferPair(
                        transferPairId = pair.id.value,
                        transferOutTransactionId = outLeg.id.value,
                        transferInTransactionId = inLeg.id.value,
                        createdAtEpochMs = pair.createdAt.value,
                        updatedAtEpochMs = pair.updatedAt.value,
                        fxSourceCurrencyId = fact?.sourceCurrencyId?.value,
                        fxDestinationCurrencyId = fact?.destinationCurrencyId?.value,
                        fxSourceMinorUnits = fact?.sourceAmount?.minorUnits,
                        fxDestinationMinorUnits = fact?.destinationAmount?.minorUnits,
                        fxRateUnscaled = fact?.exactRate?.unscaled,
                        fxRateScale = fact?.exactRate?.scale?.toLong(),
                        fxRateDirection = fact?.rateDirection?.toDatabaseToken(),
                        fxDerivation = fact?.derivation?.toDatabaseToken(),
                        fxRoundingMode = fact?.roundingMode?.toDatabaseToken(),
                        fxRoundingDeltaMinor = fact?.roundingDeltaMinor,
                    )
                    AppResult.Success(Unit)
                }
            }
        }

    override suspend fun getPair(id: TransferPairId): AppResult<PersistedTransfer?> =
        withContext(dispatchers.io) {
            runDatabaseCall("transfer.getPair") {
                database.transactionWithResult {
                    val row =
                        database.transferPairQueries.selectTransferPair(id.value).executeAsOneOrNull()
                            ?: return@transactionWithResult null
                    val pairId = TransferPairId.fromTrusted(row.transfer_pair_id)
                    val pair =
                        TransferPair(
                            id = pairId,
                            outTransactionId = TransactionId.fromTrusted(row.transfer_out_transaction_id),
                            inTransactionId = TransactionId.fromTrusted(row.transfer_in_transaction_id),
                            createdAt = EpochMillis(row.created_at_epoch_ms),
                            updatedAt = EpochMillis(row.updated_at_epoch_ms),
                            exchangeFact = row.toExchangeFactOrNull(pairId),
                        )
                    val outLeg = readLeg(pair.outTransactionId)
                    val inLeg = readLeg(pair.inTransactionId)
                    check(pair.validateLegs(outLeg, inLeg) is AppResult.Success) {
                        "Stored transfer pair has inconsistent legs."
                    }
                    PersistedTransfer(pair, outLeg, inLeg)
                }
            }
        }

    private fun readLeg(id: TransactionId): TransactionRecord =
        checkNotNull(database.transactionQueries.selectTransactionById(id.value).executeAsOneOrNull()) {
            "Stored transfer pair references a missing transaction."
        }.toDomain()
}

private fun SelectTransferPair.toExchangeFactOrNull(pairId: TransferPairId): TransferExchangeFact? {
    val fields =
        listOf(
            fx_source_currency_id,
            fx_source_currency_code,
            fx_destination_currency_id,
            fx_destination_currency_code,
            fx_source_minor_units,
            fx_destination_minor_units,
            fx_rate_unscaled,
            fx_rate_scale,
            fx_rate_direction,
            fx_derivation,
            fx_rounding_mode,
            fx_rounding_delta_minor,
        )
    if (fields.all { it == null }) {
        return null
    }
    check(fields.all { it != null }) {
        "Corrupt partial transfer exchange fact in transfer_pair '$transfer_pair_id'."
    }
    val sourceCurrencyId = CurrencyId.fromTrusted(requireNotNull(fx_source_currency_id))
    val sourceCurrencyCode = CurrencyCode.fromTrusted(requireNotNull(fx_source_currency_code))
    val destinationCurrencyId = CurrencyId.fromTrusted(requireNotNull(fx_destination_currency_id))
    val destinationCurrencyCode = CurrencyCode.fromTrusted(requireNotNull(fx_destination_currency_code))
    val sourceMinorUnits = requireNotNull(fx_source_minor_units)
    val destinationMinorUnits = requireNotNull(fx_destination_minor_units)
    val rateUnscaled = requireNotNull(fx_rate_unscaled)
    val rateScaleLong = requireNotNull(fx_rate_scale)
    check(rateScaleLong in 0L..ExactRate.MAX_SCALE.toLong()) {
        "Corrupt fx_rate_scale '$rateScaleLong' in transfer_pair '$transfer_pair_id'."
    }
    return TransferExchangeFact(
        transferPairId = pairId,
        sourceCurrencyId = sourceCurrencyId,
        destinationCurrencyId = destinationCurrencyId,
        sourceAmount = MoneyAmount(minorUnits = sourceMinorUnits, currency = sourceCurrencyCode),
        destinationAmount = MoneyAmount(minorUnits = destinationMinorUnits, currency = destinationCurrencyCode),
        exactRate = ExactRate(unscaled = rateUnscaled, scale = rateScaleLong.toInt()),
        rateDirection = parseRateDirection(requireNotNull(fx_rate_direction)),
        derivation = parseTransferExchangeDerivation(requireNotNull(fx_derivation)),
        roundingMode = parseExactRoundingMode(requireNotNull(fx_rounding_mode)),
        roundingDeltaMinor = requireNotNull(fx_rounding_delta_minor),
    )
}

private fun RateDirection.toDatabaseToken(): String =
    when (this) {
        RateDirection.DIRECT -> "DIRECT"
        RateDirection.INVERTED -> "INVERTED"
    }

private fun parseRateDirection(token: String): RateDirection =
    when (token) {
        "DIRECT" -> RateDirection.DIRECT
        else -> throw IllegalStateException("Unsupported fx_rate_direction '$token' in transfer_pair.")
    }

private fun TransferExchangeDerivation.toDatabaseToken(): String =
    when (this) {
        TransferExchangeDerivation.EXPLICIT_AMOUNTS -> "EXPLICIT_AMOUNTS"
        TransferExchangeDerivation.SOURCE_AMOUNT_AND_RATE -> "SOURCE_AMOUNT_AND_RATE"
    }

private fun parseTransferExchangeDerivation(token: String): TransferExchangeDerivation =
    when (token) {
        "EXPLICIT_AMOUNTS" -> TransferExchangeDerivation.EXPLICIT_AMOUNTS
        "SOURCE_AMOUNT_AND_RATE" -> TransferExchangeDerivation.SOURCE_AMOUNT_AND_RATE
        else -> throw IllegalStateException("Unsupported fx_derivation '$token' in transfer_pair.")
    }

private fun ExactRoundingMode.toDatabaseToken(): String =
    when (this) {
        ExactRoundingMode.UNNECESSARY -> "UNNECESSARY"
        ExactRoundingMode.HALF_UP -> "HALF_UP"
        ExactRoundingMode.HALF_EVEN -> "HALF_EVEN"
        ExactRoundingMode.DOWN -> "DOWN"
        ExactRoundingMode.UP -> "UP"
    }

private fun parseExactRoundingMode(token: String): ExactRoundingMode =
    when (token) {
        "UNNECESSARY" -> ExactRoundingMode.UNNECESSARY
        "HALF_UP" -> ExactRoundingMode.HALF_UP
        "HALF_EVEN" -> ExactRoundingMode.HALF_EVEN
        "DOWN" -> ExactRoundingMode.DOWN
        "UP" -> ExactRoundingMode.UP
        else -> throw IllegalStateException("Unsupported fx_rounding_mode '$token' in transfer_pair.")
    }

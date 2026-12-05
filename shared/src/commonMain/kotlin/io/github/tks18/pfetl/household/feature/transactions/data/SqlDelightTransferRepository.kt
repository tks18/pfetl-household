package io.github.tks18.pfetl.household.feature.transactions.data

import app.cash.sqldelight.db.SqlDriver
import io.github.tks18.pfetl.household.feature.transactions.application.port.TransferRepository
import io.github.tks18.pfetl.household.feature.transactions.domain.PersistedTransfer
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionId
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionRecord
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferPair
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferPairId
import io.github.tks18.pfetl.household.foundation.concurrency.AppDispatchers
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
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

                    transactions.insertRecord(outLeg)
                    transactions.insertRecord(inLeg)
                    pairs.insertTransferPair(
                        transferPairId = pair.id.value,
                        transferOutTransactionId = outLeg.id.value,
                        transferInTransactionId = inLeg.id.value,
                        createdAtEpochMs = pair.createdAt.value,
                        updatedAtEpochMs = pair.updatedAt.value,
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
                    val pair =
                        TransferPair(
                            id = TransferPairId.fromTrusted(row.transfer_pair_id),
                            outTransactionId = TransactionId.fromTrusted(row.transfer_out_transaction_id),
                            inTransactionId = TransactionId.fromTrusted(row.transfer_in_transaction_id),
                            createdAt = EpochMillis(row.created_at_epoch_ms),
                            updatedAt = EpochMillis(row.updated_at_epoch_ms),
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

package io.github.tks18.pfetl.household.feature.transactions.application

import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountReadRepository
import io.github.tks18.pfetl.household.feature.accounts.domain.Account
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.currency.application.port.CurrencyReadRepository
import io.github.tks18.pfetl.household.feature.transactions.application.port.TransferRepository
import io.github.tks18.pfetl.household.feature.transactions.domain.CanonicalTransactionPolicy
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionKind
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionPolicy
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionRecord
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionStatus
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferPair
import io.github.tks18.pfetl.household.feature.transactions.domain.nextTransactionId
import io.github.tks18.pfetl.household.feature.transactions.domain.nextTransferPairId
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.result.fold
import io.github.tks18.pfetl.household.foundation.result.map
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock

/**
 * Canonical application service for creating validated same-currency transfers as one atomic
 * [TransferPair] with outgoing (`TRANSFER_OUT`) and incoming (`TRANSFER_IN`) ledger legs.
 */
class TransferService(
    private val transfers: TransferRepository,
    private val accounts: AccountReadRepository,
    private val currencies: CurrencyReadRepository,
    private val idGenerator: IdGenerator,
    private val clock: HouseholdClock,
    private val policy: TransactionPolicy = CanonicalTransactionPolicy,
) {
    suspend fun createTransfer(command: CreateTransferCommand): AppResult<CreatedTransfer> {
        if (command.amount.minorUnits <= 0L) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "enteredAmountMinor",
                    reason = ValidationReason.OUT_OF_RANGE,
                    message = "Transfer amount must be strictly positive.",
                ),
            )
        }
        if (command.sourceAccountId == command.destinationAccountId) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "destinationAccountId",
                    reason = ValidationReason.INVALID_STATE,
                    message = "Source and destination accounts must differ.",
                ),
            )
        }

        val source =
            loadActiveAccount(
                accountId = command.sourceAccountId,
                field = "sourceAccountId",
                roleLabel = "Source",
            ).fold({ it }, { return AppResult.Failure(it) })

        val destination =
            loadActiveAccount(
                accountId = command.destinationAccountId,
                field = "destinationAccountId",
                roleLabel = "Destination",
            ).fold({ it }, { return AppResult.Failure(it) })

        if (source.currencyId != destination.currencyId) {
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

        val currency =
            currencies.get(source.currencyId).fold({ it }, { return AppResult.Failure(it) })
                ?: return AppResult.Failure(
                    AppError.NotFound(
                        entityKind = "Currency",
                        identifier = source.currencyId.value,
                        message = "Currency '${source.currencyId.value}' does not exist.",
                    ),
                )
        if (currency.code != command.amount.currency) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "enteredAmount",
                    reason = ValidationReason.INVALID_STATE,
                    message =
                        "Transfer currency '${command.amount.currency.value}' does not match " +
                            "account currency '${currency.code.value}'.",
                ),
            )
        }

        val outSemantics =
            policy
                .validateAndDerive(
                    kind = TransactionKind.TRANSFER_OUT,
                    enteredAmount = command.amount,
                    account = source,
                    accountCurrency = currency,
                    category = null,
                ).fold({ it }, { return AppResult.Failure(it) })
        val inSemantics =
            policy
                .validateAndDerive(
                    kind = TransactionKind.TRANSFER_IN,
                    enteredAmount = command.amount,
                    account = destination,
                    accountCurrency = currency,
                    category = null,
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
        val pair =
            TransferPair(
                id = pairId,
                outTransactionId = outTransactionId,
                inTransactionId = inTransactionId,
                createdAt = createdAt,
                updatedAt = createdAt,
            )
        val outLeg =
            TransactionRecord(
                id = outTransactionId,
                kind = TransactionKind.TRANSFER_OUT,
                status = TransactionStatus.POSTED,
                financialDate = command.financialDate,
                occurredAt = command.occurredAt,
                accountId = source.id,
                currencyId = source.currencyId,
                categoryId = null,
                enteredMinorUnits = command.amount.minorUnits,
                accountDeltaMinor = outSemantics.accountDeltaMinor,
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
                accountId = destination.id,
                currencyId = destination.currencyId,
                categoryId = null,
                enteredMinorUnits = command.amount.minorUnits,
                accountDeltaMinor = inSemantics.accountDeltaMinor,
                createdAt = createdAt,
                updatedAt = createdAt,
                voidedAt = null,
                transferPairId = pairId,
            )

        return transfers.insertPair(pair = pair, outLeg = outLeg, inLeg = inLeg).map {
            CreatedTransfer(
                pair = pair,
                outLeg = outLeg,
                inLeg = inLeg,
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
}

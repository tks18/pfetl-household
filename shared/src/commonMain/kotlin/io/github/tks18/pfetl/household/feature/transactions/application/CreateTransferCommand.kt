package io.github.tks18.pfetl.household.feature.transactions.application

import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionId
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionRecord
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferPair
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferPairId
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate

/**
 * Explicit command to create an atomic same-currency transfer between two active accounts.
 *
 * Direction is expressed strictly by [sourceAccountId] -> [destinationAccountId]; [amount] must
 * be strictly positive and denominated in the shared currency of both accounts.
 */
data class CreateTransferCommand(
    val sourceAccountId: AccountId,
    val destinationAccountId: AccountId,
    val amount: MoneyAmount,
    val financialDate: HouseholdDate,
    val occurredAt: EpochMillis? = null,
)

/**
 * Created logical transfer identity and canonical leg records returned only after atomic
 * persistence commits.
 */
data class CreatedTransfer(
    val pair: TransferPair,
    val outLeg: TransactionRecord,
    val inLeg: TransactionRecord,
) {
    val transferPairId: TransferPairId
        get() = pair.id

    val outTransactionId: TransactionId
        get() = outLeg.id

    val inTransactionId: TransactionId
        get() = inLeg.id

    val createdAt: EpochMillis
        get() = pair.createdAt
}

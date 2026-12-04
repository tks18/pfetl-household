package io.github.tks18.pfetl.household.feature.transactions.domain

import io.github.tks18.pfetl.household.foundation.id.HouseholdId
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.id.nextCanonicalUuid
import io.github.tks18.pfetl.household.foundation.id.parseHouseholdId
import io.github.tks18.pfetl.household.foundation.id.trustedHouseholdId
import io.github.tks18.pfetl.household.foundation.result.AppResult
import kotlin.jvm.JvmInline

/**
 * Strongly typed UUID-backed identity for a canonical ledger [TransactionRecord].
 */
@JvmInline
value class TransactionId private constructor(
    override val value: String,
) : HouseholdId {
    override fun toString(): String = value

    companion object {
        fun parse(raw: String): AppResult<TransactionId> =
            parseHouseholdId(field = "transactionId", raw = raw, wrap = ::TransactionId)

        fun fromTrusted(value: String): TransactionId =
            trustedHouseholdId(field = "transactionId", value = value, wrap = ::TransactionId)
    }
}

fun IdGenerator.nextTransactionId(): TransactionId = TransactionId.fromTrusted(nextCanonicalUuid())

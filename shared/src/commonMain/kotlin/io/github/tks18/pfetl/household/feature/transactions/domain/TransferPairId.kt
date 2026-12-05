package io.github.tks18.pfetl.household.feature.transactions.domain

import io.github.tks18.pfetl.household.foundation.id.HouseholdId
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.id.nextCanonicalUuid
import io.github.tks18.pfetl.household.foundation.id.parseHouseholdId
import io.github.tks18.pfetl.household.foundation.id.trustedHouseholdId
import io.github.tks18.pfetl.household.foundation.result.AppResult
import kotlin.jvm.JvmInline

/**
 * Strongly typed UUID-backed identity for a logical [TransferPair].
 */
@JvmInline
value class TransferPairId private constructor(
    override val value: String,
) : HouseholdId {
    override fun toString(): String = value

    companion object {
        fun parse(raw: String): AppResult<TransferPairId> =
            parseHouseholdId(field = "transferPairId", raw = raw, wrap = ::TransferPairId)

        fun fromTrusted(value: String): TransferPairId =
            trustedHouseholdId(field = "transferPairId", value = value, wrap = ::TransferPairId)
    }
}

fun IdGenerator.nextTransferPairId(): TransferPairId = TransferPairId.fromTrusted(nextCanonicalUuid())

package io.github.tks18.pfetl.household.feature.currency.domain

import io.github.tks18.pfetl.household.foundation.id.HouseholdId
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.id.nextCanonicalUuid
import io.github.tks18.pfetl.household.foundation.id.parseHouseholdId
import io.github.tks18.pfetl.household.foundation.id.trustedHouseholdId
import io.github.tks18.pfetl.household.foundation.result.AppResult
import kotlin.jvm.JvmInline

/**
 * Strongly typed UUID-backed identity for an immutable [ExchangeRateFact].
 */
@JvmInline
value class ExchangeRateId private constructor(
    override val value: String,
) : HouseholdId {
    override fun toString(): String = value

    companion object {
        fun parse(raw: String): AppResult<ExchangeRateId> =
            parseHouseholdId(field = "exchangeRateId", raw = raw, wrap = ::ExchangeRateId)

        fun fromTrusted(value: String): ExchangeRateId =
            trustedHouseholdId(field = "exchangeRateId", value = value, wrap = ::ExchangeRateId)
    }
}

fun IdGenerator.nextExchangeRateId(): ExchangeRateId = ExchangeRateId.fromTrusted(nextCanonicalUuid())

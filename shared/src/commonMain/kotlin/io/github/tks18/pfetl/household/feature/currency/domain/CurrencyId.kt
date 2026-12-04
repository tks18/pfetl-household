package io.github.tks18.pfetl.household.feature.currency.domain

import io.github.tks18.pfetl.household.foundation.id.HouseholdId
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.id.nextCanonicalUuid
import io.github.tks18.pfetl.household.foundation.id.parseHouseholdId
import io.github.tks18.pfetl.household.foundation.id.trustedHouseholdId
import io.github.tks18.pfetl.household.foundation.result.AppResult
import kotlin.jvm.JvmInline

/**
 * Strongly typed UUID-backed identity for a persisted [Currency].
 * Distinct from [io.github.tks18.pfetl.household.foundation.money.CurrencyCode].
 */
@JvmInline
value class CurrencyId private constructor(
    override val value: String,
) : HouseholdId {
    override fun toString(): String = value

    companion object {
        fun parse(raw: String): AppResult<CurrencyId> =
            parseHouseholdId(field = "currencyId", raw = raw, wrap = ::CurrencyId)

        fun fromTrusted(value: String): CurrencyId =
            trustedHouseholdId(field = "currencyId", value = value, wrap = ::CurrencyId)
    }
}

fun IdGenerator.nextCurrencyId(): CurrencyId = CurrencyId.fromTrusted(nextCanonicalUuid())

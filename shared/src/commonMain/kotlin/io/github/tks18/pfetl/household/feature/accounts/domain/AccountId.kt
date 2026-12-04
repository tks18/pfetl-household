package io.github.tks18.pfetl.household.feature.accounts.domain

import io.github.tks18.pfetl.household.foundation.id.HouseholdId
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.id.nextCanonicalUuid
import io.github.tks18.pfetl.household.foundation.id.parseHouseholdId
import io.github.tks18.pfetl.household.foundation.id.trustedHouseholdId
import io.github.tks18.pfetl.household.foundation.result.AppResult
import kotlin.jvm.JvmInline

/**
 * Strongly typed UUID-backed identity for a household [Account].
 */
@JvmInline
value class AccountId private constructor(
    override val value: String,
) : HouseholdId {
    override fun toString(): String = value

    companion object {
        fun parse(raw: String): AppResult<AccountId> =
            parseHouseholdId(field = "accountId", raw = raw, wrap = ::AccountId)

        fun fromTrusted(value: String): AccountId =
            trustedHouseholdId(field = "accountId", value = value, wrap = ::AccountId)
    }
}

fun IdGenerator.nextAccountId(): AccountId = AccountId.fromTrusted(nextCanonicalUuid())

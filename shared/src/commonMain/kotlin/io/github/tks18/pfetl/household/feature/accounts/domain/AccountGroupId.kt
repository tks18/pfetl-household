package io.github.tks18.pfetl.household.feature.accounts.domain

import io.github.tks18.pfetl.household.foundation.id.HouseholdId
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.id.nextCanonicalUuid
import io.github.tks18.pfetl.household.foundation.id.parseHouseholdId
import io.github.tks18.pfetl.household.foundation.id.trustedHouseholdId
import io.github.tks18.pfetl.household.foundation.result.AppResult
import kotlin.jvm.JvmInline

/**
 * Strongly typed UUID-backed identity for an organizational [AccountGroup].
 */
@JvmInline
value class AccountGroupId private constructor(
    override val value: String,
) : HouseholdId {
    override fun toString(): String = value

    companion object {
        fun parse(raw: String): AppResult<AccountGroupId> =
            parseHouseholdId(field = "accountGroupId", raw = raw, wrap = ::AccountGroupId)

        fun fromTrusted(value: String): AccountGroupId =
            trustedHouseholdId(field = "accountGroupId", value = value, wrap = ::AccountGroupId)
    }
}

fun IdGenerator.nextAccountGroupId(): AccountGroupId = AccountGroupId.fromTrusted(nextCanonicalUuid())

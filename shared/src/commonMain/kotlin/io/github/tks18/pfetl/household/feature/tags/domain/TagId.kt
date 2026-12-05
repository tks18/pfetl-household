package io.github.tks18.pfetl.household.feature.tags.domain

import io.github.tks18.pfetl.household.foundation.id.HouseholdId
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.id.nextCanonicalUuid
import io.github.tks18.pfetl.household.foundation.id.parseHouseholdId
import io.github.tks18.pfetl.household.foundation.id.trustedHouseholdId
import io.github.tks18.pfetl.household.foundation.result.AppResult
import kotlin.jvm.JvmInline

/**
 * Strongly typed UUID-backed identity for a canonical [Tag].
 * Preserved across renames, reorders, visibility toggles, and archival.
 */
@JvmInline
value class TagId private constructor(
    override val value: String,
) : HouseholdId {
    override fun toString(): String = value

    companion object {
        fun parse(raw: String): AppResult<TagId> = parseHouseholdId(field = "tagId", raw = raw, wrap = ::TagId)

        fun fromTrusted(value: String): TagId = trustedHouseholdId(field = "tagId", value = value, wrap = ::TagId)
    }
}

fun IdGenerator.nextTagId(): TagId = TagId.fromTrusted(nextCanonicalUuid())

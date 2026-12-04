package io.github.tks18.pfetl.household.feature.categories.domain

import io.github.tks18.pfetl.household.foundation.id.HouseholdId
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.id.nextCanonicalUuid
import io.github.tks18.pfetl.household.foundation.id.parseHouseholdId
import io.github.tks18.pfetl.household.foundation.id.trustedHouseholdId
import io.github.tks18.pfetl.household.foundation.result.AppResult
import kotlin.jvm.JvmInline

/**
 * Strongly typed UUID-backed identity for a canonical [Category].
 * Preserved across renames, moves, visibility toggles, and archival.
 */
@JvmInline
value class CategoryId private constructor(
    override val value: String,
) : HouseholdId {
    override fun toString(): String = value

    companion object {
        fun parse(raw: String): AppResult<CategoryId> =
            parseHouseholdId(field = "categoryId", raw = raw, wrap = ::CategoryId)

        fun fromTrusted(value: String): CategoryId =
            trustedHouseholdId(field = "categoryId", value = value, wrap = ::CategoryId)
    }
}

fun IdGenerator.nextCategoryId(): CategoryId = CategoryId.fromTrusted(nextCanonicalUuid())

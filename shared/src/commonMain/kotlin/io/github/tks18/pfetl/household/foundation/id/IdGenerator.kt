package io.github.tks18.pfetl.household.foundation.id

import io.github.tks18.pfetl.household.foundation.result.fold

/**
 * Injected source of UUID strings. Production adapters supply random UUIDs; tests supply
 * deterministic sequences without touching domain policy.
 */
fun interface IdGenerator {
    fun nextUuidString(): String
}

fun IdGenerator.nextCanonicalUuid(): String =
    UuidFormat.parseCanonical("generatedUuid", nextUuidString()).fold(
        onSuccess = { normalized -> normalized },
        onFailure = { error -> throw IllegalStateException(error.message) },
    )

inline fun <T : HouseholdId> IdGenerator.nextId(wrap: (String) -> T): T = wrap(nextCanonicalUuid())

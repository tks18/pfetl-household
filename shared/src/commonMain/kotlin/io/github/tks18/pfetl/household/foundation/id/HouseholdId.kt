package io.github.tks18.pfetl.household.foundation.id

import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.result.flatMap
import io.github.tks18.pfetl.household.foundation.result.fold
import kotlin.jvm.JvmInline

/**
 * Common sealed contract for all strongly typed, UUID-backed business identifiers.
 * SQLite integer row IDs must never be exposed as domain identities.
 */
sealed interface HouseholdId {
    val value: String
}

@JvmInline
value class AccountId private constructor(
    override val value: String,
) : HouseholdId {
    companion object {
        fun parse(raw: String): AppResult<AccountId> = parseTypedId("accountId", raw, ::AccountId)

        fun fromTrusted(value: String): AccountId = trustedTypedId("accountId", value, ::AccountId)
    }
}

@JvmInline
value class CategoryId private constructor(
    override val value: String,
) : HouseholdId {
    companion object {
        fun parse(raw: String): AppResult<CategoryId> = parseTypedId("categoryId", raw, ::CategoryId)

        fun fromTrusted(value: String): CategoryId = trustedTypedId("categoryId", value, ::CategoryId)
    }
}

@JvmInline
value class TransactionId private constructor(
    override val value: String,
) : HouseholdId {
    companion object {
        fun parse(raw: String): AppResult<TransactionId> = parseTypedId("transactionId", raw, ::TransactionId)

        fun fromTrusted(value: String): TransactionId = trustedTypedId("transactionId", value, ::TransactionId)
    }
}

@JvmInline
value class TransferPairId private constructor(
    override val value: String,
) : HouseholdId {
    companion object {
        fun parse(raw: String): AppResult<TransferPairId> = parseTypedId("transferPairId", raw, ::TransferPairId)

        fun fromTrusted(value: String): TransferPairId = trustedTypedId("transferPairId", value, ::TransferPairId)
    }
}

@JvmInline
value class EvidenceItemId private constructor(
    override val value: String,
) : HouseholdId {
    companion object {
        fun parse(raw: String): AppResult<EvidenceItemId> = parseTypedId("evidenceItemId", raw, ::EvidenceItemId)

        fun fromTrusted(value: String): EvidenceItemId = trustedTypedId("evidenceItemId", value, ::EvidenceItemId)
    }
}

@JvmInline
value class EvidencePayloadId private constructor(
    override val value: String,
) : HouseholdId {
    companion object {
        fun parse(raw: String): AppResult<EvidencePayloadId> =
            parseTypedId("evidencePayloadId", raw, ::EvidencePayloadId)

        fun fromTrusted(value: String): EvidencePayloadId =
            trustedTypedId("evidencePayloadId", value, ::EvidencePayloadId)
    }
}

@JvmInline
value class BudgetId private constructor(
    override val value: String,
) : HouseholdId {
    companion object {
        fun parse(raw: String): AppResult<BudgetId> = parseTypedId("budgetId", raw, ::BudgetId)

        fun fromTrusted(value: String): BudgetId = trustedTypedId("budgetId", value, ::BudgetId)
    }
}

@JvmInline
value class AutomationRuleId private constructor(
    override val value: String,
) : HouseholdId {
    companion object {
        fun parse(raw: String): AppResult<AutomationRuleId> = parseTypedId("automationRuleId", raw, ::AutomationRuleId)

        fun fromTrusted(value: String): AutomationRuleId = trustedTypedId("automationRuleId", value, ::AutomationRuleId)
    }
}

/**
 * Injected source of UUID strings. Production adapters supply random UUIDs; tests supply
 * deterministic sequences without touching domain policy.
 */
fun interface IdGenerator {
    fun nextUuidString(): String
}

fun IdGenerator.nextAccountId(): AccountId = AccountId.fromTrusted(normalizeGeneratedUuid(nextUuidString()))

fun IdGenerator.nextCategoryId(): CategoryId = CategoryId.fromTrusted(normalizeGeneratedUuid(nextUuidString()))

fun IdGenerator.nextTransactionId(): TransactionId = TransactionId.fromTrusted(normalizeGeneratedUuid(nextUuidString()))

fun IdGenerator.nextTransferPairId(): TransferPairId =
    TransferPairId.fromTrusted(normalizeGeneratedUuid(nextUuidString()))

fun IdGenerator.nextEvidenceItemId(): EvidenceItemId =
    EvidenceItemId.fromTrusted(normalizeGeneratedUuid(nextUuidString()))

fun IdGenerator.nextEvidencePayloadId(): EvidencePayloadId =
    EvidencePayloadId.fromTrusted(normalizeGeneratedUuid(nextUuidString()))

fun IdGenerator.nextBudgetId(): BudgetId = BudgetId.fromTrusted(normalizeGeneratedUuid(nextUuidString()))

fun IdGenerator.nextAutomationRuleId(): AutomationRuleId =
    AutomationRuleId.fromTrusted(normalizeGeneratedUuid(nextUuidString()))

internal object UuidFormat {
    private const val CANONICAL_LENGTH: Int = 36

    fun parseCanonical(
        field: String,
        raw: String,
    ): AppResult<String> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            return AppResult.Failure(
                AppError.Validation(
                    field = field,
                    reason = ValidationReason.REQUIRED,
                    message = "$field must not be blank.",
                ),
            )
        }
        if (!isValidUuidText(trimmed)) {
            return AppResult.Failure(
                AppError.Validation(
                    field = field,
                    reason = ValidationReason.INVALID_FORMAT,
                    message = "$field must be a valid canonical UUID.",
                ),
            )
        }
        return AppResult.Success(trimmed.lowercase())
    }

    fun isCanonicalLowercase(value: String): Boolean = isValidUuidText(value) && value == value.lowercase()

    private fun isValidUuidText(candidate: String): Boolean {
        if (candidate.length != CANONICAL_LENGTH) {
            return false
        }
        for (index in candidate.indices) {
            val ch = candidate[index]
            val expectsHyphen = index == 8 || index == 13 || index == 18 || index == 23
            if (expectsHyphen) {
                if (ch != '-') return false
            } else if (!isHexDigit(ch)) {
                return false
            }
        }
        return true
    }

    private fun isHexDigit(ch: Char): Boolean = ch in '0'..'9' || ch in 'a'..'f' || ch in 'A'..'F'
}

private inline fun <T : HouseholdId> parseTypedId(
    field: String,
    raw: String,
    wrap: (String) -> T,
): AppResult<T> = UuidFormat.parseCanonical(field, raw).flatMap { normalized -> AppResult.Success(wrap(normalized)) }

private inline fun <T : HouseholdId> trustedTypedId(
    field: String,
    value: String,
    wrap: (String) -> T,
): T {
    require(UuidFormat.isCanonicalLowercase(value)) {
        "$field must already be a normalized lowercase canonical UUID."
    }
    return wrap(value)
}

private fun normalizeGeneratedUuid(raw: String): String =
    UuidFormat.parseCanonical("generatedUuid", raw).fold(
        onSuccess = { normalized -> normalized },
        onFailure = { error -> throw IllegalStateException(error.message) },
    )

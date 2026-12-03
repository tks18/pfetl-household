package io.github.tks18.pfetl.household.android.ui.component.form

import androidx.compose.runtime.Immutable

/**
 * Presentation-level field helper and validation state.
 * Reusable form primitives render these states without encoding domain or financial rules.
 */
@Immutable
sealed interface HouseholdFieldValidation {
    @Immutable
    data class Valid(
        val supportingText: String? = null,
    ) : HouseholdFieldValidation

    @Immutable
    data class Error(
        val message: String,
    ) : HouseholdFieldValidation
}

internal fun HouseholdFieldValidation.resolveSupportingMessage(readOnly: Boolean): String? =
    when (this) {
        is HouseholdFieldValidation.Valid -> supportingText
        is HouseholdFieldValidation.Error -> if (readOnly) null else message
    }

internal fun HouseholdFieldValidation.resolveIsError(readOnly: Boolean): Boolean =
    !readOnly && this is HouseholdFieldValidation.Error

internal fun HouseholdFieldValidation.resolveErrorMessage(readOnly: Boolean): String? =
    if (!readOnly && this is HouseholdFieldValidation.Error) {
        message
    } else {
        null
    }

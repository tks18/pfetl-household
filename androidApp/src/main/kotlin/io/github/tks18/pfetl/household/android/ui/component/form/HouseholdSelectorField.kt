package io.github.tks18.pfetl.household.android.ui.component.form

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import io.github.tks18.pfetl.household.android.R
import io.github.tks18.pfetl.household.android.ui.accessibility.buildAccessibilitySummary
import io.github.tks18.pfetl.household.android.ui.accessibility.householdMinimumTouchTarget
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdTheme

/**
 * Selection-driven form field that mirrors [HouseholdTextField] spacing and validation hierarchy
 * while acting as one accessible button target and never requesting the software keyboard.
 */
@Composable
internal fun HouseholdSelectorField(
    label: String,
    selectedText: String?,
    placeholder: String,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    leadingContent: (@Composable () -> Unit)? = null,
    validation: HouseholdFieldValidation = HouseholdFieldValidation.Valid(),
    enabled: Boolean = true,
    readOnly: Boolean = false,
    clearFocusOnOpen: Boolean = true,
    compact: Boolean = false,
) {
    val spacing = HouseholdTheme.spacing
    val dimensions = HouseholdTheme.dimensions
    val typographyRoles = HouseholdTheme.typographyRoles
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val effectiveIsError = validation.resolveIsError(readOnly = readOnly)
    val effectiveErrorMessage = validation.resolveErrorMessage(readOnly = readOnly)
    val supportingMessage = validation.resolveSupportingMessage(readOnly = readOnly)
    val isInteractive = enabled && !readOnly

    val displayedValue = if (!selectedText.isNullOrBlank()) selectedText else placeholder
    val hasSelection = !selectedText.isNullOrBlank()

    val borderColor =
        when {
            effectiveIsError -> MaterialTheme.colorScheme.error
            !enabled -> MaterialTheme.colorScheme.outline.copy(alpha = DISABLED_BORDER_ALPHA)
            readOnly || compact -> MaterialTheme.colorScheme.outlineVariant
            else -> MaterialTheme.colorScheme.outline
        }
    val containerColor =
        when {
            readOnly -> MaterialTheme.colorScheme.surfaceContainerLow
            !enabled -> MaterialTheme.colorScheme.surfaceContainerLowest
            compact -> MaterialTheme.colorScheme.surfaceContainerLow
            else -> MaterialTheme.colorScheme.surface
        }
    val labelColor =
        when {
            effectiveIsError -> MaterialTheme.colorScheme.error
            !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_CONTENT_ALPHA)
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }
    val valueColor =
        when {
            !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_CONTENT_ALPHA)
            hasSelection -> MaterialTheme.colorScheme.onSurface
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }
    val supportingColor =
        when {
            effectiveIsError -> MaterialTheme.colorScheme.error
            !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = DISABLED_CONTENT_ALPHA)
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }

    val openHint = stringResource(R.string.form_cd_open_selector)
    val readOnlyLabel = stringResource(R.string.form_cd_selector_read_only)
    val accessibilityDescription =
        buildAccessibilitySummary(
            label,
            displayedValue,
            if (isInteractive) openHint else null,
        )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        val surfaceContent: @Composable () -> Unit = {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.lg, vertical = if (compact) spacing.sm else spacing.md),
                horizontalArrangement = Arrangement.spacedBy(spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (leadingContent != null) {
                    Box(contentAlignment = Alignment.Center) {
                        leadingContent()
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    Text(
                        text = label,
                        style = typographyRoles.caption,
                        color = labelColor,
                    )
                    Text(
                        text = displayedValue,
                        style = MaterialTheme.typography.bodyLarge,
                        color = valueColor,
                    )
                }
                if (!readOnly) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = labelColor,
                    )
                }
            }
        }

        if (isInteractive) {
            Surface(
                onClick = {
                    if (clearFocusOnOpen) {
                        focusManager.clearFocus(force = true)
                        keyboardController?.hide()
                    }
                    onOpen()
                },
                shape = MaterialTheme.shapes.medium,
                color = containerColor,
                border = BorderStroke(width = SELECTOR_BORDER_WIDTH, color = borderColor),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .householdMinimumTouchTarget(dimensions.minTouchTarget)
                        .semantics(mergeDescendants = true) {
                            role = Role.Button
                            contentDescription = accessibilityDescription
                            if (effectiveIsError && effectiveErrorMessage != null) {
                                error(effectiveErrorMessage)
                            }
                        },
                content = surfaceContent,
            )
        } else {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = containerColor,
                border = BorderStroke(width = SELECTOR_BORDER_WIDTH, color = borderColor),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .householdMinimumTouchTarget(dimensions.minTouchTarget)
                        .semantics(mergeDescendants = true) {
                            contentDescription = accessibilityDescription
                            if (readOnly) {
                                stateDescription = readOnlyLabel
                            }
                            if (effectiveIsError && effectiveErrorMessage != null) {
                                error(effectiveErrorMessage)
                            }
                        },
                content = surfaceContent,
            )
        }

        if (!supportingMessage.isNullOrBlank()) {
            Text(
                text = supportingMessage,
                style = typographyRoles.caption,
                color = supportingColor,
                modifier =
                    Modifier.padding(horizontal = spacing.lg),
            )
        }
    }
}

private val SELECTOR_BORDER_WIDTH = 1.dp
private const val DISABLED_BORDER_ALPHA = 0.38f
private const val DISABLED_CONTENT_ALPHA = 0.38f

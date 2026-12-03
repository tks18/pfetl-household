package io.github.tks18.pfetl.household.android.ui.haptics

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import io.github.tks18.pfetl.household.android.R
import io.github.tks18.pfetl.household.android.ui.accessibility.householdHeading
import io.github.tks18.pfetl.household.android.ui.motion.HouseholdMotionRole
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdTheme

internal enum class HapticSpecimenOption {
    STANDARD,
    DETAILED,
    SUMMARY,
}

internal sealed interface HapticSpecimenStatus {
    data object Idle : HapticSpecimenStatus

    data class Selected(
        val option: HapticSpecimenOption,
    ) : HapticSpecimenStatus

    data object Confirmed : HapticSpecimenStatus

    data object Rejected : HapticSpecimenStatus

    data object ThresholdActivated : HapticSpecimenStatus
}

/**
 * Interactive preview specimen exercising all semantic [HapticIntent] values while pairing every
 * interaction with visible status and accessibility feedback.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
internal fun HapticFeedbackSpecimenCard(
    isHapticsReady: Boolean,
    modifier: Modifier = Modifier,
) {
    val spacing = HouseholdTheme.spacing
    val dimensions = HouseholdTheme.dimensions
    val typographyRoles = HouseholdTheme.typographyRoles
    val financeColors = HouseholdTheme.financeColors
    val motionScheme = HouseholdTheme.motion
    val haptics = HouseholdTheme.haptics

    var selectedOption by remember { mutableStateOf(HapticSpecimenOption.STANDARD) }
    var status by remember { mutableStateOf<HapticSpecimenStatus>(HapticSpecimenStatus.Idle) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.background,
    ) {
        ElevatedCard(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .widthIn(max = dimensions.placeholderCardMaxWidth)
                    .padding(spacing.lg),
            shape = MaterialTheme.shapes.large,
            colors =
                CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
        ) {
            Column(
                modifier = Modifier.padding(spacing.xl),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    Text(
                        text = stringResource(R.string.haptics_preview_title),
                        style = typographyRoles.sectionHeading,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier =
                            Modifier
                                .align(Alignment.CenterVertically)
                                .householdHeading(),
                    )
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color =
                            if (isHapticsReady) {
                                financeColors.incomeContainer
                            } else {
                                financeColors.neutralContainer
                            },
                    ) {
                        Text(
                            text =
                                stringResource(
                                    if (isHapticsReady) {
                                        R.string.haptics_preview_active_badge
                                    } else {
                                        R.string.haptics_preview_inactive_badge
                                    },
                                ),
                            style = typographyRoles.caption,
                            color =
                                if (isHapticsReady) {
                                    financeColors.onIncomeContainer
                                } else {
                                    financeColors.onNeutralContainer
                                },
                            modifier =
                                Modifier
                                    .testTag("haptics_availability_badge")
                                    .padding(horizontal = spacing.md, vertical = spacing.xs),
                        )
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    HapticSpecimenOption.entries.forEach { option ->
                        val label = stringResource(option.labelRes())
                        FilterChip(
                            selected = option == selectedOption,
                            onClick = {
                                if (option != selectedOption) {
                                    selectedOption = option
                                    status = HapticSpecimenStatus.Selected(option)
                                    haptics.perform(HapticIntent.SELECTION)
                                }
                            },
                            label = { Text(text = label) },
                            modifier = Modifier.testTag("haptic_option_${option.name}"),
                        )
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    FilledTonalButton(
                        onClick = {
                            status = HapticSpecimenStatus.Confirmed
                            haptics.perform(HapticIntent.CONFIRMATION)
                        },
                        modifier = Modifier.testTag("haptic_action_confirm"),
                    ) {
                        Text(text = stringResource(R.string.haptics_preview_action_confirm))
                    }

                    OutlinedButton(
                        onClick = {
                            status = HapticSpecimenStatus.Rejected
                            haptics.perform(HapticIntent.REJECTION)
                        },
                        modifier = Modifier.testTag("haptic_action_reject"),
                    ) {
                        Text(text = stringResource(R.string.haptics_preview_action_reject))
                    }
                }

                val longPressDescription = stringResource(R.string.haptics_preview_long_press_cd)
                val longPressLabel = stringResource(R.string.haptics_preview_long_press_label)
                val longPressModifier =
                    Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = dimensions.minTouchTarget)
                        .clip(MaterialTheme.shapes.medium)
                        .testTag("haptic_action_long_press")
                val clickableModifier =
                    longPressModifier.combinedClickable(
                        hapticFeedbackEnabled = false,
                        onLongClickLabel = longPressLabel,
                        onLongClick = {
                            status = HapticSpecimenStatus.ThresholdActivated
                            haptics.perform(HapticIntent.LONG_PRESS_THRESHOLD)
                        },
                        onClick = {
                            status = HapticSpecimenStatus.Selected(selectedOption)
                        },
                    )
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier =
                        clickableModifier.semantics(mergeDescendants = true) {
                            role = Role.Button
                            contentDescription = longPressDescription
                        },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.md),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TouchApp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(spacing.lg),
                        )
                        Text(
                            text = longPressLabel,
                            style = typographyRoles.rowTitle,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                AnimatedContent(
                    targetState = status,
                    transitionSpec = {
                        val motionRole =
                            when (targetState) {
                                HapticSpecimenStatus.Confirmed -> HouseholdMotionRole.SUCCESS
                                HapticSpecimenStatus.Rejected -> HouseholdMotionRole.ATTENTION
                                else -> HouseholdMotionRole.STANDARD
                            }
                        motionScheme.stateChangeTransform(motionRole)
                    },
                    label = "HapticSpecimenStatus",
                ) { currentStatus ->
                    val (icon, text, containerColor, contentColor) =
                        when (currentStatus) {
                            HapticSpecimenStatus.Idle -> {
                                StatusPresentation(
                                    icon = Icons.Rounded.Tune,
                                    text = stringResource(R.string.haptics_preview_status_idle),
                                    containerColor = financeColors.neutralContainer,
                                    contentColor = financeColors.onNeutralContainer,
                                )
                            }

                            is HapticSpecimenStatus.Selected -> {
                                StatusPresentation(
                                    icon = Icons.Rounded.Tune,
                                    text =
                                        stringResource(
                                            R.string.haptics_preview_status_selected,
                                            stringResource(currentStatus.option.labelRes()),
                                        ),
                                    containerColor = financeColors.neutralContainer,
                                    contentColor = financeColors.onNeutralContainer,
                                )
                            }

                            HapticSpecimenStatus.Confirmed -> {
                                StatusPresentation(
                                    icon = Icons.Rounded.CheckCircle,
                                    text = stringResource(R.string.haptics_preview_status_confirmed),
                                    containerColor = financeColors.incomeContainer,
                                    contentColor = financeColors.onIncomeContainer,
                                )
                            }

                            HapticSpecimenStatus.Rejected -> {
                                StatusPresentation(
                                    icon = Icons.Rounded.ErrorOutline,
                                    text = stringResource(R.string.haptics_preview_status_rejected),
                                    containerColor = financeColors.expenseContainer,
                                    contentColor = financeColors.onExpenseContainer,
                                )
                            }

                            HapticSpecimenStatus.ThresholdActivated -> {
                                StatusPresentation(
                                    icon = Icons.Rounded.TouchApp,
                                    text = stringResource(R.string.haptics_preview_status_threshold),
                                    containerColor = financeColors.warningContainer,
                                    contentColor = financeColors.onWarningContainer,
                                )
                            }
                        }

                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = containerColor,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .testTag("haptic_status_banner")
                                .semantics { liveRegion = LiveRegionMode.Polite },
                    ) {
                        Row(
                            modifier = Modifier.padding(spacing.md),
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(spacing.lg),
                            )
                            Text(
                                text = text,
                                style = typographyRoles.rowTitle,
                                color = contentColor,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun HapticSpecimenOption.labelRes(): Int =
    when (this) {
        HapticSpecimenOption.STANDARD -> R.string.haptics_preview_option_standard
        HapticSpecimenOption.DETAILED -> R.string.haptics_preview_option_detailed
        HapticSpecimenOption.SUMMARY -> R.string.haptics_preview_option_summary
    }

private data class StatusPresentation(
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val text: String,
    val containerColor: androidx.compose.ui.graphics.Color,
    val contentColor: androidx.compose.ui.graphics.Color,
)

@Preview(name = "Haptics Ready Light", showBackground = true, widthDp = 360)
@Preview(name = "Haptics Ready Dark", showBackground = true, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun HapticFeedbackReadyPreview() {
    HouseholdTheme(dynamicColor = false, haptics = NoOpHouseholdHaptics) {
        HapticFeedbackSpecimenCard(isHapticsReady = true)
    }
}

@Preview(name = "Haptics Fallback Light", showBackground = true, widthDp = 360)
@Preview(
    name = "Haptics Fallback Dark",
    showBackground = true,
    widthDp = 360,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun HapticFeedbackFallbackPreview() {
    HouseholdTheme(dynamicColor = false, haptics = NoOpHouseholdHaptics) {
        HapticFeedbackSpecimenCard(isHapticsReady = false)
    }
}

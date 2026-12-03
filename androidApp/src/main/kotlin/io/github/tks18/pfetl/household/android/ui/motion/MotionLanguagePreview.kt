package io.github.tks18.pfetl.household.android.ui.motion

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import io.github.tks18.pfetl.household.android.R
import io.github.tks18.pfetl.household.android.ui.accessibility.householdHeading
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdTheme

internal enum class MotionSpecimenState(
    val role: HouseholdMotionRole,
) {
    IDLE(HouseholdMotionRole.STANDARD),
    SAVED(HouseholdMotionRole.SUCCESS),
    ATTENTION(HouseholdMotionRole.ATTENTION),
}

/**
 * Restrained visual specimen exercising [HouseholdMotionScheme] under standard and reduced motion
 * while preserving text/icon meaning regardless of whether motion collapses.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MotionLanguageSpecimenCard(
    state: MotionSpecimenState,
    modifier: Modifier = Modifier,
) {
    val spacing = HouseholdTheme.spacing
    val dimensions = HouseholdTheme.dimensions
    val typographyRoles = HouseholdTheme.typographyRoles
    val financeColors = HouseholdTheme.financeColors
    val motionScheme = HouseholdTheme.motion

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
                        text = stringResource(R.string.motion_preview_title),
                        style = typographyRoles.sectionHeading,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier =
                            Modifier
                                .align(Alignment.CenterVertically)
                                .householdHeading(),
                    )
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = financeColors.neutralContainer,
                    ) {
                        Text(
                            text =
                                stringResource(
                                    if (motionScheme.isReducedMotion) {
                                        R.string.motion_preview_reduced_badge
                                    } else {
                                        R.string.motion_preview_standard_badge
                                    },
                                ),
                            style = typographyRoles.caption,
                            color = financeColors.onNeutralContainer,
                            modifier =
                                Modifier
                                    .testTag("motion_mode_badge")
                                    .padding(horizontal = spacing.md, vertical = spacing.xs),
                        )
                    }
                }

                AnimatedContent(
                    targetState = state,
                    transitionSpec = { motionScheme.stateChangeTransform(targetState.role) },
                    label = "MotionSpecimenState",
                ) { target ->
                    val (icon, labelRes, containerColor, contentColor) =
                        when (target) {
                            MotionSpecimenState.IDLE -> {
                                Quadruple(
                                    Icons.Rounded.EditNote,
                                    R.string.motion_preview_state_idle,
                                    financeColors.neutralContainer,
                                    financeColors.onNeutralContainer,
                                )
                            }

                            MotionSpecimenState.SAVED -> {
                                Quadruple(
                                    Icons.Rounded.CheckCircle,
                                    R.string.motion_preview_state_saved,
                                    financeColors.incomeContainer,
                                    financeColors.onIncomeContainer,
                                )
                            }

                            MotionSpecimenState.ATTENTION -> {
                                Quadruple(
                                    Icons.Rounded.WarningAmber,
                                    R.string.motion_preview_state_attention,
                                    financeColors.warningContainer,
                                    financeColors.onWarningContainer,
                                )
                            }
                        }

                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = containerColor,
                        modifier = Modifier.fillMaxWidth(),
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
                                text = stringResource(labelRes),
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

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
)

@Preview(name = "Motion Standard Light", showBackground = true, widthDp = 360)
@Preview(name = "Motion Standard Dark", showBackground = true, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun MotionLanguageStandardPreview() {
    HouseholdTheme(dynamicColor = false, reducedMotion = false) {
        MotionLanguageSpecimenCard(state = MotionSpecimenState.SAVED)
    }
}

@Preview(name = "Motion Reduced Light", showBackground = true, widthDp = 360)
@Preview(name = "Motion Reduced Dark", showBackground = true, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun MotionLanguageReducedPreview() {
    HouseholdTheme(dynamicColor = false, reducedMotion = true) {
        MotionLanguageSpecimenCard(state = MotionSpecimenState.ATTENTION)
    }
}

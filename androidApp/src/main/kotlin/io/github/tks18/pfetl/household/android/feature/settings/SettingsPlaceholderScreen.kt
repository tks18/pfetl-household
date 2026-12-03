package io.github.tks18.pfetl.household.android.feature.settings

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.tks18.pfetl.household.android.R
import io.github.tks18.pfetl.household.android.ui.component.HouseholdListRow
import io.github.tks18.pfetl.household.android.ui.component.HouseholdScreen
import io.github.tks18.pfetl.household.android.ui.component.HouseholdSectionHeader
import io.github.tks18.pfetl.household.android.ui.component.HouseholdUnavailableState
import io.github.tks18.pfetl.household.android.ui.haptics.HapticIntent
import io.github.tks18.pfetl.household.android.ui.motion.HouseholdMotionRole
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdTheme
import io.github.tks18.pfetl.household.foundation.BootstrapMetadata

@Composable
internal fun SettingsPlaceholderScreen(
    metadata: BootstrapMetadata,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptics = HouseholdTheme.haptics
    val spacing = HouseholdTheme.spacing
    val dimensions = HouseholdTheme.dimensions
    val typographyRoles = HouseholdTheme.typographyRoles
    val financeColors = HouseholdTheme.financeColors
    val motionScheme = HouseholdTheme.motion

    val runtimeSummary =
        stringResource(
            R.string.settings_runtime_summary,
            metadata.versionName,
            metadata.platform.runtimeLabel,
        )
    val copyLabel = stringResource(R.string.settings_runtime_copy_cd)
    val copiedStatus = stringResource(R.string.settings_runtime_copied_status)
    var runtimeSummaryCopied by rememberSaveable { mutableStateOf(false) }

    HouseholdScreen(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier =
                    Modifier
                        .widthIn(max = dimensions.placeholderCardMaxWidth)
                        .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(spacing.lg),
            ) {
                HouseholdUnavailableState(
                    icon = Icons.Rounded.Settings,
                    title = stringResource(R.string.settings_placeholder_title),
                    supportingText = stringResource(R.string.settings_placeholder_body),
                    statusLabel = stringResource(R.string.shell_placeholder_badge),
                )

                HouseholdSectionHeader(
                    title = stringResource(R.string.settings_runtime_section_title),
                )

                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    HouseholdListRow(
                        headline = stringResource(R.string.settings_runtime_row_title),
                        supportingText = runtimeSummary,
                        leadingContent = {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        },
                        onClickLabel = copyLabel,
                        onClick = {
                            context
                                .getSystemService(ClipboardManager::class.java)
                                ?.setPrimaryClip(ClipData.newPlainText(copyLabel, runtimeSummary))
                            runtimeSummaryCopied = true
                            haptics.perform(HapticIntent.CONFIRMATION)
                        },
                        modifier = Modifier.testTag("shell_footer_action"),
                    )

                    AnimatedContent(
                        targetState = runtimeSummaryCopied,
                        transitionSpec = { motionScheme.stateChangeTransform(HouseholdMotionRole.SUCCESS) },
                        label = "SettingsRuntimeCopyStatus",
                    ) { copied ->
                        if (copied) {
                            Text(
                                text = copiedStatus,
                                style = typographyRoles.caption,
                                color = financeColors.income,
                                modifier =
                                    Modifier
                                        .testTag("shell_footer_status")
                                        .semantics { liveRegion = LiveRegionMode.Polite },
                            )
                        }
                    }
                }
            }
        }
    }
}

package io.github.tks18.pfetl.household.android.feature.settings

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.tks18.pfetl.household.android.R
import io.github.tks18.pfetl.household.android.ui.component.ShellPlaceholderPane
import io.github.tks18.pfetl.household.android.ui.haptics.HapticIntent
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdTheme
import io.github.tks18.pfetl.household.foundation.BootstrapMetadata

@Composable
internal fun SettingsPlaceholderScreen(
    metadata: BootstrapMetadata,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptics = HouseholdTheme.haptics
    val runtimeSummary =
        stringResource(
            R.string.settings_runtime_summary,
            metadata.versionName,
            metadata.platform.runtimeLabel,
        )
    val copyLabel = stringResource(R.string.settings_runtime_copy_cd)
    val copiedStatus = stringResource(R.string.settings_runtime_copied_status)
    var runtimeSummaryCopied by rememberSaveable { mutableStateOf(false) }

    ShellPlaceholderPane(
        icon = Icons.Rounded.Settings,
        title = stringResource(R.string.settings_placeholder_title),
        description = stringResource(R.string.settings_placeholder_body),
        footerText = runtimeSummary,
        footerActionLabel = copyLabel,
        footerStatusText = if (runtimeSummaryCopied) copiedStatus else null,
        onFooterClick = {
            context
                .getSystemService(ClipboardManager::class.java)
                ?.setPrimaryClip(ClipData.newPlainText(copyLabel, runtimeSummary))
            runtimeSummaryCopied = true
            haptics.perform(HapticIntent.CONFIRMATION)
        },
        modifier = modifier,
    )
}

package io.github.tks18.pfetl.household.android.feature.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.tks18.pfetl.household.android.R
import io.github.tks18.pfetl.household.android.ui.component.ShellPlaceholderPane
import io.github.tks18.pfetl.household.foundation.BootstrapMetadata

@Composable
internal fun SettingsPlaceholderScreen(
    metadata: BootstrapMetadata,
    modifier: Modifier = Modifier,
) {
    ShellPlaceholderPane(
        icon = Icons.Rounded.Settings,
        title = stringResource(R.string.settings_placeholder_title),
        description = stringResource(R.string.settings_placeholder_body),
        footerText =
            stringResource(
                R.string.settings_runtime_summary,
                metadata.versionName,
                metadata.platform.runtimeLabel,
            ),
        modifier = modifier,
    )
}

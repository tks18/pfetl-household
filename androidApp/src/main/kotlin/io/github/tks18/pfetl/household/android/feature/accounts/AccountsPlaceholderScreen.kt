package io.github.tks18.pfetl.household.android.feature.accounts

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.tks18.pfetl.household.android.R
import io.github.tks18.pfetl.household.android.ui.component.ShellPlaceholderPane

@Composable
internal fun AccountsPlaceholderScreen(modifier: Modifier = Modifier) {
    ShellPlaceholderPane(
        icon = Icons.Rounded.AccountBalanceWallet,
        title = stringResource(R.string.accounts_placeholder_title),
        description = stringResource(R.string.accounts_placeholder_body),
        modifier = modifier,
    )
}

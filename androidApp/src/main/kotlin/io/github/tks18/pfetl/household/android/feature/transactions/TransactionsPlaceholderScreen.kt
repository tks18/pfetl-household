package io.github.tks18.pfetl.household.android.feature.transactions

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.tks18.pfetl.household.android.R
import io.github.tks18.pfetl.household.android.ui.component.ShellPlaceholderPane

@Composable
internal fun TransactionsPlaceholderScreen(modifier: Modifier = Modifier) {
    ShellPlaceholderPane(
        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
        title = stringResource(R.string.transactions_placeholder_title),
        description = stringResource(R.string.transactions_placeholder_body),
        modifier = modifier,
    )
}

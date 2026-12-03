package io.github.tks18.pfetl.household.android.feature.transactions

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.tks18.pfetl.household.android.R
import io.github.tks18.pfetl.household.android.ui.component.HouseholdScreen
import io.github.tks18.pfetl.household.android.ui.component.HouseholdUnavailableState

@Composable
internal fun TransactionsPlaceholderScreen(modifier: Modifier = Modifier) {
    HouseholdScreen(
        modifier = modifier,
        surfaceState = {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                HouseholdUnavailableState(
                    icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                    title = stringResource(R.string.transactions_placeholder_title),
                    supportingText = stringResource(R.string.transactions_placeholder_body),
                    statusLabel = stringResource(R.string.shell_placeholder_badge),
                )
            }
        },
    ) {}
}

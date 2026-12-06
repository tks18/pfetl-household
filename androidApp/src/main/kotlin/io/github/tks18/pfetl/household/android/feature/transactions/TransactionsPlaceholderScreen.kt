package io.github.tks18.pfetl.household.android.feature.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.tks18.pfetl.household.android.R
import io.github.tks18.pfetl.household.android.ui.accessibility.householdMinimumTouchTarget
import io.github.tks18.pfetl.household.android.ui.component.HouseholdScreen
import io.github.tks18.pfetl.household.android.ui.component.HouseholdUnavailableState
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdTheme

@Composable
internal fun TransactionsPlaceholderScreen(
    modifier: Modifier = Modifier,
    onAddIncome: () -> Unit = {},
    showSavedIncomeBanner: Boolean = false,
    onAddExpense: () -> Unit = {},
    showSavedExpenseBanner: Boolean = false,
    onAddTransfer: () -> Unit = {},
    showSavedTransferBanner: Boolean = false,
    onEditSavedTransfer: (() -> Unit)? = null,
    showDeletedTransferBanner: Boolean = false,
) {
    val spacing = HouseholdTheme.spacing
    val dimensions = HouseholdTheme.dimensions
    val financeColors = HouseholdTheme.financeColors
    val typographyRoles = HouseholdTheme.typographyRoles
    val fontScale = LocalDensity.current.fontScale

    HouseholdScreen(
        modifier = modifier,
        surfaceState = {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier =
                        Modifier
                            .widthIn(max = dimensions.placeholderCardMaxWidth)
                            .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(spacing.md),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (showSavedIncomeBanner ||
                        showSavedExpenseBanner ||
                        showSavedTransferBanner ||
                        showDeletedTransferBanner
                    ) {
                        val (bannerContainer, bannerColor, bannerText, tagSuffix) =
                            when {
                                showDeletedTransferBanner ->
                                    BannerStyle(
                                        container = MaterialTheme.colorScheme.secondaryContainer,
                                        content = MaterialTheme.colorScheme.onSecondaryContainer,
                                        textRes = R.string.transactions_transfer_deleted_banner,
                                        tagSuffix = "transfer_deleted",
                                    )

                                showSavedTransferBanner ->
                                    BannerStyle(
                                        container = MaterialTheme.colorScheme.primaryContainer,
                                        content = MaterialTheme.colorScheme.onPrimaryContainer,
                                        textRes = R.string.transactions_transfer_saved_banner,
                                        tagSuffix = "transfer",
                                    )

                                showSavedExpenseBanner ->
                                    BannerStyle(
                                        container = financeColors.expenseContainer,
                                        content = financeColors.onExpenseContainer,
                                        textRes = R.string.transactions_expense_saved_banner,
                                        tagSuffix = "expense",
                                    )

                                else ->
                                    BannerStyle(
                                        container = financeColors.incomeContainer,
                                        content = financeColors.onIncomeContainer,
                                        textRes = R.string.transactions_income_saved_banner,
                                        tagSuffix = "income",
                                    )
                            }
                        val bannerTag =
                            if (showDeletedTransferBanner) {
                                "transactions_transfer_deleted_banner"
                            } else {
                                "transactions_${tagSuffix}_saved_banner"
                            }
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = bannerContainer,
                            modifier = Modifier.fillMaxWidth().testTag(bannerTag),
                        ) {
                            Row(
                                modifier =
                                    Modifier.padding(
                                        horizontal = spacing.lg,
                                        vertical = spacing.md,
                                    ),
                                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = bannerColor,
                                )
                                Text(
                                    text = stringResource(bannerText),
                                    style = typographyRoles.supportingText,
                                    color = bannerColor,
                                    modifier = Modifier.weight(1f),
                                )
                                if (showSavedTransferBanner && onEditSavedTransfer != null) {
                                    androidx.compose.material3.TextButton(
                                        onClick = onEditSavedTransfer,
                                        modifier =
                                            Modifier
                                                .householdMinimumTouchTarget(dimensions.minTouchTarget)
                                                .testTag("transactions_edit_saved_transfer_button"),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.transactions_edit_transfer_cta),
                                            color = bannerColor,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HouseholdUnavailableState(
                        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                        title = stringResource(R.string.transactions_placeholder_title),
                        supportingText = stringResource(R.string.transactions_placeholder_body),
                        statusLabel = stringResource(R.string.shell_placeholder_badge),
                    )

                    val incomeButton: @Composable (Modifier) -> Unit = { buttonModifier ->
                        FilledTonalButton(
                            onClick = onAddIncome,
                            modifier =
                                buttonModifier
                                    .householdMinimumTouchTarget(dimensions.minTouchTarget)
                                    .testTag("transactions_add_income_button"),
                        ) {
                            Icon(imageVector = Icons.Rounded.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(spacing.xs))
                            Text(
                                text = stringResource(R.string.transactions_add_income_cta),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    val expenseButton: @Composable (Modifier) -> Unit = { buttonModifier ->
                        Button(
                            onClick = onAddExpense,
                            modifier =
                                buttonModifier
                                    .householdMinimumTouchTarget(dimensions.minTouchTarget)
                                    .testTag("transactions_add_expense_button"),
                        ) {
                            Icon(imageVector = Icons.Rounded.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(spacing.xs))
                            Text(
                                text = stringResource(R.string.transactions_add_expense_cta),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        if (maxWidth >= 320.dp * fontScale) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                incomeButton(Modifier.weight(1f))
                                expenseButton(Modifier.weight(1f))
                            }
                        } else {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(spacing.sm),
                            ) {
                                incomeButton(Modifier.fillMaxWidth())
                                expenseButton(Modifier.fillMaxWidth())
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = onAddTransfer,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .householdMinimumTouchTarget(dimensions.minTouchTarget)
                                .testTag("transactions_add_transfer_button"),
                    ) {
                        Icon(imageVector = Icons.Rounded.SwapHoriz, contentDescription = null)
                        Spacer(modifier = Modifier.width(spacing.sm))
                        Text(text = stringResource(R.string.transactions_add_transfer_cta))
                    }
                }
            }
        },
    ) {}
}

private data class BannerStyle(
    val container: androidx.compose.ui.graphics.Color,
    val content: androidx.compose.ui.graphics.Color,
    val textRes: Int,
    val tagSuffix: String,
)

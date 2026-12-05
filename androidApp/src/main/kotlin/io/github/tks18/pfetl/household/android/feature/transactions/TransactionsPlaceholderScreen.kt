package io.github.tks18.pfetl.household.android.feature.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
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
) {
    val spacing = HouseholdTheme.spacing
    val dimensions = HouseholdTheme.dimensions
    val financeColors = HouseholdTheme.financeColors
    val typographyRoles = HouseholdTheme.typographyRoles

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
                    if (showSavedIncomeBanner || showSavedExpenseBanner) {
                        val bannerContainer =
                            if (showSavedExpenseBanner) {
                                financeColors.expenseContainer
                            } else {
                                financeColors.incomeContainer
                            }
                        val bannerColor =
                            if (showSavedExpenseBanner) {
                                financeColors.onExpenseContainer
                            } else {
                                financeColors.onIncomeContainer
                            }
                        val bannerText =
                            if (showSavedExpenseBanner) {
                                R.string.transactions_expense_saved_banner
                            } else {
                                R.string.transactions_income_saved_banner
                            }
                        val tagSuffix = if (showSavedExpenseBanner) "expense" else "income"
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = bannerContainer,
                            modifier = Modifier.fillMaxWidth().testTag("transactions_${tagSuffix}_saved_banner"),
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
                                )
                            }
                        }
                    }

                    HouseholdUnavailableState(
                        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                        title = stringResource(R.string.transactions_placeholder_title),
                        supportingText = stringResource(R.string.transactions_placeholder_body),
                        statusLabel = stringResource(R.string.shell_placeholder_badge),
                    )

                    FilledTonalButton(
                        onClick = onAddIncome,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .householdMinimumTouchTarget(dimensions.minTouchTarget)
                                .testTag("transactions_add_income_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                        )
                        Spacer(modifier = Modifier.width(spacing.sm))
                        Text(text = stringResource(R.string.transactions_add_income_cta))
                    }

                    Button(
                        onClick = onAddExpense,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .householdMinimumTouchTarget(dimensions.minTouchTarget)
                                .testTag("transactions_add_expense_button"),
                    ) {
                        Icon(imageVector = Icons.Rounded.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(spacing.sm))
                        Text(text = stringResource(R.string.transactions_add_expense_cta))
                    }
                }
            }
        },
    ) {}
}

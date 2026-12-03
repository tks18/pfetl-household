package io.github.tks18.pfetl.household.android.ui.component

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.HorizontalRule
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import io.github.tks18.pfetl.household.android.R
import io.github.tks18.pfetl.household.android.ui.accessibility.buildAccessibilitySummary
import io.github.tks18.pfetl.household.android.ui.accessibility.householdHeading
import io.github.tks18.pfetl.household.android.ui.presentation.CurrencyDisplayStyle
import io.github.tks18.pfetl.household.android.ui.presentation.CurrencyPresentationDescriptor
import io.github.tks18.pfetl.household.android.ui.presentation.FormattedFinancialText
import io.github.tks18.pfetl.household.android.ui.presentation.MoneyNotation
import io.github.tks18.pfetl.household.android.ui.presentation.MoneyTextFormatter
import io.github.tks18.pfetl.household.android.ui.presentation.PercentTextFormatter
import io.github.tks18.pfetl.household.android.ui.presentation.RateTextFormatter
import io.github.tks18.pfetl.household.android.ui.presentation.ScaledPercent
import io.github.tks18.pfetl.household.android.ui.presentation.SignDisplayPolicy
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdTheme
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.ExactRate
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import java.util.Locale

internal enum class FinancialToneRole {
    INCOME,
    EXPENSE,
    NEUTRAL,
    WARNING,
}

internal data class FinancialSpecimenData(
    val heroAmount: FormattedFinancialText,
    val inflowAmount: FormattedFinancialText,
    val outflowAmount: FormattedFinancialText,
    val neutralAmount: FormattedFinancialText,
    val warningPercent: FormattedFinancialText,
    val exchangeRate: FormattedFinancialText,
)

internal fun createSyntheticFinancialSpecimen(
    useLargeGroupedAmounts: Boolean = false,
    locale: Locale = Locale.US,
): FinancialSpecimenData {
    val inr =
        CurrencyPresentationDescriptor(
            code = CurrencyCode.fromTrusted("INR"),
            decimalPlaces = 2,
            symbol = "₹",
        )
    val usd =
        CurrencyPresentationDescriptor(
            code = CurrencyCode.fromTrusted("USD"),
            decimalPlaces = 2,
            symbol = "$",
        )
    val heroMinor = if (useLargeGroupedAmounts) 184_925_000_75L else 125_450_25L
    val inflowMinor = if (useLargeGroupedAmounts) 45_800_000_00L else 85_000_00L
    val outflowMinor = if (useLargeGroupedAmounts) -18_340_550_50L else -32_450_75L

    return FinancialSpecimenData(
        heroAmount =
            MoneyTextFormatter.format(
                amount = MoneyAmount(minorUnits = heroMinor, currency = inr.code),
                descriptor = inr,
                locale = locale,
                displayStyle = CurrencyDisplayStyle.SYMBOL_OR_CODE,
                notation = MoneyNotation.STANDARD,
            ),
        inflowAmount =
            MoneyTextFormatter.format(
                amount = MoneyAmount(minorUnits = inflowMinor, currency = inr.code),
                descriptor = inr,
                locale = locale,
                signPolicy = SignDisplayPolicy.ALWAYS_EXPLICIT,
            ),
        outflowAmount =
            MoneyTextFormatter.format(
                amount = MoneyAmount(minorUnits = outflowMinor, currency = inr.code),
                descriptor = inr,
                locale = locale,
            ),
        neutralAmount =
            MoneyTextFormatter.format(
                amount = MoneyAmount(minorUnits = 0L, currency = usd.code),
                descriptor = usd,
                locale = locale,
                displayStyle = CurrencyDisplayStyle.CODE_ONLY,
            ),
        warningPercent =
            PercentTextFormatter.format(
                percent = ScaledPercent(unscaled = 9150L, scale = 2),
                locale = locale,
            ),
        exchangeRate =
            RateTextFormatter.format(
                rate = ExactRate(unscaled = 842575L, scale = 4),
                locale = locale,
                baseCurrency = usd.code,
                quoteCurrency = inr.code,
            ),
    )
}

/**
 * Isolated visual specimen exercising typography roles, spacing tokens, semantic finance color
 * pairing with non-color indicators, and formatted financial amounts across font scales/widths.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FinancialAmountSpecimenCard(
    specimen: FinancialSpecimenData,
    modifier: Modifier = Modifier,
) {
    val spacing = HouseholdTheme.spacing
    val dimensions = HouseholdTheme.dimensions
    val typographyRoles = HouseholdTheme.typographyRoles
    val financeColors = HouseholdTheme.financeColors

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ElevatedCard(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .widthIn(max = dimensions.specimenCardMaxWidth),
                shape = MaterialTheme.shapes.large,
                colors =
                    CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
            ) {
                Column(
                    modifier = Modifier.padding(spacing.xl),
                    verticalArrangement = Arrangement.spacedBy(spacing.lg),
                ) {
                    Text(
                        text = stringResource(R.string.specimen_card_title),
                        style = typographyRoles.screenTitle,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.householdHeading(),
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        Text(
                            text = stringResource(R.string.specimen_hero_label),
                            style = typographyRoles.caption,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = specimen.heroAmount.displayText,
                            style = typographyRoles.heroAmount,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier =
                                Modifier
                                    .testTag("specimen_hero_amount")
                                    .semantics {
                                        contentDescription = specimen.heroAmount.accessibilityText
                                    },
                        )
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        SemanticFinanceBadge(
                            label = stringResource(R.string.specimen_standard_inflow_label),
                            formattedText = specimen.inflowAmount,
                            role = FinancialToneRole.INCOME,
                            testTag = "specimen_income_badge",
                        )
                        SemanticFinanceBadge(
                            label = stringResource(R.string.specimen_standard_outflow_label),
                            formattedText = specimen.outflowAmount,
                            role = FinancialToneRole.EXPENSE,
                            testTag = "specimen_expense_badge",
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Text(
                        text = stringResource(R.string.specimen_tabular_header),
                        style = typographyRoles.sectionHeading,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.householdHeading(),
                    )

                    SpecimenTabularRow(
                        title = stringResource(R.string.specimen_neutral_label),
                        formattedText = specimen.neutralAmount,
                        role = FinancialToneRole.NEUTRAL,
                        valueColor = financeColors.neutral,
                    )

                    SpecimenTabularRow(
                        title = stringResource(R.string.specimen_warning_label),
                        formattedText = specimen.warningPercent,
                        role = FinancialToneRole.WARNING,
                        valueColor = financeColors.warning,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.specimen_rate_label),
                            style = typographyRoles.supportingText,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = specimen.exchangeRate.displayText,
                            style = typographyRoles.tabularAmount,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier =
                                Modifier.semantics {
                                    contentDescription = specimen.exchangeRate.accessibilityText
                                },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SemanticFinanceBadge(
    label: String,
    formattedText: FormattedFinancialText,
    role: FinancialToneRole,
    testTag: String,
) {
    val spacing = HouseholdTheme.spacing
    val typographyRoles = HouseholdTheme.typographyRoles
    val financeColors = HouseholdTheme.financeColors

    val (containerColor, contentColor) =
        when (role) {
            FinancialToneRole.INCOME -> financeColors.incomeContainer to financeColors.onIncomeContainer
            FinancialToneRole.EXPENSE -> financeColors.expenseContainer to financeColors.onExpenseContainer
            FinancialToneRole.NEUTRAL -> financeColors.neutralContainer to financeColors.onNeutralContainer
            FinancialToneRole.WARNING -> financeColors.warningContainer to financeColors.onWarningContainer
        }

    val roleDescription = roleContentDescription(role)
    val combinedDescription =
        buildAccessibilitySummary(label, roleDescription, formattedText.accessibilityText)

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        modifier =
            Modifier
                .testTag(testTag)
                .semantics(mergeDescendants = true) {
                    contentDescription = combinedDescription
                },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = roleIcon(role),
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(spacing.lg),
            )
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                Text(
                    text = label,
                    style = typographyRoles.caption,
                    color = contentColor,
                )
                Text(
                    text = formattedText.displayText,
                    style = typographyRoles.standardAmount,
                    color = contentColor,
                )
            }
        }
    }
}

@Composable
private fun SpecimenTabularRow(
    title: String,
    formattedText: FormattedFinancialText,
    role: FinancialToneRole,
    valueColor: Color,
) {
    val spacing = HouseholdTheme.spacing
    val typographyRoles = HouseholdTheme.typographyRoles
    val roleDescription = roleContentDescription(role)

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) {
                    contentDescription =
                        buildAccessibilitySummary(title, roleDescription, formattedText.accessibilityText)
                },
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = roleIcon(role),
            contentDescription = null,
            tint = valueColor,
            modifier = Modifier.size(spacing.lg),
        )
        Text(
            text = title,
            style = typographyRoles.rowTitle,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = formattedText.displayText,
            style = typographyRoles.tabularAmount,
            color = valueColor,
        )
    }
}

private fun roleIcon(role: FinancialToneRole): ImageVector =
    when (role) {
        FinancialToneRole.INCOME -> Icons.Rounded.ArrowUpward
        FinancialToneRole.EXPENSE -> Icons.Rounded.ArrowDownward
        FinancialToneRole.NEUTRAL -> Icons.Rounded.HorizontalRule
        FinancialToneRole.WARNING -> Icons.Rounded.WarningAmber
    }

@Composable
private fun roleContentDescription(role: FinancialToneRole): String =
    when (role) {
        FinancialToneRole.INCOME -> stringResource(R.string.cd_finance_role_income)
        FinancialToneRole.EXPENSE -> stringResource(R.string.cd_finance_role_expense)
        FinancialToneRole.NEUTRAL -> stringResource(R.string.cd_finance_role_neutral)
        FinancialToneRole.WARNING -> stringResource(R.string.cd_finance_role_warning)
    }

@Preview(name = "Specimen Light", showBackground = true, widthDp = 360)
@Preview(name = "Specimen Dark", showBackground = true, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Specimen 200% Font", showBackground = true, widthDp = 360, fontScale = 2.0f)
@Composable
private fun FinancialAmountSpecimenNormalPreview() {
    HouseholdTheme(dynamicColor = false) {
        FinancialAmountSpecimenCard(
            specimen = createSyntheticFinancialSpecimen(useLargeGroupedAmounts = false),
        )
    }
}

@Preview(name = "Specimen Large Amount Light", showBackground = true, widthDp = 360)
@Preview(
    name = "Specimen Large Amount Dark",
    showBackground = true,
    widthDp = 360,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun FinancialAmountSpecimenLargePreview() {
    HouseholdTheme(dynamicColor = false) {
        FinancialAmountSpecimenCard(
            specimen =
                createSyntheticFinancialSpecimen(
                    useLargeGroupedAmounts = true,
                    locale = Locale.forLanguageTag("en-IN"),
                ),
        )
    }
}

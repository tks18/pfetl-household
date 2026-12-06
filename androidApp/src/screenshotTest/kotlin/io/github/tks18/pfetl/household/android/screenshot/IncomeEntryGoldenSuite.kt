package io.github.tks18.pfetl.household.android.screenshot

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import io.github.tks18.pfetl.household.android.debug.DemoLedgerContent
import io.github.tks18.pfetl.household.android.feature.transactions.TransactionCurrencyOption
import io.github.tks18.pfetl.household.android.feature.transactions.TransactionFxInputMode
import io.github.tks18.pfetl.household.android.feature.transactions.income.IncomeAccountOption
import io.github.tks18.pfetl.household.android.feature.transactions.income.IncomeAmountError
import io.github.tks18.pfetl.household.android.feature.transactions.income.IncomeCategoryOption
import io.github.tks18.pfetl.household.android.feature.transactions.income.IncomeEntryScreen
import io.github.tks18.pfetl.household.android.feature.transactions.income.IncomeEntryUiState
import io.github.tks18.pfetl.household.android.feature.transactions.income.IncomeEntryValidation
import io.github.tks18.pfetl.household.android.feature.transactions.income.IncomeSelectionError
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountClassification
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import io.github.tks18.pfetl.household.foundation.time.LocalWallTime

private object IncomeEntryGoldenFixtures {
    val today = HouseholdDate(2026, 5, 12)
    val yesterday = HouseholdDate(2026, 5, 11)

    val checkingAccount =
        IncomeAccountOption(
            id = AccountId.fromTrusted("30000000-0000-0000-0000-000000000001"),
            name = "Primary Household Checking",
            currencyId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000001"),
            currencyCode = CurrencyCode.fromTrusted("INR"),
            currencySymbol = "₹",
            decimalScale = 2,
            classification = AccountClassification.ASSET,
            includeInTotals = true,
        )

    val longAccount =
        IncomeAccountOption(
            id = AccountId.fromTrusted("30000000-0000-0000-0000-000000000002"),
            name = "Joint Household Multi-Purpose Reserve & Reimbursements Clearing Account",
            currencyId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000002"),
            currencyCode = CurrencyCode.fromTrusted("USD"),
            currencySymbol = "$",
            decimalScale = 2,
            classification = AccountClassification.ASSET,
            includeInTotals = false,
        )

    val salaryCategory =
        IncomeCategoryOption(
            id = CategoryId.fromTrusted("40000000-0000-0000-0000-000000000001"),
            name = "Salary",
            parentId = null,
            parentName = null,
        )

    val bonusCategory =
        IncomeCategoryOption(
            id = CategoryId.fromTrusted("40000000-0000-0000-0000-000000000002"),
            name = "Quarterly Performance Bonus",
            parentId = salaryCategory.id,
            parentName = "Salary",
        )

    val longCategory =
        IncomeCategoryOption(
            id = CategoryId.fromTrusted("40000000-0000-0000-0000-000000000003"),
            name = "Year-End Variable Compensation & Household Reimbursements Adjustment",
            parentId = salaryCategory.id,
            parentName = "Primary Employment & Consulting Retainers",
        )

    val standardAccounts = listOf(checkingAccount, longAccount)
    val standardCategories = listOf(salaryCategory, bonusCategory, longCategory)
    val standardCurrencies =
        listOf(
            TransactionCurrencyOption(
                id = checkingAccount.currencyId,
                code = checkingAccount.currencyCode,
                name = "Indian Rupee",
                symbol = checkingAccount.currencySymbol,
                decimalScale = checkingAccount.decimalScale,
            ),
            TransactionCurrencyOption(
                id = longAccount.currencyId,
                code = longAccount.currencyCode,
                name = "US Dollar",
                symbol = longAccount.currencySymbol,
                decimalScale = longAccount.decimalScale,
            ),
        )

    fun validState(): IncomeEntryUiState =
        IncomeEntryUiState(
            amountText = "48500.00",
            selectedAccountId = checkingAccount.id,
            selectedCategoryId = bonusCategory.id,
            financialDate = today,
            occurredTime = LocalWallTime(hour = 9, minute = 30),
            todayDate = today,
            baselineDate = today,
            isLoading = false,
            availableAccounts = standardAccounts,
            availableCategories = standardCategories,
        )

    fun crossCurrencySettledState(): IncomeEntryUiState =
        validState().copy(
            amountText = "100.00",
            selectedCurrencyCode = longAccount.currencyCode,
            currencyOverriddenByUser = true,
            fxInputMode = TransactionFxInputMode.SETTLED_AMOUNT,
            settledAmountText = "8550.00",
            availableCurrencies = standardCurrencies,
        )

    fun crossCurrencyRateState(): IncomeEntryUiState =
        validState().copy(
            amountText = "100.00",
            selectedCurrencyCode = longAccount.currencyCode,
            currencyOverriddenByUser = true,
            fxInputMode = TransactionFxInputMode.EXCHANGE_RATE,
            exchangeRateText = "85.50",
            availableCurrencies = standardCurrencies,
        )
}

@PreviewTest
@Preview(name = "Income Entry Empty Light", showBackground = true, widthDp = 360, heightDp = 820)
@Composable
fun IncomeEntryEmptyLightGoldenTest() {
    HouseholdGoldenSurface {
        IncomeEntryScreen(
            uiState =
                IncomeEntryUiState(
                    financialDate = IncomeEntryGoldenFixtures.today,
                    todayDate = IncomeEntryGoldenFixtures.today,
                    baselineDate = IncomeEntryGoldenFixtures.today,
                    isLoading = false,
                    availableAccounts = IncomeEntryGoldenFixtures.standardAccounts,
                    availableCategories = IncomeEntryGoldenFixtures.standardCategories,
                ),
            onAction = {},
        )
    }
}

@PreviewTest
@Preview(name = "Income Entry Partially Filled Light", showBackground = true, widthDp = 360, heightDp = 820)
@Composable
fun IncomeEntryPartiallyFilledGoldenTest() {
    HouseholdGoldenSurface {
        IncomeEntryScreen(
            uiState =
                IncomeEntryUiState(
                    amountText = "2400.50",
                    selectedCategoryId = IncomeEntryGoldenFixtures.salaryCategory.id,
                    selectedAccountId = null,
                    financialDate = IncomeEntryGoldenFixtures.today,
                    todayDate = IncomeEntryGoldenFixtures.today,
                    baselineDate = IncomeEntryGoldenFixtures.today,
                    isLoading = false,
                    availableAccounts = IncomeEntryGoldenFixtures.standardAccounts,
                    availableCategories = IncomeEntryGoldenFixtures.standardCategories,
                ),
            onAction = {},
        )
    }
}

@PreviewTest
@Preview(name = "Income Entry Valid Light", showBackground = true, widthDp = 360, heightDp = 820)
@Composable
fun IncomeEntryValidLightGoldenTest() {
    HouseholdGoldenSurface {
        IncomeEntryScreen(
            uiState = IncomeEntryGoldenFixtures.validState(),
            onAction = {},
        )
    }
}

@PreviewTest
@Preview(name = "Income Entry Negative Correction Light", showBackground = true, widthDp = 360, heightDp = 820)
@Composable
fun IncomeEntryNegativeCorrectionGoldenTest() {
    HouseholdGoldenSurface {
        IncomeEntryScreen(
            uiState =
                IncomeEntryGoldenFixtures.validState().copy(
                    amountText = "-1250.00",
                    financialDate = IncomeEntryGoldenFixtures.yesterday,
                ),
            onAction = {},
        )
    }
}

@PreviewTest
@Preview(name = "Income Entry Validation Errors Light", showBackground = true, widthDp = 360, heightDp = 880)
@Composable
fun IncomeEntryValidationErrorsGoldenTest() {
    HouseholdGoldenSurface {
        IncomeEntryScreen(
            uiState =
                IncomeEntryUiState(
                    amountText = "",
                    selectedAccountId = null,
                    selectedCategoryId = null,
                    financialDate = IncomeEntryGoldenFixtures.today,
                    todayDate = IncomeEntryGoldenFixtures.today,
                    baselineDate = IncomeEntryGoldenFixtures.today,
                    isLoading = false,
                    availableAccounts = IncomeEntryGoldenFixtures.standardAccounts,
                    availableCategories = IncomeEntryGoldenFixtures.standardCategories,
                    validation =
                        IncomeEntryValidation(
                            amountError = IncomeAmountError.Required,
                            accountError = IncomeSelectionError.Required,
                            categoryError = IncomeSelectionError.Required,
                        ),
                ),
            onAction = {},
        )
    }
}

@PreviewTest
@Preview(name = "Income Entry Saving Light", showBackground = true, widthDp = 360, heightDp = 820)
@Composable
fun IncomeEntrySavingGoldenTest() {
    HouseholdGoldenSurface {
        IncomeEntryScreen(
            uiState = IncomeEntryGoldenFixtures.validState().copy(isSaving = true),
            onAction = {},
        )
    }
}

@PreviewTest
@Preview(name = "Income Entry Application Failure Light", showBackground = true, widthDp = 360, heightDp = 880)
@Composable
fun IncomeEntryApplicationFailureGoldenTest() {
    HouseholdGoldenSurface {
        IncomeEntryScreen(
            uiState =
                IncomeEntryGoldenFixtures.validState().copy(
                    submissionError =
                        "Account Primary Household Checking is archived and cannot receive new income.",
                    validation =
                        IncomeEntryValidation(
                            accountError =
                                IncomeSelectionError.ApplicationMessage(
                                    "Account must remain active for income posting.",
                                ),
                        ),
                ),
            onAction = {},
        )
    }
}

@PreviewTest
@Preview(
    name = "Income Entry Dark",
    showBackground = true,
    widthDp = 360,
    heightDp = 820,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
fun IncomeEntryDarkGoldenTest() {
    HouseholdGoldenSurface {
        IncomeEntryScreen(
            uiState = IncomeEntryGoldenFixtures.validState(),
            onAction = {},
        )
    }
}

@PreviewTest
@Preview(
    name = "Income Entry Demo Dark",
    showBackground = true,
    widthDp = 360,
    heightDp = 870,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
fun IncomeEntryDemoDarkGoldenTest() {
    HouseholdGoldenSurface {
        DemoLedgerContent {
            IncomeEntryScreen(
                uiState = IncomeEntryGoldenFixtures.validState(),
                onAction = {},
            )
        }
    }
}

@PreviewTest
@Preview(
    name = "Income Entry 200 Percent Font",
    showBackground = true,
    widthDp = 360,
    heightDp = 1280,
    fontScale = 2.0f,
)
@Composable
fun IncomeEntry200PercentFontGoldenTest() {
    HouseholdGoldenSurface {
        IncomeEntryScreen(
            uiState = IncomeEntryGoldenFixtures.validState(),
            onAction = {},
        )
    }
}

@PreviewTest
@Preview(name = "Income Entry Long Labels Light", showBackground = true, widthDp = 360, heightDp = 880)
@Composable
fun IncomeEntryLongLabelsGoldenTest() {
    HouseholdGoldenSurface {
        IncomeEntryScreen(
            uiState =
                IncomeEntryGoldenFixtures.validState().copy(
                    amountText = "125000.00",
                    selectedAccountId = IncomeEntryGoldenFixtures.longAccount.id,
                    selectedCategoryId = IncomeEntryGoldenFixtures.longCategory.id,
                ),
            onAction = {},
        )
    }
}

@PreviewTest
@Preview(name = "Income Entry Keyboard Visible Light", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
fun IncomeEntryKeyboardVisibleGoldenTest() {
    HouseholdGoldenSurface {
        Box(modifier = Modifier.fillMaxSize()) {
            IncomeEntryScreen(
                uiState =
                    IncomeEntryGoldenFixtures.validState().copy(
                        amountText = "1250.50",
                    ),
                onAction = {},
                modifier = Modifier.padding(bottom = 260.dp),
            )
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                tonalElevation = 4.dp,
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(260.dp),
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            .padding(16.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "Numeric IME (Simulated Keyboard Inset)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@PreviewTest
@Preview(name = "Income FX Light", showBackground = true, widthDp = 360, heightDp = 1080)
@Composable
fun IncomeFxLightGoldenTest() {
    HouseholdGoldenSurface {
        IncomeEntryScreen(
            uiState = IncomeEntryGoldenFixtures.crossCurrencySettledState(),
            onAction = {},
        )
    }
}

@PreviewTest
@Preview(
    name = "Income FX Dark",
    showBackground = true,
    widthDp = 360,
    heightDp = 1080,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
fun IncomeFxDarkGoldenTest() {
    HouseholdGoldenSurface {
        IncomeEntryScreen(
            uiState = IncomeEntryGoldenFixtures.crossCurrencyRateState(),
            onAction = {},
        )
    }
}

@PreviewTest
@Preview(
    name = "Income FX 2x",
    showBackground = true,
    widthDp = 360,
    heightDp = 1600,
    fontScale = 2.0f,
)
@Composable
fun IncomeFx2xFontGoldenTest() {
    HouseholdGoldenSurface {
        IncomeEntryScreen(
            uiState = IncomeEntryGoldenFixtures.crossCurrencySettledState(),
            onAction = {},
        )
    }
}

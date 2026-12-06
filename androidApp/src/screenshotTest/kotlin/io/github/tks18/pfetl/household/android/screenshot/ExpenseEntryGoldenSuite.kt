package io.github.tks18.pfetl.household.android.screenshot

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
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
import io.github.tks18.pfetl.household.android.feature.transactions.expense.ExpenseAccountOption
import io.github.tks18.pfetl.household.android.feature.transactions.expense.ExpenseCategoryOption
import io.github.tks18.pfetl.household.android.feature.transactions.expense.ExpenseEntryOptions
import io.github.tks18.pfetl.household.android.feature.transactions.expense.ExpenseEntryScreen
import io.github.tks18.pfetl.household.android.feature.transactions.expense.ExpenseEntryUiState
import io.github.tks18.pfetl.household.android.ui.presentation.MoneyParseErrorReason
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import io.github.tks18.pfetl.household.foundation.time.LocalWallTime

private object ExpenseGoldenFixtures {
    val date = HouseholdDate(2026, 5, 12)
    val account =
        ExpenseAccountOption(
            id = AccountId.fromTrusted("30000000-0000-0000-0000-000000000001"),
            name = "Household checking",
            currencyCode = CurrencyCode.fromTrusted("INR"),
            currencySymbol = "₹",
            decimalScale = 2,
            includeInTotals = true,
        )
    val category =
        ExpenseCategoryOption(
            id = CategoryId.fromTrusted("40000000-0000-0000-0000-000000000001"),
            name = "Groceries",
            parentName = "Household",
        )
    val options = ExpenseEntryOptions(listOf(account), listOf(category))
    val multiCurrencyOptions =
        ExpenseEntryOptions(
            accounts = listOf(account),
            categories = listOf(category),
            currencies =
                listOf(
                    TransactionCurrencyOption(
                        id = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000001"),
                        code = CurrencyCode.fromTrusted("INR"),
                        name = "Indian Rupee",
                        symbol = "₹",
                        decimalScale = 2,
                    ),
                    TransactionCurrencyOption(
                        id = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000002"),
                        code = CurrencyCode.fromTrusted("USD"),
                        name = "US Dollar",
                        symbol = "$",
                        decimalScale = 2,
                    ),
                ),
        )

    val valid =
        ExpenseEntryUiState(
            financialDate = date,
            amountText = "100.00",
            selectedAccountId = account.id,
            selectedCategoryId = category.id,
            occurredTime = LocalWallTime(hour = 9, minute = 30),
            options = options,
            isLoading = false,
        )

    val crossCurrencySettled =
        valid.copy(
            amountText = "50.00",
            selectedCurrencyCode = CurrencyCode.fromTrusted("USD"),
            currencyOverriddenByUser = true,
            fxInputMode = TransactionFxInputMode.SETTLED_AMOUNT,
            settledAmountText = "4275.00",
            options = multiCurrencyOptions,
        )

    val crossCurrencyRate =
        valid.copy(
            amountText = "50.00",
            selectedCurrencyCode = CurrencyCode.fromTrusted("USD"),
            currencyOverriddenByUser = true,
            fxInputMode = TransactionFxInputMode.EXCHANGE_RATE,
            exchangeRateText = "85.50",
            options = multiCurrencyOptions,
        )
}

@Composable
private fun ExpenseGolden(state: ExpenseEntryUiState) {
    HouseholdGoldenSurface {
        ExpenseEntryScreen(uiState = state, onAction = {})
    }
}

@PreviewTest
@Preview(name = "Expense Entry Empty", showBackground = true, widthDp = 360, heightDp = 870)
@Composable
fun ExpenseEntryEmptyGoldenTest() {
    ExpenseGolden(
        ExpenseEntryUiState(
            financialDate = ExpenseGoldenFixtures.date,
            options = ExpenseGoldenFixtures.options,
            isLoading = false,
        ),
    )
}

@PreviewTest
@Preview(name = "Expense Entry Valid", showBackground = true, widthDp = 360, heightDp = 870)
@Composable
fun ExpenseEntryValidGoldenTest() {
    ExpenseGolden(
        ExpenseGoldenFixtures.valid,
    )
}

@PreviewTest
@Preview(name = "Expense Entry Rebate", showBackground = true, widthDp = 360, heightDp = 870)
@Composable
fun ExpenseEntryRebateGoldenTest() {
    ExpenseGolden(
        ExpenseGoldenFixtures.valid.copy(amountText = "-25.00"),
    )
}

@PreviewTest
@Preview(name = "Expense Entry Validation", showBackground = true, widthDp = 360, heightDp = 870)
@Composable
fun ExpenseEntryValidationGoldenTest() {
    ExpenseGolden(
        ExpenseGoldenFixtures.valid.copy(
            amountText = "0.00",
            amountError = MoneyParseErrorReason.ZERO_NOT_ALLOWED,
        ),
    )
}

@PreviewTest
@Preview(name = "Expense Entry Saving", showBackground = true, widthDp = 360, heightDp = 870)
@Composable
fun ExpenseEntrySavingGoldenTest() {
    ExpenseGolden(
        ExpenseGoldenFixtures.valid.copy(isSaving = true),
    )
}

@PreviewTest
@Preview(name = "Expense Entry Failure", showBackground = true, widthDp = 360, heightDp = 870)
@Composable
fun ExpenseEntryFailureGoldenTest() {
    ExpenseGolden(
        ExpenseGoldenFixtures.valid.copy(
            amountText = "-25.00",
            submissionError = "Unable to save the expense. Try again.",
        ),
    )
}

@PreviewTest
@Preview(name = "Expense Entry Dark", showBackground = true, widthDp = 360, heightDp = 870, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun ExpenseEntryDarkGoldenTest() {
    ExpenseGolden(
        ExpenseGoldenFixtures.valid.copy(amountText = "-25.00"),
    )
}

@PreviewTest
@Preview(
    name = "Expense Entry Demo Dark",
    showBackground = true,
    widthDp = 360,
    heightDp = 870,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
fun ExpenseEntryDemoDarkGoldenTest() {
    HouseholdGoldenSurface {
        DemoLedgerContent {
            ExpenseEntryScreen(
                uiState = ExpenseGoldenFixtures.valid,
                onAction = {},
            )
        }
    }
}

@PreviewTest
@Preview(name = "Expense Entry Large Text", showBackground = true, widthDp = 360, heightDp = 1220, fontScale = 2f)
@Composable
fun ExpenseEntryLargeTextGoldenTest() {
    ExpenseGolden(
        ExpenseGoldenFixtures.valid.copy(amountText = "-25.00"),
    )
}

@PreviewTest
@Preview(name = "Expense Entry Long Labels", showBackground = true, widthDp = 360, heightDp = 940)
@Composable
fun ExpenseEntryLongLabelsGoldenTest() {
    val account = ExpenseGoldenFixtures.account.copy(name = "Joint Household Reimbursements and General Reserve")
    val category =
        ExpenseGoldenFixtures.category.copy(
            name = "Bulk groceries and shared household supplies",
            parentName = "Monthly household essentials",
        )
    ExpenseGolden(
        ExpenseGoldenFixtures.valid.copy(
            options = ExpenseEntryOptions(listOf(account), listOf(category)),
        ),
    )
}

@PreviewTest
@Preview(name = "Expense Entry Keyboard Inset", showBackground = true, widthDp = 360, heightDp = 820)
@Composable
fun ExpenseEntryKeyboardInsetGoldenTest() {
    HouseholdGoldenSurface {
        Box(Modifier.fillMaxSize()) {
            ExpenseEntryScreen(
                uiState = ExpenseGoldenFixtures.valid.copy(amountText = "-25.00"),
                onAction = {},
                modifier = Modifier.padding(bottom = 260.dp),
            )
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(260.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("Simulated numeric keyboard inset")
                }
            }
        }
    }
}

@PreviewTest
@Preview(name = "Expense FX Light", showBackground = true, widthDp = 360, heightDp = 1120)
@Composable
fun ExpenseFxLightGoldenTest() {
    ExpenseGolden(
        ExpenseGoldenFixtures.crossCurrencySettled,
    )
}

@PreviewTest
@Preview(
    name = "Expense FX Dark",
    showBackground = true,
    widthDp = 360,
    heightDp = 1120,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
fun ExpenseFxDarkGoldenTest() {
    ExpenseGolden(
        ExpenseGoldenFixtures.crossCurrencyRate,
    )
}

@PreviewTest
@Preview(
    name = "Expense FX Large",
    showBackground = true,
    widthDp = 360,
    heightDp = 1600,
    fontScale = 2f,
)
@Composable
fun ExpenseFxLargeGoldenTest() {
    ExpenseGolden(
        ExpenseGoldenFixtures.crossCurrencySettled,
    )
}

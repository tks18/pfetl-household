package io.github.tks18.pfetl.household.android.screenshot

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import io.github.tks18.pfetl.household.android.feature.transactions.transfer.TransferAccountError
import io.github.tks18.pfetl.household.android.feature.transactions.transfer.TransferAccountOption
import io.github.tks18.pfetl.household.android.feature.transactions.transfer.TransferAmountError
import io.github.tks18.pfetl.household.android.feature.transactions.transfer.TransferEntryOptions
import io.github.tks18.pfetl.household.android.feature.transactions.transfer.TransferEntryScreen
import io.github.tks18.pfetl.household.android.feature.transactions.transfer.TransferEntryUiState
import io.github.tks18.pfetl.household.android.feature.transactions.transfer.TransferFxInputMode
import io.github.tks18.pfetl.household.android.feature.transactions.transfer.TransferSavedRateHint
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountClassification
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferPairId
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.ExactRate
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import io.github.tks18.pfetl.household.foundation.time.LocalWallTime

private object TransferGoldenFixtures {
    val date = HouseholdDate(2026, 5, 12)
    val openingDate = HouseholdDate(2026, 5, 1)
    val inrId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000001")
    val usdId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000002")
    val inr = CurrencyCode.fromTrusted("INR")
    val usd = CurrencyCode.fromTrusted("USD")

    val checking =
        TransferAccountOption(
            id = AccountId.fromTrusted("30000000-0000-0000-0000-000000000001"),
            name = "Main Checking",
            currencyId = inrId,
            currencyCode = inr,
            currencySymbol = "₹",
            decimalScale = 2,
            classification = AccountClassification.ASSET,
            includeInTotals = true,
            rawBalance = MoneyAmount(2_500_000L, inr),
        )
    val savings =
        TransferAccountOption(
            id = AccountId.fromTrusted("30000000-0000-0000-0000-000000000002"),
            name = "Emergency Savings",
            currencyId = inrId,
            currencyCode = inr,
            currencySymbol = "₹",
            decimalScale = 2,
            classification = AccountClassification.ASSET,
            includeInTotals = true,
            rawBalance = MoneyAmount(5_000_000L, inr),
        )
    val travelUsd =
        TransferAccountOption(
            id = AccountId.fromTrusted("30000000-0000-0000-0000-000000000003"),
            name = "Travel Dollars",
            currencyId = usdId,
            currencyCode = usd,
            currencySymbol = "$",
            decimalScale = 2,
            classification = AccountClassification.ASSET,
            includeInTotals = false,
            rawBalance = MoneyAmount(25_000L, usd),
        )
    val options = TransferEntryOptions(listOf(checking, savings, travelUsd))

    val sameCurrencyPopulated =
        TransferEntryUiState(
            financialDate = date,
            selectedSourceAccountId = checking.id,
            selectedDestinationAccountId = savings.id,
            amountText = "3000.00",
            occurredTime = LocalWallTime(hour = 10, minute = 15),
            options = options,
            isLoading = false,
        )

    val crossCurrencyRate =
        TransferEntryUiState(
            financialDate = date,
            selectedSourceAccountId = travelUsd.id,
            selectedDestinationAccountId = checking.id,
            amountText = "50.00",
            fxInputMode = TransferFxInputMode.EXCHANGE_RATE,
            exchangeRateText = "85",
            savedRateHint = TransferSavedRateHint(ExactRate(85L, 0), openingDate),
            options = options,
            isLoading = false,
        )

    val crossCurrencyDestination =
        TransferEntryUiState(
            financialDate = date,
            selectedSourceAccountId = checking.id,
            selectedDestinationAccountId = travelUsd.id,
            amountText = "8550.00",
            fxInputMode = TransferFxInputMode.DESTINATION_AMOUNT,
            destinationAmountText = "100.00",
            savedRateHint = null,
            options = options,
            isLoading = false,
        )
}

@Composable
private fun TransferGolden(state: TransferEntryUiState) {
    HouseholdGoldenSurface {
        TransferEntryScreen(uiState = state, onAction = {})
    }
}

@PreviewTest
@Preview(name = "Transfer Empty", showBackground = true, widthDp = 360, heightDp = 920)
@Composable
fun TransferEmptyGolden() {
    TransferGolden(
        TransferEntryUiState(
            financialDate = TransferGoldenFixtures.date,
            options = TransferGoldenFixtures.options,
            isLoading = false,
        ),
    )
}

@PreviewTest
@Preview(name = "Transfer Same", showBackground = true, widthDp = 360, heightDp = 980)
@Composable
fun TransferSameGolden() {
    TransferGolden(TransferGoldenFixtures.sameCurrencyPopulated)
}

@PreviewTest
@Preview(name = "Transfer FX Rate", showBackground = true, widthDp = 360, heightDp = 1280)
@Composable
fun TransferFxRateGolden() {
    TransferGolden(TransferGoldenFixtures.crossCurrencyRate)
}

@PreviewTest
@Preview(name = "Transfer FX Dest", showBackground = true, widthDp = 360, heightDp = 1280)
@Composable
fun TransferFxDestGolden() {
    TransferGolden(TransferGoldenFixtures.crossCurrencyDestination)
}

@PreviewTest
@Preview(name = "Transfer Error", showBackground = true, widthDp = 360, heightDp = 1040)
@Composable
fun TransferErrGolden() {
    TransferGolden(
        TransferGoldenFixtures.sameCurrencyPopulated.copy(
            amountText = "0.00",
            amountError = TransferAmountError.MustBePositive,
            destinationAccountError = TransferAccountError.SameAsSource,
            submissionError = "Source and destination accounts must differ.",
        ),
    )
}

@PreviewTest
@Preview(name = "Transfer Saving", showBackground = true, widthDp = 360, heightDp = 980)
@Composable
fun TransferSaveGolden() {
    TransferGolden(
        TransferGoldenFixtures.sameCurrencyPopulated.copy(isSaving = true),
    )
}

@PreviewTest
@Preview(
    name = "Transfer Dark",
    showBackground = true,
    widthDp = 360,
    heightDp = 1280,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
fun TransferDarkGolden() {
    TransferGolden(TransferGoldenFixtures.crossCurrencyRate)
}

@PreviewTest
@Preview(name = "Transfer 2x", showBackground = true, widthDp = 360, heightDp = 1850, fontScale = 2f)
@Composable
fun Transfer2xGolden() {
    TransferGolden(TransferGoldenFixtures.crossCurrencyRate)
}

@PreviewTest
@Preview(name = "Transfer Wide", showBackground = true, widthDp = 840, heightDp = 1120)
@Composable
fun TransferWideGolden() {
    TransferGolden(TransferGoldenFixtures.crossCurrencyRate)
}

@PreviewTest
@Preview(name = "Transfer Edit", showBackground = true, widthDp = 360, heightDp = 1380)
@Composable
fun TransferEditGolden() {
    TransferGolden(
        TransferGoldenFixtures.crossCurrencyRate.copy(
            editingPairId = TransferPairId.fromTrusted("60000000-0000-0000-0000-000000000001"),
            baselineSourceAccountId = TransferGoldenFixtures.travelUsd.id,
            baselineDestinationAccountId = TransferGoldenFixtures.checking.id,
            baselineSourceAccountName = TransferGoldenFixtures.travelUsd.name,
            baselineDestinationAccountName = TransferGoldenFixtures.checking.name,
            baselineAmountText = "50.00",
            baselineFxInputMode = TransferFxInputMode.EXCHANGE_RATE,
            baselineExchangeRateText = "85",
        ),
    )
}

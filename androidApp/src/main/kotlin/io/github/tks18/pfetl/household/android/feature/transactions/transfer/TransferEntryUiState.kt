package io.github.tks18.pfetl.household.android.feature.transactions.transfer

import androidx.compose.runtime.Immutable
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountClassification
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferPairId
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.ExactRate
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import io.github.tks18.pfetl.household.foundation.time.LocalWallTime

@Immutable
internal data class TransferAccountOption(
    val id: AccountId,
    val name: String,
    val currencyId: CurrencyId,
    val currencyCode: CurrencyCode,
    val currencySymbol: String?,
    val decimalScale: Int,
    val classification: AccountClassification,
    val includeInTotals: Boolean,
    val rawBalance: MoneyAmount,
)

@Immutable
internal data class TransferSavedRateHint(
    val rate: ExactRate,
    val effectiveDate: HouseholdDate,
)

@Immutable
internal data class TransferEntryOptions(
    val accounts: List<TransferAccountOption>,
) {
    val hasPrerequisites: Boolean
        get() = accounts.size >= MINIMUM_ACCOUNTS_FOR_TRANSFER

    private companion object {
        const val MINIMUM_ACCOUNTS_FOR_TRANSFER = 2
    }
}

internal enum class TransferFxInputMode {
    DESTINATION_AMOUNT,
    EXCHANGE_RATE,
}

internal enum class TransferEntryPicker {
    SOURCE_ACCOUNT,
    DESTINATION_ACCOUNT,
    DATE,
    TIME,
}

@Immutable
internal sealed interface TransferAccountError {
    data object Required : TransferAccountError

    data object SameAsSource : TransferAccountError

    data object Unavailable : TransferAccountError

    data class ApplicationMessage(
        val message: String,
    ) : TransferAccountError
}

@Immutable
internal sealed interface TransferAmountError {
    data object Required : TransferAmountError

    data object InvalidFormat : TransferAmountError

    data object MustBePositive : TransferAmountError

    data class TooManyDecimals(
        val maxFractionDigits: Int,
        val currencyCode: CurrencyCode,
    ) : TransferAmountError

    data object Overflow : TransferAmountError

    data class ApplicationMessage(
        val message: String,
    ) : TransferAmountError
}

@Immutable
internal sealed interface TransferFxDestinationError {
    data object Required : TransferFxDestinationError

    data object InvalidFormat : TransferFxDestinationError

    data object MustBePositive : TransferFxDestinationError

    data class TooManyDecimals(
        val maxFractionDigits: Int,
        val currencyCode: CurrencyCode,
    ) : TransferFxDestinationError

    data object Overflow : TransferFxDestinationError

    data object RateDerivationFailed : TransferFxDestinationError

    data class ApplicationMessage(
        val message: String,
    ) : TransferFxDestinationError
}

@Immutable
internal sealed interface TransferFxRateError {
    data object Required : TransferFxRateError

    data object InvalidFormat : TransferFxRateError

    data object MustBePositive : TransferFxRateError

    data object TooManyDecimals : TransferFxRateError

    data object Overflow : TransferFxRateError

    data object RoundsToZero : TransferFxRateError

    data object ConversionOverflow : TransferFxRateError

    data class ApplicationMessage(
        val message: String,
    ) : TransferFxRateError
}

@Immutable
internal data class TransferEntryUiState(
    val financialDate: HouseholdDate,
    val editingPairId: TransferPairId? = null,
    val expectedUpdatedAt: EpochMillis? = null,
    val occurredTime: LocalWallTime? = null,
    val selectedSourceAccountId: AccountId? = null,
    val selectedDestinationAccountId: AccountId? = null,
    val amountText: String = "",
    val fxInputMode: TransferFxInputMode = TransferFxInputMode.DESTINATION_AMOUNT,
    val destinationAmountText: String = "",
    val exchangeRateText: String = "",
    val savedRateHint: TransferSavedRateHint? = null,
    val isRateLookupLoading: Boolean = false,
    val today: HouseholdDate = financialDate,
    val baselineDate: HouseholdDate = financialDate,
    val baselineOccurredTime: LocalWallTime? = null,
    val baselineSourceAccountId: AccountId? = null,
    val baselineDestinationAccountId: AccountId? = null,
    val baselineSourceAccountName: String? = null,
    val baselineDestinationAccountName: String? = null,
    val baselineAmountText: String = "",
    val baselineFxInputMode: TransferFxInputMode = TransferFxInputMode.DESTINATION_AMOUNT,
    val baselineDestinationAmountText: String = "",
    val baselineExchangeRateText: String = "",
    val options: TransferEntryOptions? = null,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val isDeleting: Boolean = false,
    val picker: TransferEntryPicker? = null,
    val showDiscardConfirmation: Boolean = false,
    val showDeleteConfirmation: Boolean = false,
    val loadError: String? = null,
    val submissionError: String? = null,
    val deletionError: String? = null,
    val amountError: TransferAmountError? = null,
    val sourceAccountError: TransferAccountError? = null,
    val destinationAccountError: TransferAccountError? = null,
    val fxDestinationError: TransferFxDestinationError? = null,
    val fxRateError: TransferFxRateError? = null,
    val formRevision: Int = 0,
) {
    val isEditMode: Boolean
        get() = editingPairId != null

    val canDelete: Boolean
        get() = isEditMode && options != null && !isLoading && loadError == null

    val sourceAccount: TransferAccountOption?
        get() = selectedSourceAccountId?.let { id -> options?.accounts?.firstOrNull { it.id == id } }

    val destinationAccount: TransferAccountOption?
        get() = selectedDestinationAccountId?.let { id -> options?.accounts?.firstOrNull { it.id == id } }

    val deleteDialogSourceName: String?
        get() =
            baselineSourceAccountName?.takeIf { it.isNotBlank() }
                ?: baselineSourceAccountId?.let { id -> options?.accounts?.firstOrNull { it.id == id }?.name }
                ?: sourceAccount?.name

    val deleteDialogDestinationName: String?
        get() =
            baselineDestinationAccountName?.takeIf { it.isNotBlank() }
                ?: baselineDestinationAccountId?.let { id -> options?.accounts?.firstOrNull { it.id == id }?.name }
                ?: destinationAccount?.name

    val destinationCandidates: List<TransferAccountOption>
        get() =
            options
                ?.accounts
                ?.filter { account -> account.id != selectedSourceAccountId }
                .orEmpty()

    val isCrossCurrency: Boolean
        get() {
            val source = sourceAccount ?: return false
            val destination = destinationAccount ?: return false
            return source.currencyCode != destination.currencyCode
        }

    val isSameCurrency: Boolean
        get() {
            val source = sourceAccount ?: return false
            val destination = destinationAccount ?: return false
            return source.currencyCode == destination.currencyCode
        }

    val canSwapAccounts: Boolean
        get() = selectedSourceAccountId != null || selectedDestinationAccountId != null

    val hasUnsavedChanges: Boolean
        get() =
            if (isEditMode && options == null) {
                false
            } else {
                amountText != baselineAmountText ||
                    selectedSourceAccountId != baselineSourceAccountId ||
                    selectedDestinationAccountId != baselineDestinationAccountId ||
                    financialDate != baselineDate ||
                    occurredTime != baselineOccurredTime ||
                    (isEditMode && fxInputMode != baselineFxInputMode) ||
                    destinationAmountText != baselineDestinationAmountText ||
                    exchangeRateText != baselineExchangeRateText ||
                    sourceAccountError == TransferAccountError.Unavailable ||
                    destinationAccountError == TransferAccountError.Unavailable
            }
}

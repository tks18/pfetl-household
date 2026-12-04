package io.github.tks18.pfetl.household.feature.accounts.domain

import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate

/**
 * Authoritative raw account balance derived exclusively from persisted `transaction_record.account_delta_minor`.
 *
 * [amount] is always denominated in the owning account's currency without cross-currency mixing or
 * classification-specific sign flips. Accounts without qualifying ledger rows return exact zero.
 */
data class AccountRawBalance(
    val accountId: AccountId,
    val amount: MoneyAmount,
    val asOfDate: HouseholdDate?,
)

/**
 * Classification-aware read projection derived from [AccountRawBalance] via [AccountLedgerSemantics].
 *
 * - For [AccountClassification.ASSET], [classificationAmount] equals [rawBalance].
 * - For [AccountClassification.LIABILITY], [classificationAmount] is the signed outstanding balance
 *   (`-rawBalance`), where positive means amount owed and negative means credit/overpayment.
 * - For both classifications, [netWorthContribution] equals [rawBalance].
 */
data class AccountPosition(
    val accountId: AccountId,
    val classification: AccountClassification,
    val rawBalance: MoneyAmount,
    val classificationAmount: MoneyAmount,
    val netWorthContribution: MoneyAmount,
    val asOfDate: HouseholdDate?,
) {
    init {
        require(classificationAmount.currency == rawBalance.currency) {
            "classificationAmount currency must match rawBalance currency."
        }
        require(netWorthContribution.currency == rawBalance.currency) {
            "netWorthContribution currency must match rawBalance currency."
        }
        require(netWorthContribution == rawBalance) {
            "netWorthContribution must equal rawBalance for all account classifications."
        }
        val expectedProjection =
            AccountLedgerSemantics.project(
                classification = classification,
                rawBalanceMinor = rawBalance.minorUnits,
            )
        val expectedClassificationMinor =
            when (expectedProjection) {
                is AccountLedgerProjection.Asset -> expectedProjection.positionAmountMinor
                is AccountLedgerProjection.Liability -> expectedProjection.signedOutstandingMinor
            }
        require(classificationAmount.minorUnits == expectedClassificationMinor) {
            "classificationAmount (${classificationAmount.minorUnits}) must match canonical " +
                "${classification.name} projection ($expectedClassificationMinor)."
        }
    }

    companion object {
        fun fromRawBalance(
            classification: AccountClassification,
            rawBalance: AccountRawBalance,
        ): AppResult<AccountPosition> =
            fromRaw(
                accountId = rawBalance.accountId,
                classification = classification,
                rawBalance = rawBalance.amount,
                asOfDate = rawBalance.asOfDate,
            )

        fun fromRaw(
            accountId: AccountId,
            classification: AccountClassification,
            rawBalance: MoneyAmount,
            asOfDate: HouseholdDate?,
        ): AppResult<AccountPosition> =
            try {
                val projection =
                    AccountLedgerSemantics.project(
                        classification = classification,
                        rawBalanceMinor = rawBalance.minorUnits,
                    )
                val classificationMinor =
                    when (projection) {
                        is AccountLedgerProjection.Asset -> projection.positionAmountMinor
                        is AccountLedgerProjection.Liability -> projection.signedOutstandingMinor
                    }
                AppResult.Success(
                    AccountPosition(
                        accountId = accountId,
                        classification = classification,
                        rawBalance = rawBalance,
                        classificationAmount =
                            MoneyAmount(
                                minorUnits = classificationMinor,
                                currency = rawBalance.currency,
                            ),
                        netWorthContribution = rawBalance,
                        asOfDate = asOfDate,
                    ),
                )
            } catch (overflow: ArithmeticException) {
                AppResult.Failure(
                    AppError.Validation(
                        field = "rawBalance",
                        reason = ValidationReason.OUT_OF_RANGE,
                        message =
                            overflow.message
                                ?: "Account position projection overflowed 64-bit integer minor units.",
                    ),
                )
            }
    }
}

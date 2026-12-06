package io.github.tks18.pfetl.household.feature.transactions.application

import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountReadRepository
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.categories.application.port.CategoryReadRepository
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryId
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryKind
import io.github.tks18.pfetl.household.feature.currency.application.port.CurrencyReadRepository
import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.RateDirection
import io.github.tks18.pfetl.household.feature.transactions.application.port.TransactionRepository
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionExchangeDerivation
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionExchangeFact
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionKind
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionPolicy
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionRecord
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionStatus
import io.github.tks18.pfetl.household.feature.transactions.domain.nextTransactionId
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.ExactRate
import io.github.tks18.pfetl.household.foundation.money.ExactRoundingMode
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.result.fold
import io.github.tks18.pfetl.household.foundation.result.map
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate

/** Shared posting flow for same-currency and cross-currency income and expense transactions. */
internal class PostCategorizedTransaction(
    private val transactions: TransactionRepository,
    private val accounts: AccountReadRepository,
    private val currencies: CurrencyReadRepository,
    private val categories: CategoryReadRepository,
    private val idGenerator: IdGenerator,
    private val clock: HouseholdClock,
    private val policy: TransactionPolicy,
) {
    suspend operator fun invoke(
        categoryKind: CategoryKind,
        accountId: AccountId,
        categoryId: CategoryId,
        amountSpec: CategorizedAmountSpec,
        financialDate: HouseholdDate,
        occurredAt: EpochMillis?,
    ): AppResult<CreatedTransaction> {
        validateAmountSpecShape(amountSpec)?.let { return AppResult.Failure(it) }

        val account =
            accounts.get(accountId).fold({ it }, { return AppResult.Failure(it) })
                ?: return AppResult.Failure(
                    AppError.NotFound(
                        entityKind = "Account",
                        identifier = accountId.value,
                        message = "Account '${accountId.value}' does not exist.",
                    ),
                )
        val accountEligibility = account.requireSelectableForNewUserEntry(field = "accountId")
        if (accountEligibility is AppResult.Failure) return accountEligibility

        val accountCurrency =
            currencies.get(account.currencyId).fold({ it }, { return AppResult.Failure(it) })
                ?: return AppResult.Failure(
                    AppError.NotFound(
                        entityKind = "Currency",
                        identifier = account.currencyId.value,
                        message = "Currency '${account.currencyId.value}' does not exist.",
                    ),
                )

        val category =
            categories.get(categoryId).fold({ it }, { return AppResult.Failure(it) })
                ?: return AppResult.Failure(
                    AppError.NotFound(
                        entityKind = "Category",
                        identifier = categoryId.value,
                        message = "Category '${categoryId.value}' does not exist.",
                    ),
                )
        val categoryEligibility =
            category.requireSelectableForNewUserEntry(expectedKind = categoryKind, field = "categoryId")
        if (categoryEligibility is AppResult.Failure) return categoryEligibility

        val resolvedAmounts =
            resolveAmountsAndExchange(
                spec = amountSpec,
                accountCurrency = accountCurrency,
            ).fold({ it }, { return AppResult.Failure(it) })

        val kind =
            when (categoryKind) {
                CategoryKind.INCOME -> TransactionKind.INCOME
                CategoryKind.EXPENSE -> TransactionKind.EXPENSE
            }
        val semantics =
            policy
                .validateAndDerive(
                    kind = kind,
                    enteredAmount = resolvedAmounts.accountAmount,
                    account = account,
                    accountCurrency = accountCurrency,
                    category = category,
                ).fold({ it }, { return AppResult.Failure(it) })
        val now = clock.now()
        val transactionId = idGenerator.nextTransactionId()
        val record =
            TransactionRecord(
                id = transactionId,
                kind = kind,
                status = TransactionStatus.POSTED,
                financialDate = financialDate,
                occurredAt = occurredAt,
                accountId = account.id,
                currencyId = account.currencyId,
                categoryId = category.id,
                enteredMinorUnits = resolvedAmounts.accountAmount.minorUnits,
                accountDeltaMinor = semantics.accountDeltaMinor,
                createdAt = now,
                updatedAt = now,
            )
        val exchangeFact =
            resolvedAmounts.exchangeTemplate?.let { template ->
                TransactionExchangeFact(
                    transactionId = transactionId,
                    foreignCurrencyId = template.foreignCurrencyId,
                    accountCurrencyId = accountCurrency.id,
                    foreignAmount = template.foreignAmount,
                    accountAmount = resolvedAmounts.accountAmount,
                    exactRate = template.exactRate,
                    rateDirection = RateDirection.DIRECT,
                    derivation = template.derivation,
                    roundingMode = template.roundingMode,
                    roundingDeltaMinor = template.roundingDeltaMinor,
                )
            }
        val persistResult =
            if (exchangeFact == null) {
                transactions.insert(record)
            } else {
                transactions.insertWithExchangeFact(record = record, exchangeFact = exchangeFact)
            }
        return persistResult.map {
            CreatedTransaction(
                transactionId = record.id,
                exchangeFact = exchangeFact,
            )
        }
    }

    private fun validateAmountSpecShape(spec: CategorizedAmountSpec): AppError.Validation? =
        when (spec) {
            is CategorizedAmountSpec.AccountCurrency ->
                when (spec.amount.minorUnits) {
                    0L, Long.MIN_VALUE ->
                        AppError.Validation(
                            field = "enteredAmountMinor",
                            reason = ValidationReason.OUT_OF_RANGE,
                            message =
                                if (spec.amount.minorUnits == 0L) {
                                    "Transaction entered amount must be non-zero."
                                } else {
                                    "Transaction entered amount Long.MIN_VALUE overflows supported precision."
                                },
                        )

                    else -> null
                }

            is CategorizedAmountSpec.ForeignCurrencyAmounts ->
                when {
                    spec.foreignAmount.minorUnits == 0L || spec.foreignAmount.minorUnits == Long.MIN_VALUE ->
                        AppError.Validation(
                            field = "foreignAmountMinor",
                            reason = ValidationReason.OUT_OF_RANGE,
                            message =
                                if (spec.foreignAmount.minorUnits == 0L) {
                                    "Foreign currency amount must be non-zero."
                                } else {
                                    "Foreign currency amount Long.MIN_VALUE overflows supported precision."
                                },
                        )

                    spec.accountAmount.minorUnits == 0L || spec.accountAmount.minorUnits == Long.MIN_VALUE ->
                        AppError.Validation(
                            field = "enteredAmountMinor",
                            reason = ValidationReason.OUT_OF_RANGE,
                            message =
                                if (spec.accountAmount.minorUnits == 0L) {
                                    "Settled account amount must be non-zero."
                                } else {
                                    "Settled account amount Long.MIN_VALUE overflows supported precision."
                                },
                        )

                    spec.foreignAmount.currency == spec.accountAmount.currency ->
                        AppError.Validation(
                            field = "foreignAmount",
                            reason = ValidationReason.INVALID_STATE,
                            message =
                                "Cross-currency transaction requires distinct foreign and account currencies.",
                        )

                    !shareSameSign(spec.foreignAmount.minorUnits, spec.accountAmount.minorUnits) ->
                        AppError.Validation(
                            field = "enteredAmountMinor",
                            reason = ValidationReason.INVALID_STATE,
                            message =
                                "Foreign currency amount and settled account amount must share the same sign.",
                        )

                    else -> null
                }

            is CategorizedAmountSpec.ForeignCurrencyByRate ->
                when {
                    spec.foreignAmount.minorUnits == 0L || spec.foreignAmount.minorUnits == Long.MIN_VALUE ->
                        AppError.Validation(
                            field = "foreignAmountMinor",
                            reason = ValidationReason.OUT_OF_RANGE,
                            message =
                                if (spec.foreignAmount.minorUnits == 0L) {
                                    "Foreign currency amount must be non-zero."
                                } else {
                                    "Foreign currency amount Long.MIN_VALUE overflows supported precision."
                                },
                        )

                    spec.foreignAmount.currency == spec.accountCurrency ->
                        AppError.Validation(
                            field = "foreignAmount",
                            reason = ValidationReason.INVALID_STATE,
                            message =
                                "Cross-currency transaction requires distinct foreign and account currencies.",
                        )

                    spec.rateDirection != RateDirection.DIRECT ->
                        AppError.Validation(
                            field = "rateDirection",
                            reason = ValidationReason.INVALID_STATE,
                            message =
                                "Transaction exchange rate direction must be DIRECT " +
                                    "(1 foreign currency = rate account currency).",
                        )

                    spec.rateBaseCurrency == spec.rateQuoteCurrency ->
                        AppError.Validation(
                            field = "rateQuoteCurrency",
                            reason = ValidationReason.INVALID_STATE,
                            message = "Exchange rate base and quote currencies must differ.",
                        )

                    spec.rateBaseCurrency != spec.foreignAmount.currency ||
                        spec.rateQuoteCurrency != spec.accountCurrency ->
                        AppError.Validation(
                            field = "rateCurrencyPair",
                            reason = ValidationReason.INVALID_STATE,
                            message =
                                "Rate currency pair '${spec.rateBaseCurrency.value} -> " +
                                    "${spec.rateQuoteCurrency.value}' must match transaction direction " +
                                    "'${spec.foreignAmount.currency.value} -> ${spec.accountCurrency.value}'.",
                        )

                    else -> null
                }
        }

    private suspend fun resolveAmountsAndExchange(
        spec: CategorizedAmountSpec,
        accountCurrency: Currency,
    ): AppResult<ResolvedAmounts> =
        when (spec) {
            is CategorizedAmountSpec.AccountCurrency -> {
                if (spec.amount.currency != accountCurrency.code) {
                    AppResult.Failure(
                        AppError.Validation(
                            field = "enteredAmount",
                            reason = ValidationReason.INVALID_STATE,
                            message =
                                "Transaction currency '${spec.amount.currency.value}' does not match " +
                                    "account currency '${accountCurrency.code.value}'.",
                        ),
                    )
                } else {
                    AppResult.Success(
                        ResolvedAmounts(
                            accountAmount = spec.amount,
                            exchangeTemplate = null,
                        ),
                    )
                }
            }

            is CategorizedAmountSpec.ForeignCurrencyAmounts -> {
                if (spec.accountAmount.currency != accountCurrency.code) {
                    return AppResult.Failure(
                        AppError.Validation(
                            field = "enteredAmount",
                            reason = ValidationReason.INVALID_STATE,
                            message =
                                "Settled currency '${spec.accountAmount.currency.value}' does not match " +
                                    "account currency '${accountCurrency.code.value}'.",
                        ),
                    )
                }
                val foreignCurrency =
                    loadActiveForeignCurrency(spec.foreignAmount.currency)
                        .fold({ it }, { return AppResult.Failure(it) })
                val derivedRate =
                    try {
                        ExactRate.deriveFromSignedSameSignAmounts(
                            sourceMinorUnits = spec.foreignAmount.minorUnits,
                            sourceScale = foreignCurrency.decimalScale,
                            destinationMinorUnits = spec.accountAmount.minorUnits,
                            destinationScale = accountCurrency.decimalScale,
                            roundingMode = spec.rateRoundingMode,
                        )
                    } catch (arithmetic: ArithmeticException) {
                        val message = arithmetic.message ?: "Exact rate derivation failed."
                        val reason =
                            if (message.contains("Rounding necessary", ignoreCase = true)) {
                                ValidationReason.INVALID_STATE
                            } else {
                                ValidationReason.OUT_OF_RANGE
                            }
                        return AppResult.Failure(
                            AppError.Validation(
                                field = "exactRate",
                                reason = reason,
                                message = message,
                            ),
                        )
                    }
                AppResult.Success(
                    ResolvedAmounts(
                        accountAmount = spec.accountAmount,
                        exchangeTemplate =
                            ExchangeTemplate(
                                foreignCurrencyId = foreignCurrency.id,
                                foreignAmount = spec.foreignAmount,
                                exactRate = derivedRate,
                                derivation = TransactionExchangeDerivation.EXPLICIT_AMOUNTS,
                                roundingMode = spec.rateRoundingMode,
                                roundingDeltaMinor = 0L,
                            ),
                    ),
                )
            }

            is CategorizedAmountSpec.ForeignCurrencyByRate -> {
                if (spec.accountCurrency != accountCurrency.code) {
                    return AppResult.Failure(
                        AppError.Validation(
                            field = "accountCurrency",
                            reason = ValidationReason.INVALID_STATE,
                            message =
                                "Account currency '${spec.accountCurrency.value}' does not match " +
                                    "account currency '${accountCurrency.code.value}'.",
                        ),
                    )
                }
                val foreignCurrency =
                    loadActiveForeignCurrency(spec.foreignAmount.currency)
                        .fold({ it }, { return AppResult.Failure(it) })
                val conversion =
                    try {
                        spec.rate.convertMinorUnitsDirect(
                            amountMinorUnits = spec.foreignAmount.minorUnits,
                            sourceScale = foreignCurrency.decimalScale,
                            targetScale = accountCurrency.decimalScale,
                            roundingMode = spec.roundingMode,
                        )
                    } catch (arithmetic: ArithmeticException) {
                        val message = arithmetic.message ?: "Cross-currency transaction conversion failed."
                        val reason =
                            if (message.contains("Rounding necessary", ignoreCase = true)) {
                                ValidationReason.INVALID_STATE
                            } else {
                                ValidationReason.OUT_OF_RANGE
                            }
                        return AppResult.Failure(
                            AppError.Validation(
                                field = "enteredAmountMinor",
                                reason = reason,
                                message = message,
                            ),
                        )
                    }
                if (conversion.targetMinorUnits == 0L || conversion.targetMinorUnits == Long.MIN_VALUE) {
                    return AppResult.Failure(
                        AppError.Validation(
                            field = "enteredAmountMinor",
                            reason = ValidationReason.OUT_OF_RANGE,
                            message =
                                if (conversion.targetMinorUnits == 0L) {
                                    "Converted settled amount rounds to zero in '${accountCurrency.code.value}'."
                                } else {
                                    "Converted settled amount overflows '${accountCurrency.code.value}' range."
                                },
                        ),
                    )
                }
                val settledAmount =
                    MoneyAmount(
                        minorUnits = conversion.targetMinorUnits,
                        currency = accountCurrency.code,
                    )
                AppResult.Success(
                    ResolvedAmounts(
                        accountAmount = settledAmount,
                        exchangeTemplate =
                            ExchangeTemplate(
                                foreignCurrencyId = foreignCurrency.id,
                                foreignAmount = spec.foreignAmount,
                                exactRate = spec.rate,
                                derivation = TransactionExchangeDerivation.FOREIGN_AMOUNT_AND_RATE,
                                roundingMode = spec.roundingMode,
                                roundingDeltaMinor = conversion.roundingDeltaMinor,
                            ),
                    ),
                )
            }
        }

    private suspend fun loadActiveForeignCurrency(code: CurrencyCode): AppResult<Currency> {
        val currency =
            currencies.getByCode(code).fold({ it }, { return AppResult.Failure(it) })
                ?: return AppResult.Failure(
                    AppError.NotFound(
                        entityKind = "Currency",
                        identifier = code.value,
                        message = "Foreign currency '${code.value}' does not exist.",
                    ),
                )
        if (!currency.isActive) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "foreignCurrency",
                    reason = ValidationReason.INVALID_STATE,
                    message = "Archived currency '${currency.code.value}' cannot be used for new financial activity.",
                ),
            )
        }
        return AppResult.Success(currency)
    }

    private fun shareSameSign(
        first: Long,
        second: Long,
    ): Boolean = (first > 0L && second > 0L) || (first < 0L && second < 0L)

    private data class ResolvedAmounts(
        val accountAmount: MoneyAmount,
        val exchangeTemplate: ExchangeTemplate?,
    )

    private data class ExchangeTemplate(
        val foreignCurrencyId: CurrencyId,
        val foreignAmount: MoneyAmount,
        val exactRate: ExactRate,
        val derivation: TransactionExchangeDerivation,
        val roundingMode: ExactRoundingMode,
        val roundingDeltaMinor: Long,
    )
}

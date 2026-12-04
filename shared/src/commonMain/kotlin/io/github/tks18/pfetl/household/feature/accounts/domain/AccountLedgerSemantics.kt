package io.github.tks18.pfetl.household.feature.accounts.domain

/**
 * Read-time economic projection derived from an account's raw ledger balance (`SUM(account_delta_minor)`).
 *
 * Projecting never mutates [rawBalanceMinor]. Net-worth contribution always equals [rawBalanceMinor]
 * in account currency regardless of [AccountClassification].
 */
sealed interface AccountLedgerProjection {
    val classification: AccountClassification
    val rawBalanceMinor: Long
    val netWorthContributionMinor: Long

    data class Asset(
        override val rawBalanceMinor: Long,
    ) : AccountLedgerProjection {
        override val classification: AccountClassification = AccountClassification.ASSET
        val positionAmountMinor: Long
            get() = rawBalanceMinor
        override val netWorthContributionMinor: Long
            get() = rawBalanceMinor
    }

    data class Liability(
        override val rawBalanceMinor: Long,
    ) : AccountLedgerProjection {
        override val classification: AccountClassification = AccountClassification.LIABILITY
        val signedOutstandingMinor: Long = AccountLedgerSemantics.negateExact(rawBalanceMinor)
        val isCreditBalance: Boolean
            get() = rawBalanceMinor > 0L
        override val netWorthContributionMinor: Long
            get() = rawBalanceMinor
    }
}

/**
 * Canonical mathematical authority for household account signed ledger coordinates.
 *
 * Frozen coordinate invariant:
 * - `account_delta_minor` is the signed change in the owner's economic position for that account.
 *   Positive improves the owner's economic position; negative worsens it.
 * - Asset examples: income +100 -> delta +100; expense 100 -> delta -100;
 *   transfer out 100 -> delta -100; transfer in 100 -> delta +100.
 * - Liability examples: credit-card purchase 100 -> delta -100; liability fee 10 -> delta -10;
 *   settlement/payment 40 -> delta +40; rebate/credit 15 -> delta +15.
 * - Raw account balance is always `SUM(account_delta_minor)` with zero classification-specific sign flip.
 * - Classification projection happens once at read/presentation boundaries and never clamps liability
 *   credit balances (`rawBalanceMinor > 0` -> `signedOutstandingMinor < 0`).
 */
object AccountLedgerSemantics {
    fun sumDeltasMinor(deltasMinor: Iterable<Long>): Long {
        var total = 0L
        for (delta in deltasMinor) {
            total = addExact(total, delta)
        }
        return total
    }

    fun project(
        classification: AccountClassification,
        rawBalanceMinor: Long,
    ): AccountLedgerProjection =
        when (classification) {
            AccountClassification.ASSET -> AccountLedgerProjection.Asset(rawBalanceMinor = rawBalanceMinor)
            AccountClassification.LIABILITY -> AccountLedgerProjection.Liability(rawBalanceMinor = rawBalanceMinor)
        }

    fun projectFromDeltas(
        classification: AccountClassification,
        deltasMinor: Iterable<Long>,
    ): AccountLedgerProjection =
        project(
            classification = classification,
            rawBalanceMinor = sumDeltasMinor(deltasMinor),
        )

    fun addExact(
        a: Long,
        b: Long,
    ): Long {
        val result = a + b
        if (((a xor result) and (b xor result)) < 0L) {
            throw ArithmeticException("Long overflow summing account ledger deltas: $a + $b")
        }
        return result
    }

    fun negateExact(value: Long): Long {
        if (value == Long.MIN_VALUE) {
            throw ArithmeticException("Long overflow negating Long.MIN_VALUE in ledger projection")
        }
        return -value
    }
}

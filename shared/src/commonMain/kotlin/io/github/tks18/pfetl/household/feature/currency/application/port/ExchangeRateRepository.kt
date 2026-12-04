package io.github.tks18.pfetl.household.feature.currency.application.port

import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.ExchangeRateFact
import io.github.tks18.pfetl.household.feature.currency.domain.ExchangeRateId
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate

/**
 * Read-only persistence port for immutable exchange-rate facts.
 * Safe for both Android and the read-only Windows companion.
 */
interface ExchangeRateReadRepository {
    suspend fun get(id: ExchangeRateId): AppResult<ExchangeRateFact?>

    suspend fun selectLatestEligible(
        baseCurrencyId: CurrencyId,
        quoteCurrencyId: CurrencyId,
        asOfDate: HouseholdDate,
    ): AppResult<ExchangeRateFact?>

    suspend fun listForPair(
        baseCurrencyId: CurrencyId,
        quoteCurrencyId: CurrencyId,
        fromDate: HouseholdDate,
        toDate: HouseholdDate,
    ): AppResult<List<ExchangeRateFact>>
}

/**
 * Authoritative read/write persistence port for immutable exchange-rate facts.
 * Restricted to the authoritative Android writer platform.
 */
interface ExchangeRateRepository : ExchangeRateReadRepository {
    suspend fun insert(fact: ExchangeRateFact): AppResult<Unit>
}

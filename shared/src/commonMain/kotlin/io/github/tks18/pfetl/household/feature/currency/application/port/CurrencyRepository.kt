package io.github.tks18.pfetl.household.feature.currency.application.port

import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.time.EpochMillis

/**
 * Read-only persistence port for canonical household currencies.
 * Safe for both Android and the read-only Windows companion.
 */
interface CurrencyReadRepository {
    suspend fun get(id: CurrencyId): AppResult<Currency?>

    suspend fun getByCode(code: CurrencyCode): AppResult<Currency?>

    suspend fun listActive(): AppResult<List<Currency>>

    suspend fun listAll(): AppResult<List<Currency>>
}

/**
 * Full authoritative read/write persistence port for canonical household currencies.
 * Restricted to the authoritative Android writer platform.
 */
interface CurrencyRepository : CurrencyReadRepository {
    suspend fun insert(currency: Currency): AppResult<Unit>

    suspend fun updateMetadata(currency: Currency): AppResult<Unit>

    suspend fun archive(
        id: CurrencyId,
        updatedAt: EpochMillis,
    ): AppResult<Unit>
}

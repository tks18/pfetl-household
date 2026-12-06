package io.github.tks18.pfetl.household.feature.transactions.application.port

import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.transactions.domain.PersistedCategorizedTransaction
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionExchangeFact
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionId
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionRecord
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate

/**
 * Read-only persistence port for canonical ledger transactions and raw delta aggregations.
 * Safe for both Android and the read-only Windows companion.
 */
interface TransactionReadRepository {
    suspend fun get(id: TransactionId): AppResult<TransactionRecord?>

    suspend fun getExchangeFact(id: TransactionId): AppResult<TransactionExchangeFact?>

    suspend fun getWithExchangeFact(id: TransactionId): AppResult<PersistedCategorizedTransaction?>

    suspend fun getOpeningBalanceByAccount(accountId: AccountId): AppResult<TransactionRecord?>

    suspend fun selectRawBalanceMinorForAccount(
        accountId: AccountId,
        asOfDate: HouseholdDate? = null,
    ): AppResult<Long>

    suspend fun selectRawBalancesMinorForAccounts(
        accountIds: Set<AccountId>,
        asOfDate: HouseholdDate? = null,
    ): AppResult<Map<AccountId, Long>>

    suspend fun selectRawBalancesMinorForAllAccounts(asOfDate: HouseholdDate? = null): AppResult<Map<AccountId, Long>>
}

/**
 * Authoritative read/write persistence port for canonical ledger transactions.
 * Restricted to the authoritative Android writer platform.
 */
interface TransactionRepository : TransactionReadRepository {
    suspend fun insert(record: TransactionRecord): AppResult<Unit>

    suspend fun insertWithExchangeFact(
        record: TransactionRecord,
        exchangeFact: TransactionExchangeFact?,
    ): AppResult<Unit>

    suspend fun update(record: TransactionRecord): AppResult<TransactionRecord>

    suspend fun updateWithExchangeFact(
        record: TransactionRecord,
        exchangeFact: TransactionExchangeFact?,
    ): AppResult<PersistedCategorizedTransaction>

    suspend fun void(
        id: TransactionId,
        voidedAt: EpochMillis,
    ): AppResult<TransactionRecord>

    suspend fun insertOpeningBalance(record: TransactionRecord): AppResult<Unit>

    suspend fun updateOpeningBalancePreservingId(
        accountId: AccountId,
        expectedTransactionId: TransactionId?,
        financialDate: HouseholdDate,
        occurredAt: EpochMillis?,
        rawBookBalance: MoneyAmount,
        updatedAt: EpochMillis,
    ): AppResult<TransactionRecord>
}

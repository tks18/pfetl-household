package io.github.tks18.pfetl.household.infrastructure.database

import app.cash.sqldelight.db.SqlDriver
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.infrastructure.database.evidence.generated.EvidenceDatabase
import io.github.tks18.pfetl.household.infrastructure.database.household.generated.HouseholdDatabase

/**
 * Read-only query surface over `household.db` platform probe data.
 * Keeps generated SQLDelight types encapsulated inside `infrastructure.database`.
 */
class HouseholdReadOnlyProbeReader(
    private val driver: SqlDriver,
) : AutoCloseable {
    private val database: HouseholdDatabase = HouseholdDatabase(driver)

    fun inspectPragmas(): AppResult<DatabasePragmaState> =
        runDatabaseCall("household.inspectPragmas") {
            readPragmaState(driver)
        }

    fun schemaVersion(): AppResult<Long> =
        runDatabaseCall("household.schemaVersion") {
            queryPragmaLong(driver, "user_version")
        }

    fun readProbe(probeId: String): AppResult<HouseholdProbeRecord?> =
        runDatabaseCall("household.readProbe") {
            database.householdPlatformProbeQueries
                .selectById(probeId)
                .executeAsOneOrNull()
                ?.let { row ->
                    HouseholdProbeRecord(
                        probeId = row.probe_id,
                        textValue = row.text_value,
                        probeNote = row.probe_note,
                    )
                }
        }

    fun listProbes(): AppResult<List<HouseholdProbeRecord>> =
        runDatabaseCall("household.listProbes") {
            database.householdPlatformProbeQueries
                .selectAll()
                .executeAsList()
                .map { row ->
                    HouseholdProbeRecord(
                        probeId = row.probe_id,
                        textValue = row.text_value,
                        probeNote = row.probe_note,
                    )
                }
        }

    fun countProbes(): AppResult<Long> =
        runDatabaseCall("household.countProbes") {
            database.householdPlatformProbeQueries.countAll().executeAsOne()
        }

    override fun close() {
        driver.close()
    }
}

/**
 * Read-only query surface over `household_evidence.db` platform probe data.
 * Keeps generated SQLDelight types encapsulated inside `infrastructure.database`.
 */
class EvidenceReadOnlyProbeReader(
    private val driver: SqlDriver,
) : AutoCloseable {
    private val database: EvidenceDatabase = EvidenceDatabase(driver)

    fun inspectPragmas(): AppResult<DatabasePragmaState> =
        runDatabaseCall("evidence.inspectPragmas") {
            readPragmaState(driver)
        }

    fun schemaVersion(): AppResult<Long> =
        runDatabaseCall("evidence.schemaVersion") {
            queryPragmaLong(driver, "user_version")
        }

    fun readProbe(probeId: String): AppResult<EvidenceProbeRecord?> =
        runDatabaseCall("evidence.readProbe") {
            database.evidencePlatformProbeQueries
                .selectById(probeId)
                .executeAsOneOrNull()
                ?.let { row ->
                    EvidenceProbeRecord(
                        probeId = row.probe_id,
                        payload = row.payload,
                        byteSize = row.byte_size,
                    )
                }
        }

    fun countProbes(): AppResult<Long> =
        runDatabaseCall("evidence.countProbes") {
            database.evidencePlatformProbeQueries.countAll().executeAsOne()
        }

    override fun close() {
        driver.close()
    }
}

/**
 * Read/write probe store for `household.db` (Android & persistence gate verification only).
 * Must never be wired into the read-only desktop application graph.
 */
class HouseholdWriteProbeStore(
    private val driver: SqlDriver,
) : AutoCloseable {
    private val database: HouseholdDatabase = HouseholdDatabase(driver)

    fun inspectPragmas(): AppResult<DatabasePragmaState> =
        runDatabaseCall("household.inspectPragmas") {
            readPragmaState(driver)
        }

    fun schemaVersion(): AppResult<Long> =
        runDatabaseCall("household.schemaVersion") {
            queryPragmaLong(driver, "user_version")
        }

    fun upsertProbe(record: HouseholdProbeRecord): AppResult<Unit> =
        runDatabaseCall("household.upsertProbe") {
            database.householdPlatformProbeQueries.upsertProbe(
                probeId = record.probeId,
                textValue = record.textValue,
                probeNote = record.probeNote,
            )
        }

    fun readProbe(probeId: String): AppResult<HouseholdProbeRecord?> =
        runDatabaseCall("household.readProbe") {
            database.householdPlatformProbeQueries
                .selectById(probeId)
                .executeAsOneOrNull()
                ?.let { row ->
                    HouseholdProbeRecord(
                        probeId = row.probe_id,
                        textValue = row.text_value,
                        probeNote = row.probe_note,
                    )
                }
        }

    fun countProbes(): AppResult<Long> =
        runDatabaseCall("household.countProbes") {
            database.householdPlatformProbeQueries.countAll().executeAsOne()
        }

    fun runDualWriteTransaction(
        first: HouseholdProbeRecord,
        second: HouseholdProbeRecord,
        failBetweenWrites: Boolean = false,
    ): AppResult<Unit> =
        runDatabaseCall("household.runDualWriteTransaction") {
            database.transaction {
                database.householdPlatformProbeQueries.upsertProbe(
                    probeId = first.probeId,
                    textValue = first.textValue,
                    probeNote = first.probeNote,
                )
                if (failBetweenWrites) {
                    throw IllegalStateException("Forced transaction failure for rollback verification.")
                }
                database.householdPlatformProbeQueries.upsertProbe(
                    probeId = second.probeId,
                    textValue = second.textValue,
                    probeNote = second.probeNote,
                )
            }
        }

    override fun close() {
        driver.close()
    }
}

/**
 * Read/write probe store for `household_evidence.db` (Android & persistence gate verification only).
 * Must never be wired into the read-only desktop application graph.
 */
class EvidenceWriteProbeStore(
    private val driver: SqlDriver,
) : AutoCloseable {
    private val database: EvidenceDatabase = EvidenceDatabase(driver)

    fun inspectPragmas(): AppResult<DatabasePragmaState> =
        runDatabaseCall("evidence.inspectPragmas") {
            readPragmaState(driver)
        }

    fun schemaVersion(): AppResult<Long> =
        runDatabaseCall("evidence.schemaVersion") {
            queryPragmaLong(driver, "user_version")
        }

    fun upsertProbe(record: EvidenceProbeRecord): AppResult<Unit> =
        runDatabaseCall("evidence.upsertProbe") {
            database.evidencePlatformProbeQueries.upsertProbe(
                probeId = record.probeId,
                payload = record.payload,
                byteSize = record.byteSize,
            )
        }

    fun readProbe(probeId: String): AppResult<EvidenceProbeRecord?> =
        runDatabaseCall("evidence.readProbe") {
            database.evidencePlatformProbeQueries
                .selectById(probeId)
                .executeAsOneOrNull()
                ?.let { row ->
                    EvidenceProbeRecord(
                        probeId = row.probe_id,
                        payload = row.payload,
                        byteSize = row.byte_size,
                    )
                }
        }

    fun countProbes(): AppResult<Long> =
        runDatabaseCall("evidence.countProbes") {
            database.evidencePlatformProbeQueries.countAll().executeAsOne()
        }

    override fun close() {
        driver.close()
    }
}

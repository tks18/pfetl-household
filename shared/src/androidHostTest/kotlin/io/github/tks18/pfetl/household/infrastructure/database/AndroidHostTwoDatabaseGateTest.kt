package io.github.tks18.pfetl.household.infrastructure.database

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.infrastructure.database.evidence.generated.EvidenceDatabase
import io.github.tks18.pfetl.household.infrastructure.database.household.generated.HouseholdDatabase
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AndroidHostTwoDatabaseGateTest {
    @Test
    fun schemasSupportTransactionsMigrationsAndBinaryBlobsOnHost() {
        openInMemoryDriver().use { householdDriver ->
            HouseholdDatabase.Schema.create(householdDriver)
            HouseholdWriteProbeStore(householdDriver).use { store ->
                val pragmas =
                    assertIs<AppResult.Success<DatabasePragmaState>>(
                        store.inspectPragmas(),
                    ).value
                assertTrue(pragmas.foreignKeysEnabled)
                assertIs<AppResult.Success<Unit>>(
                    store.runDualWriteTransaction(
                        first = HouseholdProbeRecord("h-1", "alpha"),
                        second = HouseholdProbeRecord("h-2", "beta"),
                        failBetweenWrites = false,
                    ),
                )
                assertIs<AppResult.Failure>(
                    store.runDualWriteTransaction(
                        first = HouseholdProbeRecord("h-fail", "bad"),
                        second = HouseholdProbeRecord("h-fail-2", "bad"),
                        failBetweenWrites = true,
                    ),
                )
                assertNull(assertIs<AppResult.Success<HouseholdProbeRecord?>>(store.readProbe("h-fail")).value)
                assertEquals(2L, assertIs<AppResult.Success<Long>>(store.countProbes()).value)
            }
        }

        openInMemoryDriver().use { evidenceDriver ->
            EvidenceDatabase.Schema.create(evidenceDriver)
            EvidenceWriteProbeStore(evidenceDriver).use { store ->
                val payload = ByteArray(1024 * 1024) { idx -> if (idx % 13 == 0) 0 else (idx and 0xFF).toByte() }
                assertIs<AppResult.Success<Unit>>(
                    store.upsertProbe(EvidenceProbeRecord("ev-1mb", payload)),
                )
                val loaded =
                    requireNotNull(
                        assertIs<AppResult.Success<EvidenceProbeRecord?>>(store.readProbe("ev-1mb")).value,
                    )
                assertContentEquals(payload, loaded.payload)
                assertEquals(sha256Hex(payload), sha256Hex(loaded.payload))
            }
        }

        openInMemoryDriver().use { migratedDriver ->
            migratedDriver.execute(
                null,
                "CREATE TABLE household_platform_probe(probe_id TEXT NOT NULL PRIMARY KEY, text_value TEXT NOT NULL);",
                0,
            )
            migratedDriver.execute(
                null,
                "INSERT INTO household_platform_probe(probe_id, text_value) VALUES ('seed', 'ok');",
                0,
            )
            HouseholdDatabase.Schema.migrate(migratedDriver, 1L, HouseholdDatabase.Schema.version)
            val cols =
                migratedDriver
                    .executeQuery(
                        identifier = null,
                        sql = "PRAGMA table_info(household_platform_probe);",
                        mapper = { cursor ->
                            val names = mutableListOf<String>()
                            while (cursor.next().value) {
                                names.add(cursor.getString(1).orEmpty())
                            }
                            QueryResult.Value(names)
                        },
                        parameters = 0,
                    ).value
            assertEquals(listOf("probe_id", "text_value", "probe_note"), cols)
        }
    }

    private fun openInMemoryDriver(): SqlDriver =
        JdbcSqliteDriver(
            url = JdbcSqliteDriver.IN_MEMORY,
            properties = Properties().apply { setProperty("foreign_keys", "true") },
        )
}

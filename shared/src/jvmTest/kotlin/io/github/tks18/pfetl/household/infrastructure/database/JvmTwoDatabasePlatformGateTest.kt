package io.github.tks18.pfetl.household.infrastructure.database

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.infrastructure.database.evidence.generated.EvidenceDatabase
import io.github.tks18.pfetl.household.infrastructure.database.household.generated.HouseholdDatabase
import java.io.File
import java.nio.file.Files
import java.sql.SQLException
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class JvmTwoDatabasePlatformGateTest {
    @Test
    fun twoDatabasesArePhysicallyIndependentAndReadOnlyOpenEnforcesQueryOnlyOnWindows() {
        val tempDir = Files.createTempDirectory("pfetl-phase15-ro-").toFile()
        try {
            val householdFile = File(tempDir, DatabaseFileNames.HOUSEHOLD_DB)
            val evidenceFile = File(tempDir, DatabaseFileNames.EVIDENCE_DB)

            openTestReadWriteFileDriver(householdFile).use { driver ->
                HouseholdDatabase.Schema.create(driver)
                HouseholdWriteProbeStore(driver).use { store ->
                    assertIs<AppResult.Success<Unit>>(
                        store.upsertProbe(
                            HouseholdProbeRecord(
                                probeId = "probe-1",
                                textValue = "household-ok",
                                probeNote = "v2-note",
                            ),
                        ),
                    )
                }
            }

            val sampleBinary = byteArrayOf(0x00, 0x01, 0x7F, 0x00, -1, 0x2A, 0x00)
            openTestReadWriteFileDriver(evidenceFile).use { driver ->
                EvidenceDatabase.Schema.create(driver)
                EvidenceWriteProbeStore(driver).use { store ->
                    assertIs<AppResult.Success<Unit>>(
                        store.upsertProbe(
                            EvidenceProbeRecord(
                                probeId = "blob-1",
                                payload = sampleBinary,
                            ),
                        ),
                    )
                }
            }

            assertTrue(householdFile.exists() && householdFile.length() > 0L)
            assertTrue(evidenceFile.exists() && evidenceFile.length() > 0L)

            val readOnlyFactory = JvmReadOnlyDatabaseDriverFactory()

            val householdOpenResult =
                readOnlyFactory.openReadOnlyDriver(
                    kind = DatabaseKind.HOUSEHOLD,
                    databasePath = householdFile.absolutePath,
                )
            assertTrue(
                householdOpenResult is AppResult.Success,
                "Expected household read-only open to succeed, got: ${(householdOpenResult as? AppResult.Failure)?.error}",
            )
            val householdDriver = householdOpenResult.value

            HouseholdReadOnlyProbeReader(householdDriver).use { reader ->
                val pragmas = assertIs<AppResult.Success<DatabasePragmaState>>(reader.inspectPragmas()).value
                assertTrue(pragmas.queryOnlyEnabled)
                assertTrue(pragmas.foreignKeysEnabled)

                val probe = assertIs<AppResult.Success<HouseholdProbeRecord?>>(reader.readProbe("probe-1")).value
                assertEquals(
                    HouseholdProbeRecord(probeId = "probe-1", textValue = "household-ok", probeNote = "v2-note"),
                    probe,
                )

                // Verify tables are physically separate across DBs
                assertFalse(tableExists(householdDriver, "evidence_platform_probe"))
                assertTrue(tableExists(householdDriver, "household_platform_probe"))

                // Direct writes through raw driver must fail under READONLY + PRAGMA query_only=ON
                assertFailsWith<SQLException> {
                    householdDriver.execute(
                        null,
                        "INSERT INTO household_platform_probe(probe_id, text_value, probe_note) VALUES ('bad', 'x', '');",
                        0,
                    )
                }
                assertFailsWith<SQLException> {
                    householdDriver.execute(
                        null,
                        "UPDATE household_platform_probe SET text_value = 'mutated' WHERE probe_id = 'probe-1';",
                        0,
                    )
                }
                assertFailsWith<SQLException> {
                    householdDriver.execute(null, "CREATE TABLE illegal_table(id TEXT PRIMARY KEY);", 0)
                }
                assertFailsWith<SQLException> {
                    householdDriver.execute(null, "PRAGMA user_version = 99;", 0)
                }
            }

            val evidenceOpenResult =
                readOnlyFactory.openReadOnlyDriver(
                    kind = DatabaseKind.EVIDENCE,
                    databasePath = evidenceFile.absolutePath,
                )
            assertTrue(
                evidenceOpenResult is AppResult.Success,
                "Expected evidence read-only open to succeed, got: ${(evidenceOpenResult as? AppResult.Failure)?.error}",
            )
            val evidenceDriver = evidenceOpenResult.value

            EvidenceReadOnlyProbeReader(evidenceDriver).use { reader ->
                val pragmas = assertIs<AppResult.Success<DatabasePragmaState>>(reader.inspectPragmas()).value
                assertTrue(pragmas.queryOnlyEnabled)
                assertTrue(pragmas.foreignKeysEnabled)

                assertFalse(tableExists(evidenceDriver, "household_platform_probe"))
                assertTrue(tableExists(evidenceDriver, "evidence_platform_probe"))

                val readRecord = assertIs<AppResult.Success<EvidenceProbeRecord?>>(reader.readProbe("blob-1")).value
                val nonNullRecord = requireNotNull(readRecord)
                assertContentEquals(sampleBinary, nonNullRecord.payload)
                assertEquals(sha256Hex(sampleBinary), sha256Hex(nonNullRecord.payload))
                assertEquals(sampleBinary.size.toLong(), nonNullRecord.byteSize)

                assertFailsWith<SQLException> {
                    evidenceDriver.execute(
                        null,
                        "DELETE FROM evidence_platform_probe WHERE probe_id = 'blob-1';",
                        0,
                    )
                }
            }

            assertTrue(
                householdFile.delete(),
                "Expected closed household.db handle to be releasable on Windows.",
            )
            assertTrue(
                evidenceFile.delete(),
                "Expected closed household_evidence.db handle to be releasable on Windows.",
            )
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun readOnlyFactoryFailsCleanlyForMissingOrBlankPaths() {
        val factory = JvmReadOnlyDatabaseDriverFactory()

        val blankResult = factory.openReadOnlyDriver(DatabaseKind.HOUSEHOLD, "   ")
        val blankError = assertIs<AppResult.Failure>(blankResult).error
        assertIs<AppError.StorageFailure>(blankError)

        val missingResult = factory.openReadOnlyDriver(DatabaseKind.EVIDENCE, "nonexistent-dir/household_evidence.db")
        val missingError = assertIs<AppResult.Failure>(missingResult).error
        assertIs<AppError.StorageFailure>(missingError)
    }

    @Test
    fun householdTransactionCommitAndForcedRollbackAndForeignKeyEnforcement() {
        openTestInMemoryDriver().use { driver ->
            HouseholdDatabase.Schema.create(driver)
            HouseholdWriteProbeStore(driver).use { store ->
                val pragmas = assertIs<AppResult.Success<DatabasePragmaState>>(store.inspectPragmas()).value
                assertTrue(pragmas.foreignKeysEnabled)

                // Commit path
                assertIs<AppResult.Success<Unit>>(
                    store.runDualWriteTransaction(
                        first = HouseholdProbeRecord("tx-a", "one"),
                        second = HouseholdProbeRecord("tx-b", "two"),
                        failBetweenWrites = false,
                    ),
                )
                assertEquals(2L, assertIs<AppResult.Success<Long>>(store.countProbes()).value)

                // Rollback path: failure between statements must leave zero partial writes
                val rollbackResult =
                    store.runDualWriteTransaction(
                        first = HouseholdProbeRecord("tx-rollback-1", "should-not-persist"),
                        second = HouseholdProbeRecord("tx-rollback-2", "should-not-persist"),
                        failBetweenWrites = true,
                    )
                assertIs<AppResult.Failure>(rollbackResult)
                assertNull(assertIs<AppResult.Success<HouseholdProbeRecord?>>(store.readProbe("tx-rollback-1")).value)
                assertNull(assertIs<AppResult.Success<HouseholdProbeRecord?>>(store.readProbe("tx-rollback-2")).value)
                assertEquals(2L, assertIs<AppResult.Success<Long>>(store.countProbes()).value)

                // Foreign-key enforcement proof on the exact open driver configuration
                driver.execute(null, "CREATE TABLE fk_parent(id TEXT NOT NULL PRIMARY KEY);", 0)
                driver.execute(
                    null,
                    "CREATE TABLE fk_child(id TEXT NOT NULL PRIMARY KEY, parent_id TEXT NOT NULL REFERENCES fk_parent(id) ON DELETE RESTRICT);",
                    0,
                )
                driver.execute(null, "INSERT INTO fk_parent(id) VALUES ('parent-1');", 0)
                driver.execute(null, "INSERT INTO fk_child(id, parent_id) VALUES ('child-1', 'parent-1');", 0)

                assertFailsWith<SQLException> {
                    driver.execute(null, "INSERT INTO fk_child(id, parent_id) VALUES ('child-orphan', 'missing');", 0)
                }
                assertFailsWith<SQLException> {
                    driver.execute(null, "DELETE FROM fk_parent WHERE id = 'parent-1';", 0)
                }
            }
        }
    }

    @Test
    fun householdAndEvidenceMigrationsPreserveDataAndMatchFreshLatestSchema() {
        val tempDir = Files.createTempDirectory("pfetl-phase15-mig-").toFile()
        try {
            val freshHousehold = File(tempDir, "fresh_household.db")
            val migratedHousehold = File(tempDir, "migrated_household.db")

            openTestReadWriteFileDriver(freshHousehold).use { driver ->
                HouseholdDatabase.Schema.create(driver)
            }
            openTestReadWriteFileDriver(migratedHousehold).use { driver ->
                // Seed authentic v1 schema + probe data
                driver.execute(
                    null,
                    "CREATE TABLE household_platform_probe(probe_id TEXT NOT NULL PRIMARY KEY, text_value TEXT NOT NULL);",
                    0,
                )
                driver.execute(
                    null,
                    "INSERT INTO household_platform_probe(probe_id, text_value) VALUES ('v1-row', 'preserved-value');",
                    0,
                )
                HouseholdDatabase.Schema.migrate(driver, 1L, HouseholdDatabase.Schema.version)

                HouseholdReadOnlyProbeReader(driver).use { reader ->
                    val migratedRow =
                        assertIs<AppResult.Success<HouseholdProbeRecord?>>(
                            reader.readProbe("v1-row"),
                        ).value
                    assertEquals(
                        HouseholdProbeRecord(probeId = "v1-row", textValue = "preserved-value", probeNote = ""),
                        migratedRow,
                    )
                }
            }

            assertEquals(
                readTableColumns(freshHousehold, "household_platform_probe"),
                readTableColumns(migratedHousehold, "household_platform_probe"),
            )

            val freshEvidence = File(tempDir, "fresh_evidence.db")
            val migratedEvidence = File(tempDir, "migrated_evidence.db")
            val seededPayload = byteArrayOf(0x00, 0x11, 0x22, 0x00, -128, 127)

            openTestReadWriteFileDriver(freshEvidence).use { driver ->
                EvidenceDatabase.Schema.create(driver)
            }
            openTestReadWriteFileDriver(migratedEvidence).use { driver ->
                driver.execute(
                    null,
                    "CREATE TABLE evidence_platform_probe(probe_id TEXT NOT NULL PRIMARY KEY, payload BLOB NOT NULL);",
                    0,
                )
                driver.execute(
                    identifier = null,
                    sql = "INSERT INTO evidence_platform_probe(probe_id, payload) VALUES (?, ?);",
                    parameters = 2,
                    binders = {
                        bindString(0, "v1-blob")
                        bindBytes(1, seededPayload)
                    },
                )
                EvidenceDatabase.Schema.migrate(driver, 1L, EvidenceDatabase.Schema.version)

                EvidenceReadOnlyProbeReader(driver).use { reader ->
                    val migratedRow =
                        assertIs<AppResult.Success<EvidenceProbeRecord?>>(
                            reader.readProbe("v1-blob"),
                        ).value
                    val nonNull = requireNotNull(migratedRow)
                    assertContentEquals(seededPayload, nonNull.payload)
                    assertEquals(0L, nonNull.byteSize)
                }
            }

            assertEquals(
                readTableColumns(freshEvidence, "evidence_platform_probe"),
                readTableColumns(migratedEvidence, "evidence_platform_probe"),
            )
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun evidenceBinaryBlobsRoundTripWithExactSha256At1KbAnd1Mb() {
        openTestInMemoryDriver().use { driver ->
            EvidenceDatabase.Schema.create(driver)
            EvidenceWriteProbeStore(driver).use { store ->
                listOf(1024, 1024 * 1024).forEach { size ->
                    val payload =
                        ByteArray(size) { index ->
                            when {
                                index % 17 == 0 -> 0
                                else -> ((index * 31 + 7) and 0xFF).toByte()
                            }
                        }
                    val expectedHash = sha256Hex(payload)
                    val probeId = "blob-$size"

                    assertIs<AppResult.Success<Unit>>(
                        store.upsertProbe(EvidenceProbeRecord(probeId = probeId, payload = payload)),
                    )
                    val loaded =
                        requireNotNull(
                            assertIs<AppResult.Success<EvidenceProbeRecord?>>(store.readProbe(probeId)).value,
                        )
                    assertEquals(size, loaded.payload.size)
                    assertEquals(size.toLong(), loaded.byteSize)
                    assertContentEquals(payload, loaded.payload)
                    assertEquals(expectedHash, sha256Hex(loaded.payload))
                }
            }
        }
    }

    @Test
    fun androidSqlDriverIsAbsentFromJvmRuntimeClasspath() {
        assertFailsWith<ClassNotFoundException> {
            Class.forName("app.cash.sqldelight.driver.android.AndroidSqliteDriver")
        }
    }

    private fun openTestInMemoryDriver(): SqlDriver =
        JdbcSqliteDriver(
            url = JdbcSqliteDriver.IN_MEMORY,
            properties = Properties().apply { setProperty("foreign_keys", "true") },
        )

    private fun openTestReadWriteFileDriver(file: File): SqlDriver =
        JdbcSqliteDriver(
            url = "jdbc:sqlite:${file.absolutePath}",
            properties = Properties().apply { setProperty("foreign_keys", "true") },
        )

    private fun tableExists(
        driver: SqlDriver,
        tableName: String,
    ): Boolean =
        driver
            .executeQuery(
                identifier = null,
                sql = "SELECT COUNT(*) FROM sqlite_master WHERE type = 'table' AND name = ?;",
                mapper = { cursor ->
                    val hasRow = cursor.next()
                    QueryResult.Value(if (hasRow.value) (cursor.getLong(0) ?: 0L) > 0L else false)
                },
                parameters = 1,
                binders = { bindString(0, tableName) },
            ).value

    private fun readTableColumns(
        file: File,
        tableName: String,
    ): List<String> =
        openTestReadWriteFileDriver(file).use { driver ->
            driver
                .executeQuery(
                    identifier = null,
                    sql = "PRAGMA table_info($tableName);",
                    mapper = { cursor ->
                        val cols = mutableListOf<String>()
                        while (cursor.next().value) {
                            val name = cursor.getString(1).orEmpty()
                            val type = cursor.getString(2).orEmpty()
                            val notNull = cursor.getLong(3) ?: 0L
                            val defaultVal = cursor.getString(4).orEmpty()
                            cols.add("$name:$type:$notNull:$defaultVal")
                        }
                        QueryResult.Value(cols)
                    },
                    parameters = 0,
                ).value
        }
}

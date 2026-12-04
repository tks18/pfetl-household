package io.github.tks18.pfetl.household.infrastructure.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.infrastructure.database.household.generated.HouseholdDatabase
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.system.measureTimeMillis
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class AndroidDeviceTwoDatabaseGateTest {
    private lateinit var context: Context
    private lateinit var driverFactory: AndroidDatabaseDriverFactory

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        context.deleteDatabase(DatabaseFileNames.HOUSEHOLD_DB)
        context.deleteDatabase(DatabaseFileNames.EVIDENCE_DB)
        driverFactory = AndroidDatabaseDriverFactory(context)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(DatabaseFileNames.HOUSEHOLD_DB)
        context.deleteDatabase(DatabaseFileNames.EVIDENCE_DB)
    }

    @Test
    fun androidCreatesTwoSeparatePhysicalDatabasesWithForeignKeysAndTransactions() {
        val householdDriver =
            assertIs<AppResult.Success<SqlDriver>>(
                driverFactory.openReadWriteDriver(DatabaseKind.HOUSEHOLD),
            ).value
        val evidenceDriver =
            assertIs<AppResult.Success<SqlDriver>>(
                driverFactory.openReadWriteDriver(DatabaseKind.EVIDENCE),
            ).value

        HouseholdWriteProbeStore(householdDriver).use { householdStore ->
            val pragmas = assertIs<AppResult.Success<DatabasePragmaState>>(householdStore.inspectPragmas()).value
            assertTrue(pragmas.foreignKeysEnabled)
            val schemaVersion =
                assertIs<AppResult.Success<Long>>(
                    householdStore.schemaVersion(),
                ).value
            assertEquals(HouseholdDatabase.Schema.version, schemaVersion)

            assertIs<AppResult.Success<Unit>>(
                householdStore.runDualWriteTransaction(
                    first = HouseholdProbeRecord("android-tx-1", "committed-1", "note-1"),
                    second = HouseholdProbeRecord("android-tx-2", "committed-2", "note-2"),
                    failBetweenWrites = false,
                ),
            )
            assertEquals(2L, assertIs<AppResult.Success<Long>>(householdStore.countProbes()).value)

            assertIs<AppResult.Failure>(
                householdStore.runDualWriteTransaction(
                    first = HouseholdProbeRecord("android-rb-1", "rolled-back"),
                    second = HouseholdProbeRecord("android-rb-2", "rolled-back"),
                    failBetweenWrites = true,
                ),
            )
            val rolledBack =
                assertIs<AppResult.Success<HouseholdProbeRecord?>>(
                    householdStore.readProbe("android-rb-1"),
                ).value
            assertNull(rolledBack)
            assertEquals(2L, assertIs<AppResult.Success<Long>>(householdStore.countProbes()).value)

            // Prove FK enforcement on live AndroidSqliteDriver
            householdDriver.execute(null, "CREATE TABLE fk_parent(id TEXT NOT NULL PRIMARY KEY);", 0)
            householdDriver.execute(
                null,
                "CREATE TABLE fk_child(id TEXT NOT NULL PRIMARY KEY, " +
                    "parent_id TEXT NOT NULL REFERENCES fk_parent(id) ON DELETE RESTRICT);",
                0,
            )
            householdDriver.execute(null, "INSERT INTO fk_parent(id) VALUES ('p1');", 0)
            householdDriver.execute(null, "INSERT INTO fk_child(id, parent_id) VALUES ('c1', 'p1');", 0)
            assertFailsWith<SQLiteException> {
                householdDriver.execute(null, "INSERT INTO fk_child(id, parent_id) VALUES ('c2', 'missing');", 0)
            }
            assertFailsWith<SQLiteException> {
                householdDriver.execute(null, "DELETE FROM fk_parent WHERE id = 'p1';", 0)
            }
            householdDriver.execute(null, "DROP TABLE fk_child;", 0)
            householdDriver.execute(null, "DROP TABLE fk_parent;", 0)
        }

        EvidenceWriteProbeStore(evidenceDriver).use { evidenceStore ->
            val pragmas = assertIs<AppResult.Success<DatabasePragmaState>>(evidenceStore.inspectPragmas()).value
            assertTrue(pragmas.foreignKeysEnabled)
        }

        val householdPath = context.getDatabasePath(DatabaseFileNames.HOUSEHOLD_DB)
        val evidencePath = context.getDatabasePath(DatabaseFileNames.EVIDENCE_DB)
        assertTrue(householdPath.exists(), "Expected physical household.db file.")
        assertTrue(evidencePath.exists(), "Expected physical household_evidence.db file.")
        assertTrue(householdPath.absolutePath != evidencePath.absolutePath)
    }

    @Test
    fun androidMigratesExistingV1DatabasesToLatestPreservingData() {
        val householdFile = context.getDatabasePath(DatabaseFileNames.HOUSEHOLD_DB)
        householdFile.parentFile?.mkdirs()

        SQLiteDatabase.openOrCreateDatabase(householdFile, null).use { rawDb ->
            rawDb.execSQL(
                "CREATE TABLE household_platform_probe(probe_id TEXT NOT NULL PRIMARY KEY, text_value TEXT NOT NULL);",
            )
            rawDb.execSQL(
                "INSERT INTO household_platform_probe(probe_id, text_value) VALUES ('android-v1', 'v1-text');",
            )
            rawDb.version = 1
        }

        val upgradedHouseholdDriver =
            assertIs<AppResult.Success<SqlDriver>>(
                driverFactory.openReadWriteDriver(DatabaseKind.HOUSEHOLD),
            ).value
        HouseholdWriteProbeStore(upgradedHouseholdDriver).use { store ->
            assertEquals(2L, assertIs<AppResult.Success<Long>>(store.schemaVersion()).value)
            val row = assertIs<AppResult.Success<HouseholdProbeRecord?>>(store.readProbe("android-v1")).value
            assertEquals(
                HouseholdProbeRecord(probeId = "android-v1", textValue = "v1-text", probeNote = ""),
                row,
            )
        }

        val evidenceFile = context.getDatabasePath(DatabaseFileNames.EVIDENCE_DB)
        val seededBytes = byteArrayOf(0x00, 0x2A, 0x7F, -1, 0x00)
        SQLiteDatabase.openOrCreateDatabase(evidenceFile, null).use { rawDb ->
            rawDb.execSQL(
                "CREATE TABLE evidence_platform_probe(probe_id TEXT NOT NULL PRIMARY KEY, payload BLOB NOT NULL);",
            )
            rawDb.execSQL(
                "INSERT INTO evidence_platform_probe(probe_id, payload) VALUES (?, ?);",
                arrayOf<Any>("android-ev-v1", seededBytes),
            )
            rawDb.version = 1
        }

        val upgradedEvidenceDriver =
            assertIs<AppResult.Success<SqlDriver>>(
                driverFactory.openReadWriteDriver(DatabaseKind.EVIDENCE),
            ).value
        EvidenceWriteProbeStore(upgradedEvidenceDriver).use { store ->
            assertEquals(2L, assertIs<AppResult.Success<Long>>(store.schemaVersion()).value)
            val row =
                requireNotNull(
                    assertIs<AppResult.Success<EvidenceProbeRecord?>>(store.readProbe("android-ev-v1")).value,
                )
            assertContentEquals(seededBytes, row.payload)
            assertEquals(0L, row.byteSize)
        }
    }

    @Test
    fun androidEvidenceDatabaseRoundTrips1Kb1MbAndObserves10MbBlobBehavior() {
        val evidenceDriver =
            assertIs<AppResult.Success<SqlDriver>>(
                driverFactory.openReadWriteDriver(DatabaseKind.EVIDENCE),
            ).value

        EvidenceWriteProbeStore(evidenceDriver).use { store ->
            // 1KB and 1MB must round-trip byte-for-byte with identical SHA-256
            listOf(1024, 1024 * 1024).forEach { size ->
                val bytes =
                    ByteArray(size) { idx ->
                        if (idx % 19 == 0) 0 else ((idx * 17 + 3) and 0xFF).toByte()
                    }
                val expectedHash = sha256Hex(bytes)
                assertIs<AppResult.Success<Unit>>(
                    store.upsertProbe(EvidenceProbeRecord("android-$size", bytes)),
                )
                val read =
                    requireNotNull(
                        assertIs<AppResult.Success<EvidenceProbeRecord?>>(store.readProbe("android-$size")).value,
                    )
                assertContentEquals(bytes, read.payload)
                assertEquals(expectedHash, sha256Hex(read.payload))
            }

            // 10MB representative payload: measure write and test single-row CursorWindow read behavior
            val tenMbSize = 10 * 1024 * 1024
            val tenMbBytes =
                ByteArray(tenMbSize) { idx ->
                    if (idx % 23 == 0) 0 else ((idx * 29 + 11) and 0xFF).toByte()
                }
            val expectedTenMbHash = sha256Hex(tenMbBytes)

            val insertMs =
                measureTimeMillis {
                    assertIs<AppResult.Success<Unit>>(
                        store.upsertProbe(EvidenceProbeRecord("android-10mb", tenMbBytes)),
                    )
                }

            var readMs = 0L
            val readResult: AppResult<EvidenceProbeRecord?>
            readMs =
                measureTimeMillis {
                    readResult = store.readProbe("android-10mb")
                }

            when (readResult) {
                is AppResult.Success -> {
                    val loaded = requireNotNull(readResult.value)
                    assertEquals(tenMbSize, loaded.payload.size)
                    assertEquals(expectedTenMbHash, sha256Hex(loaded.payload))
                    Log.i(
                        "Phase015Gate",
                        "Android 10MB single-row BLOB round-trip succeeded (insert=${insertMs}ms, read=${readMs}ms).",
                    )
                }
                is AppResult.Failure -> {
                    val error = assertIs<AppError.StorageFailure>(readResult.error)
                    val msg = error.message
                    assertTrue(
                        msg.contains("CursorWindow", ignoreCase = true) ||
                            msg.contains("Row too big", ignoreCase = true) ||
                            msg.contains("SQLiteBlobTooBigException", ignoreCase = true),
                        "Unexpected 10MB BLOB read failure: $msg",
                    )
                    // Verify SQLite stored the exact 10MB row length even when CursorWindow caps reads
                    val storedLength =
                        evidenceDriver
                            .executeQuery(
                                identifier = null,
                                sql =
                                    "SELECT length(payload) FROM evidence_platform_probe " +
                                        "WHERE probe_id = 'android-10mb';",
                                mapper = { cursor ->
                                    val hasRow = cursor.next()
                                    QueryResult.Value(if (hasRow.value) cursor.getLong(0) ?: 0L else 0L)
                                },
                                parameters = 0,
                            ).value
                    assertEquals(tenMbSize.toLong(), storedLength)
                    Log.i(
                        "Phase015Gate",
                        "Android 10MB BLOB stored (${insertMs}ms, length=$storedLength); " +
                            "CursorWindow rejected read as expected ($msg), confirming Phase 119 chunking.",
                    )
                }
            }
        }
    }
}

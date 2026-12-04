package io.github.tks18.pfetl.household.infrastructure.database

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlSchema
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.infrastructure.database.evidence.generated.EvidenceDatabase
import io.github.tks18.pfetl.household.infrastructure.database.household.generated.HouseholdDatabase
import kotlin.coroutines.cancellation.CancellationException

/**
 * Opens existing SQLite database files strictly in read-only mode (Windows/JVM companion seam).
 */
interface HouseholdReadOnlyDriverFactory {
    fun openReadOnlyDriver(
        kind: DatabaseKind,
        databasePath: String,
    ): AppResult<SqlDriver>
}

/**
 * Opens app-private SQLite database files in read/write mode (authoritative Android seam).
 * Never exposed to the read-only Windows companion composition root.
 */
interface HouseholdReadWriteDriverFactory {
    fun databaseFilePath(kind: DatabaseKind): String

    fun openReadWriteDriver(kind: DatabaseKind): AppResult<SqlDriver>
}

internal fun schemaFor(kind: DatabaseKind): SqlSchema<QueryResult.Value<Unit>> =
    when (kind) {
        DatabaseKind.HOUSEHOLD -> HouseholdDatabase.Schema
        DatabaseKind.EVIDENCE -> EvidenceDatabase.Schema
    }

internal expect fun sha256Hex(bytes: ByteArray): String

internal fun queryPragmaBoolean(
    driver: SqlDriver,
    pragmaName: String,
): Boolean = queryPragmaLong(driver, pragmaName) == 1L

internal fun queryPragmaLong(
    driver: SqlDriver,
    pragmaName: String,
): Long =
    driver
        .executeQuery(
            identifier = null,
            sql = "PRAGMA $pragmaName;",
            mapper = { cursor ->
                val hasRow = cursor.next()
                val value = if (hasRow.value) cursor.getLong(0) ?: 0L else 0L
                QueryResult.Value(value)
            },
            parameters = 0,
        ).value

internal fun readPragmaState(driver: SqlDriver): DatabasePragmaState =
    DatabasePragmaState(
        foreignKeysEnabled = queryPragmaBoolean(driver, "foreign_keys"),
        queryOnlyEnabled = queryPragmaBoolean(driver, "query_only"),
    )

internal inline fun <T> runDatabaseCall(
    operation: String,
    block: () -> T,
): AppResult<T> =
    try {
        AppResult.Success(block())
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (throwable: Throwable) {
        val message = throwable.message.orEmpty()
        if (
            message.contains("READONLY", ignoreCase = true) ||
            message.contains("read-only", ignoreCase = true) ||
            message.contains("readonly", ignoreCase = true)
        ) {
            AppResult.Failure(
                AppError.ReadOnlyViolation(
                    message =
                        "Database rejected write during '$operation': read-only mode enforced ($message).",
                ),
            )
        } else {
            AppResult.Failure(
                AppError.StorageFailure(
                    operation = operation,
                    message = message.ifBlank { "Database operation '$operation' failed." },
                ),
            )
        }
    }

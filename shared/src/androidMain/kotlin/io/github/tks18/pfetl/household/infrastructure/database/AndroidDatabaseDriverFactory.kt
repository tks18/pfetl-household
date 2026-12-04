package io.github.tks18.pfetl.household.infrastructure.database

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlSchema
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import java.security.MessageDigest

internal actual fun sha256Hex(bytes: ByteArray): String =
    MessageDigest
        .getInstance("SHA-256")
        .digest(bytes)
        .joinToString(separator = "") { byte ->
            val hex = (byte.toInt() and 0xFF).toString(16)
            if (hex.length == 1) "0$hex" else hex
        }

/**
 * Android read/write SQLite driver factory creating app-private `household.db`
 * and `household_evidence.db` files with foreign-key constraints enabled on every connection.
 */
class AndroidDatabaseDriverFactory(
    context: Context,
) : HouseholdReadWriteDriverFactory {
    private val appContext: Context = context.applicationContext

    override fun databaseFilePath(kind: DatabaseKind): String = appContext.getDatabasePath(kind.fileName).absolutePath

    override fun openReadWriteDriver(kind: DatabaseKind): AppResult<SqlDriver> {
        val dbFile = appContext.getDatabasePath(kind.fileName)
        val result =
            runDatabaseCall("android.openReadWriteDriver(${kind.fileName})") {
                dbFile.parentFile?.mkdirs()
                val schema = schemaFor(kind)
                val driver =
                    AndroidSqliteDriver(
                        schema = schema,
                        context = appContext,
                        name = kind.fileName,
                        callback = ForeignKeyEnablingCallback(schema),
                    )
                if (!queryPragmaBoolean(driver, "foreign_keys")) {
                    driver.close()
                    throw IllegalStateException(
                        "Android SQLite driver opened '${kind.fileName}' without foreign_keys=ON.",
                    )
                }
                driver
            }
        return when (result) {
            is AppResult.Success -> result
            is AppResult.Failure ->
                if (result.error is AppError.StorageFailure) {
                    result
                } else {
                    AppResult.Failure(
                        AppError.StorageFailure(
                            operation = "android.openReadWriteDriver",
                            message = result.error.message,
                        ),
                    )
                }
        }
    }

    private class ForeignKeyEnablingCallback(
        schema: SqlSchema<QueryResult.Value<Unit>>,
    ) : AndroidSqliteDriver.Callback(schema) {
        override fun onConfigure(db: SupportSQLiteDatabase) {
            super.onConfigure(db)
            db.setForeignKeyConstraintsEnabled(true)
        }

        override fun onOpen(db: SupportSQLiteDatabase) {
            super.onOpen(db)
            db.setForeignKeyConstraintsEnabled(true)
        }
    }
}

package io.github.tks18.pfetl.household.infrastructure.database

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.asJdbcDriver
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import java.io.File
import java.io.PrintWriter
import java.security.MessageDigest
import java.sql.Connection
import java.sql.DriverManager
import java.sql.SQLFeatureNotSupportedException
import java.util.Properties
import java.util.logging.Logger
import javax.sql.DataSource

internal actual fun sha256Hex(bytes: ByteArray): String =
    MessageDigest
        .getInstance("SHA-256")
        .digest(bytes)
        .joinToString(separator = "") { byte ->
            val hex = (byte.toInt() and 0xFF).toString(16)
            if (hex.length == 1) "0$hex" else hex
        }

/**
 * Windows/JVM read-only SQLite driver factory.
 * Opens existing staged SQLite files with SQLite `SQLITE_OPEN_READONLY` (`open_mode = 1`)
 * and enforces `PRAGMA query_only = ON` and `PRAGMA foreign_keys = ON` on every connection.
 */
class JvmReadOnlyDatabaseDriverFactory : HouseholdReadOnlyDriverFactory {
    override fun openReadOnlyDriver(
        kind: DatabaseKind,
        databasePath: String,
    ): AppResult<SqlDriver> {
        if (databasePath.isBlank()) {
            return AppResult.Failure(
                AppError.StorageFailure(
                    operation = "jvm.openReadOnlyDriver",
                    message = "Database path must not be blank.",
                ),
            )
        }

        val targetFile = File(databasePath)
        if (!targetFile.exists() || !targetFile.isFile) {
            return AppResult.Failure(
                AppError.StorageFailure(
                    operation = "jvm.openReadOnlyDriver",
                    message = "Staged database file does not exist for ${kind.fileName}.",
                ),
            )
        }

        return runDatabaseCall("jvm.openReadOnlyDriver(${kind.fileName})") {
            val properties =
                Properties().apply {
                    setProperty("open_mode", SQLITE_OPEN_READONLY_MODE)
                    setProperty("foreign_keys", "true")
                }
            val dataSource =
                ReadOnlySqliteDataSource(
                    url = "jdbc:sqlite:${targetFile.absolutePath}",
                    properties = properties,
                )
            val driver = dataSource.asJdbcDriver()
            try {
                val pragmas = readPragmaState(driver)
                check(pragmas.queryOnlyEnabled) {
                    "Expected PRAGMA query_only=ON for read-only JVM driver."
                }
                check(pragmas.foreignKeysEnabled) {
                    "Expected PRAGMA foreign_keys=ON for read-only JVM driver."
                }
                driver
            } catch (throwable: Throwable) {
                driver.close()
                throw throwable
            }
        }
    }

    private class ReadOnlySqliteDataSource(
        private val url: String,
        private val properties: Properties,
    ) : DataSource {
        private var logWriter: PrintWriter? = null
        private var loginTimeoutSeconds: Int = 0

        override fun getConnection(): Connection {
            val connection = DriverManager.getConnection(url, properties)
            try {
                connection.createStatement().use { statement ->
                    statement.execute("PRAGMA query_only = ON;")
                    statement.execute("PRAGMA foreign_keys = ON;")
                }
                return connection
            } catch (throwable: Throwable) {
                connection.close()
                throw throwable
            }
        }

        override fun getConnection(
            username: String?,
            password: String?,
        ): Connection = getConnection()

        override fun getLogWriter(): PrintWriter? = logWriter

        override fun setLogWriter(out: PrintWriter?) {
            logWriter = out
        }

        override fun setLoginTimeout(seconds: Int) {
            loginTimeoutSeconds = seconds
        }

        override fun getLoginTimeout(): Int = loginTimeoutSeconds

        override fun getParentLogger(): Logger = throw SQLFeatureNotSupportedException("Not supported.")

        override fun <T> unwrap(iface: Class<T>): T {
            if (iface.isInstance(this)) {
                return iface.cast(this)
            }
            throw SQLFeatureNotSupportedException("Cannot unwrap to ${iface.name}")
        }

        override fun isWrapperFor(iface: Class<*>): Boolean = iface.isInstance(this)
    }

    private companion object {
        // org.sqlite.SQLiteOpenMode.READONLY.flag (SQLITE_OPEN_READONLY = 0x00000001)
        const val SQLITE_OPEN_READONLY_MODE: String = "1"
    }
}

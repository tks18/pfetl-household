package io.github.tks18.pfetl.household.android.debug

import android.content.Context
import android.content.ContextWrapper
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import io.github.tks18.pfetl.household.android.BuildConfig
import io.github.tks18.pfetl.household.android.di.AndroidAppGraph
import io.github.tks18.pfetl.household.infrastructure.database.DatabaseKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

internal class DemoLedger(
    base: Context,
    private val directory: File = File(base.noBackupFilesDir, "pfetl-demo"),
) {
    private val context = DemoDatabaseContext(base.applicationContext, directory)
    private val readyFile = File(directory, "fixtures-ready")

    fun createGraph(): AndroidAppGraph =
        AndroidAppGraph.create(
            versionName = BuildConfig.VERSION_NAME,
            applicationContext = context,
        )

    suspend fun prepare(reset: Boolean = false) {
        withContext(Dispatchers.IO) {
            preparationLock.withLock {
                if (reset || !readyFile.isFile) {
                    // The ledger can open only after the complete seed has been published.
                    // A process death before then leaves a disposable, incomplete database.
                    check(!readyFile.exists() || readyFile.delete()) { "Unable to clear demo readiness." }
                    for (kind in DatabaseKind.entries) {
                        val path = context.getDatabasePath(kind.fileName)
                        context.deleteDatabase(kind.fileName)
                        check(!path.exists()) { "Unable to remove demo database ${kind.name}." }
                    }
                    check(directory.isDirectory || directory.mkdirs()) { "Unable to create demo storage." }
                    seedDemoFixtures(createGraph())
                    check(readyFile.createNewFile()) { "Unable to publish demo readiness." }
                }
            }
        }
    }

    private companion object {
        val preparationLock = Mutex()
    }
}

private class DemoDatabaseContext(
    base: Context,
    private val directory: File,
) : ContextWrapper(base) {
    override fun getApplicationContext(): Context = this

    override fun getDatabasePath(name: String): File {
        require(DatabaseKind.entries.any { it.fileName == name })
        return File(directory, name)
    }

    override fun openOrCreateDatabase(
        name: String,
        mode: Int,
        factory: SQLiteDatabase.CursorFactory?,
    ): SQLiteDatabase = super.openOrCreateDatabase(getDatabasePath(name).absolutePath, mode, factory)

    override fun openOrCreateDatabase(
        name: String,
        mode: Int,
        factory: SQLiteDatabase.CursorFactory?,
        errorHandler: DatabaseErrorHandler?,
    ): SQLiteDatabase = super.openOrCreateDatabase(getDatabasePath(name).absolutePath, mode, factory, errorHandler)

    override fun deleteDatabase(name: String): Boolean = super.deleteDatabase(getDatabasePath(name).absolutePath)
}

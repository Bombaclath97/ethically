package org.chifinanzi.shared.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readString
import kotlinx.io.writeString
import org.chifinanzi.core.AppDatabase
import org.chifinanzi.shared.resources.Res
import org.jetbrains.compose.resources.ExperimentalResourceApi

/** Example queries shown on the home screen: they work with the database and with the samples. */
val EXAMPLES = listOf("Nutella", "Booking.com", "Shell")

private const val RESOURCE = "files/${AppDatabase.FILE_NAME}"
private const val VERSION_RESOURCE = "$RESOURCE.version"

/**
 * The database bundled with the app, copied into [dir] (SQLite cannot open it inside the package) the
 * first time and whenever the app ships a newer one. Falls back to [SampleVerdicts] when the app was
 * built without it (`importer app-db` not run) or it cannot be opened.
 */
@OptIn(ExperimentalResourceApi::class)
suspend fun openBundledDatabase(dir: String): VerdictRepository =
    withContext(Dispatchers.IO) {
        val bundledVersion =
            runCatching { Res.readBytes(VERSION_RESOURCE).decodeToString().trim() }.getOrNull()
                ?: return@withContext SampleVerdicts
        val db = Path(dir, AppDatabase.FILE_NAME)
        val stamp = Path(dir, "${AppDatabase.FILE_NAME}.version")
        val installed =
            if (SystemFileSystem.exists(stamp)) {
                SystemFileSystem.source(stamp).buffered().use { it.readString().trim() }
            } else {
                null
            }
        if (installed != bundledVersion || !SystemFileSystem.exists(db)) {
            val tmp = Path(dir, "${AppDatabase.FILE_NAME}.tmp")
            SystemFileSystem.sink(tmp).buffered().use { it.write(Res.readBytes(RESOURCE)) }
            SystemFileSystem.atomicMove(tmp, db)
            SystemFileSystem.sink(stamp).buffered().use { it.writeString(bundledVersion) }
        }
        runCatching { DatabaseVerdictRepository(platformSqliteDriver().open(db.toString())) }
            .getOrElse { SampleVerdicts }
    }

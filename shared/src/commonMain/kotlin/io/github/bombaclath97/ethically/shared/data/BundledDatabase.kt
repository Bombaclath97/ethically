// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.shared.data

import io.github.bombaclath97.ethically.core.AppDatabase
import io.github.bombaclath97.ethically.shared.resources.Res
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readString
import kotlinx.io.writeString
import org.jetbrains.compose.resources.ExperimentalResourceApi

private const val RESOURCE = "files/${AppDatabase.FILE_NAME}"
private const val VERSION_RESOURCE = "$RESOURCE.version"

/**
 * One copy at a time: a recreated activity (rotation, theme or language change) can call
 * [openBundledDatabase] again while the first copy is still running, and both would move the same temp file.
 */
private val installing = Mutex()

/**
 * The database bundled with the app, copied into [dir] (SQLite cannot open it inside the package) the
 * first time and whenever the app ships a newer one. Falls back to [SampleVerdicts] when the app was
 * built without it (`importer app-db` not run) or it cannot be opened.
 */
suspend fun openBundledDatabase(dir: String): VerdictRepository =
    withContext(Dispatchers.IO) {
        installing.withLock { install(dir) }
    }

@OptIn(ExperimentalResourceApi::class)
private suspend fun install(dir: String): VerdictRepository {
    val bundledVersion =
        runCatching { Res.readBytes(VERSION_RESOURCE).decodeToString().trim() }.getOrNull()
            ?: return SampleVerdicts
    removeLegacyCopy(dir)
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
    return runCatching { DatabaseVerdictRepository(platformSqliteDriver().open(db.toString())) }
        .getOrElse { SampleVerdicts }
}

/** Before the rename the database was installed as "chifinanzi.db": 20 MB nobody reads any more. */
private fun removeLegacyCopy(dir: String) {
    listOf("chifinanzi.db", "chifinanzi.db.version", "chifinanzi.db.tmp")
        .map { Path(dir, it) }
        .filter { SystemFileSystem.exists(it) }
        .forEach { runCatching { SystemFileSystem.delete(it) } }
}

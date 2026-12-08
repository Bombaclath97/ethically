// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.shared.profile

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readString
import kotlinx.io.writeString

/**
 * Keeps the [UserProfile] in a small text file in [dir] (the app's private files, as for the database):
 * on the device only. One criterion id per line: turned off, or `+id` for an opt-in criterion turned on;
 * `#` lines are comments: a plain format that
 * needs no serialization library and stays readable. Reads and writes run off the main thread.
 */
class ProfileStore(
    private val dir: String,
) {
    private val file = Path(dir, FILE_NAME)
    private val lock = Mutex()

    /** Whether a profile was ever saved: false on the first launch, before the welcome screens. */
    suspend fun exists(): Boolean = withContext(Dispatchers.IO) { SystemFileSystem.exists(file) }

    /** The saved profile; the default (every criterion on) when none was saved or it cannot be read. */
    suspend fun load(): UserProfile =
        lock.withLock {
            withContext(Dispatchers.IO) {
                runCatching {
                    if (!SystemFileSystem.exists(file)) return@runCatching UserProfile()
                    val text = SystemFileSystem.source(file).buffered().use { it.readString() }
                    val ids =
                        text
                            .lineSequence()
                            .map { it.trim() }
                            .filter { it.isNotEmpty() && !it.startsWith("#") }
                    val (on, off) = ids.partition { it.startsWith("+") }
                    UserProfile(disabled = off.toSet(), optedIn = on.map { it.removePrefix("+") }.toSet())
                }.getOrElse { UserProfile() }
            }
        }

    /**
     * Saves [profile], replacing the previous one atomically. Saves run one at a time, in call order, and
     * finish even if the caller goes away (e.g. the screen is closed right after a change).
     */
    suspend fun save(profile: UserProfile) =
        lock.withLock {
            withContext(Dispatchers.IO + NonCancellable) {
                val tmp = Path(dir, "$FILE_NAME.tmp")
                SystemFileSystem.sink(tmp).buffered().use { out ->
                    out.writeString(HEADER)
                    profile.disabled.sorted().forEach { out.writeString(it + "\n") }
                    profile.optedIn.sorted().forEach { out.writeString("+$it\n") }
                }
                SystemFileSystem.atomicMove(tmp, file)
            }
        }

    companion object {
        const val FILE_NAME = "profile.txt"
        private const val HEADER =
            "# Ethic Ally: criteria turned off, one id per line; +id: opt-in turned on.\n" +
                "# Stays on this device.\n"
    }
}

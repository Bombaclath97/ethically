// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.shared

import io.github.bombaclath97.ethically.shared.profile.ProfileStore
import io.github.bombaclath97.ethically.shared.profile.UserProfile
import kotlinx.coroutines.test.runTest
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemTemporaryDirectory
import kotlinx.io.writeString
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ProfileStoreTest {
    private val dir = Path(SystemTemporaryDirectory, "ethically-profile-${Random.nextLong().toULong()}")
    private val file = Path(dir, ProfileStore.FILE_NAME)

    init {
        SystemFileSystem.createDirectories(dir)
    }

    @AfterTest
    fun cleanup() {
        SystemFileSystem.list(dir).forEach { SystemFileSystem.delete(it) }
        SystemFileSystem.delete(dir)
    }

    @Test
    fun `everything is on until the user chooses`() =
        runTest {
            assertEquals(UserProfile(), ProfileStore(dir.toString()).load())
        }

    @Test
    fun `the first launch is the one before anything was saved`() =
        runTest {
            val store = ProfileStore(dir.toString())
            assertFalse(store.exists())
            store.save(UserProfile())
            assertTrue(store.exists())
        }

    @Test
    fun `saved choices come back`() =
        runTest {
            val profile = UserProfile(setOf("weapons", "palm-oil"), optedIn = setOf("vegan"))
            ProfileStore(dir.toString()).save(profile)
            assertEquals(profile, ProfileStore(dir.toString()).load())
            ProfileStore(dir.toString()).save(UserProfile())
            assertEquals(UserProfile(), ProfileStore(dir.toString()).load())
        }

    @Test
    fun `comments and blank lines are ignored`() =
        runTest {
            SystemFileSystem.sink(file).buffered().use { it.writeString("# a comment\n\n weapons \r\nfossil-fuels") }
            assertEquals(UserProfile(setOf("weapons", "fossil-fuels")), ProfileStore(dir.toString()).load())
        }
}

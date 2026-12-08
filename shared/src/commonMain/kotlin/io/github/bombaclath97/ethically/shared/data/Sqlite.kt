// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.shared.data

import androidx.sqlite.SQLiteDriver

/** The SQLite driver of the platform: the system's own on Android and iOS, a bundled one on the JVM. */
expect fun platformSqliteDriver(): SQLiteDriver

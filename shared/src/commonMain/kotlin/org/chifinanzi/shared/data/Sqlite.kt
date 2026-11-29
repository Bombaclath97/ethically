package org.chifinanzi.shared.data

import androidx.sqlite.SQLiteDriver

/** The SQLite driver of the platform: the system's own on Android and iOS, a bundled one on the JVM. */
expect fun platformSqliteDriver(): SQLiteDriver

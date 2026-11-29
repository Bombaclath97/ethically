package org.chifinanzi.shared.data

import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver

actual fun platformSqliteDriver(): SQLiteDriver = BundledSQLiteDriver()

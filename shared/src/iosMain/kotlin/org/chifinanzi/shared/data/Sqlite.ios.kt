package org.chifinanzi.shared.data

import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.NativeSQLiteDriver

actual fun platformSqliteDriver(): SQLiteDriver = NativeSQLiteDriver()

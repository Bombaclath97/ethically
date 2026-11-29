package org.chifinanzi.shared.data

import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.AndroidSQLiteDriver

actual fun platformSqliteDriver(): SQLiteDriver = AndroidSQLiteDriver()

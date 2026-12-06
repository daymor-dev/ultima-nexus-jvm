/*
 * Copyright (C) 2025 daymor.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.daymor.ultimanexus.kmp.store.sqldelight

import app.cash.sqldelight.db.SqlDriver

/**
 * Opens the store database on a driver, creating its schema first.
 *
 * Exists so the schema step cannot be forgotten. Because the queries are generated as suspending, creating the schema
 * returns a value that does nothing until it is awaited — and dropping it compiles cleanly, then fails at the first
 * query with "no such table", nowhere near the line at fault. Every consumer would meet that once; this makes it
 * unreachable.
 *
 * Which driver to pass is the platform's decision: a JVM desktop opens a JDBC driver, Android its own, iOS the native
 * one. That choice is exactly what the neutral store contract keeps out of generated code.
 *
 * ```kotlin
 * val database = openStoreDatabase(JdbcSqliteDriver("jdbc:sqlite:app.db"))
 * val store = SqlDelightEntityStore(database, "Company", CompanyResponse.serializer()) { it.id.orEmpty() }
 * ```
 *
 * @param driver the platform's SQLite driver.
 * @return the database handle, with its schema in place.
 */
public suspend fun openStoreDatabase(driver: SqlDriver): StoreHandle {

    StoreDatabase.Schema.create(driver).await()

    return StoreHandle(StoreDatabase(driver)).also { it.moveLegacyPendingWrites() }
}

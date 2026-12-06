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

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.coroutines.asFlow
import dev.daymor.ultimanexus.kmp.store.LinkStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/**
 * A [LinkStore] that keeps its links in SQLite through SQLDelight.
 *
 * The durable peer of the in-memory link store: the tag chips and tag filters of a screen reopened after the
 * application was killed, with no connection, still show what they showed before.
 *
 * ```kotlin
 * val links = SqlDelightLinkStore(database, entity = "Track")
 * ```
 *
 * @param database the SQLDelight database holding the links.
 * @param entity names the rows whose relationships this store owns, so one database serves many.
 */
public class SqlDelightLinkStore(private val database: StoreHandle, private val entity: String) : LinkStore {

    private val queries
        get() = database.queries

    // Read off the collector's context and de-duplicated for the reasons the row store's observers are.
    override fun observeAll(relation: String): Flow<Map<String, Set<String>>> =
        queries
            .selectLinks(entity, relation, ::pairOf)
            .asFlow()
            .map { query -> grouped(query.awaitAsList()) }
            .flowOn(Dispatchers.Default)
            .distinctUntilChanged()

    override suspend fun all(relation: String): Map<String, Set<String>> =
        grouped(queries.selectLinks(entity, relation, ::pairOf).awaitAsList())

    override suspend fun add(relation: String, owner: String, target: String) {
        queries.insertLink(entity, relation, owner, target)
    }

    override suspend fun remove(relation: String, owner: String, target: String) {
        queries.deleteLink(entity, relation, owner, target)
    }

    // The delete and the inserts commit together, so a reader never sees the relationship empty
    // between two answers and a process death between the statements cannot empty a durable store.
    override suspend fun replaceAll(relation: String, links: Map<String, Set<String>>) {
        database.inTransaction {
            queries.deleteRelationLinks(entity, relation)
            for ((owner, targets) in links) {
                for (target in targets) {
                    queries.insertLink(entity, relation, owner, target)
                }
            }
        }
    }

    override suspend fun clear() {
        queries.deleteEntityLinks(entity)
    }

    private fun pairOf(owner: String, target: String): Pair<String, String> = owner to target

    private fun grouped(pairs: List<Pair<String, String>>): Map<String, Set<String>> {
        val links = LinkedHashMap<String, MutableSet<String>>()
        for ((owner, target) in pairs) {
            links.getOrPut(owner) { LinkedHashSet() }.add(target)
        }
        return links
    }
}

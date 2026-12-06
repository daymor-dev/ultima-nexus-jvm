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

package dev.daymor.ultimanexus.kmp.store

import dev.daymor.ultimanexus.kmp.client.KmpJson
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * The local record of the links between one entity's rows and the rows they relate to.
 *
 * The row store holds rows and not the relationships between them, so a tag on a track, a track on a playlist or a
 * filter by tag could not be read without a connection. A link store holds what the server last said about each
 * relationship — owner by owner, each with the identities of its targets — and [PendingLinks] lays the queued links and
 * unlinks over it, so a link made offline reads back at once and is replaced by the server's answer on the next pull.
 *
 * Like the row store it is generic over the entity: a relationship is a name, an owner's identity and a target's
 * identity, so one implementation serves every entity and every relationship.
 *
 * ```kotlin
 * val links: LinkStore = InMemoryLinkStore()
 *
 * links.replaceAll("tags", mapOf("track-1" to setOf("jazz", "live")))
 * ```
 */
public interface LinkStore {

    /**
     * Observes a relationship's links.
     *
     * @param relation the relationship's name, as the queued links carry it.
     * @return each owner's targets, re-emitted whenever the relationship's links change.
     */
    public fun observeAll(relation: String): Flow<Map<String, Set<String>>>

    /**
     * Reads a relationship's links.
     *
     * @param relation the relationship's name.
     * @return each owner's targets.
     */
    public suspend fun all(relation: String): Map<String, Set<String>>

    /**
     * Records one link the server accepted.
     *
     * @param relation the relationship's name.
     * @param owner the identity of the row that owns the relationship.
     * @param target the identity of the row linked.
     */
    public suspend fun add(relation: String, owner: String, target: String)

    /**
     * Forgets one link the server removed.
     *
     * @param relation the relationship's name.
     * @param owner the identity of the row that owns the relationship.
     * @param target the identity of the row unlinked.
     */
    public suspend fun remove(relation: String, owner: String, target: String)

    /**
     * Replaces a relationship's links with what the server returned.
     *
     * Replaced as a whole so a link someone else removed disappears, in one step so a reader never sees the
     * relationship half way between two answers.
     *
     * @param relation the relationship's name.
     * @param links each owner's targets.
     */
    public suspend fun replaceAll(relation: String, links: Map<String, Set<String>>)

    /** Removes every link of every relationship. */
    public suspend fun clear()
}

/**
 * Reads a relationship's links for many owners in one step.
 *
 * Given to a generated repository when the server can answer a relationship for all rows at once; without it the
 * repository asks the client for each row's links in turn, which costs one request per row on every pull.
 *
 * ```kotlin
 * val pull: LinkPull = { relation, owners -> api.linksOf(relation, owners) }
 * ```
 */
public typealias LinkPull = suspend (relation: String, owners: List<String>) -> Map<String, Set<String>>

/**
 * A [LinkStore] holding its links in memory; the default for the same reason as the other in-memory stores, and not
 * durable across restarts.
 *
 * ```kotlin
 * val links = InMemoryLinkStore()
 * ```
 */
public class InMemoryLinkStore : LinkStore {

    private val relations = MutableStateFlow<Map<String, Map<String, Set<String>>>>(emptyMap())

    override fun observeAll(relation: String): Flow<Map<String, Set<String>>> = relations.map { it[relation].orEmpty() }

    override suspend fun all(relation: String): Map<String, Set<String>> = relations.value[relation].orEmpty()

    override suspend fun add(relation: String, owner: String, target: String) {
        change(relation) { links -> links + (owner to (links[owner].orEmpty() + target)) }
    }

    override suspend fun remove(relation: String, owner: String, target: String) {
        change(relation) { links ->
            val remaining = links[owner].orEmpty() - target
            if (remaining.isEmpty()) links - owner else links + (owner to remaining)
        }
    }

    override suspend fun replaceAll(relation: String, links: Map<String, Set<String>>) {
        change(relation) { links.filterValues { it.isNotEmpty() } }
    }

    override suspend fun clear() {
        relations.value = emptyMap()
    }

    private fun change(relation: String, transform: (Map<String, Set<String>>) -> Map<String, Set<String>>) {
        relations.update { held -> held + (relation to transform(held[relation].orEmpty())) }
    }
}

/**
 * Lays the queued links and unlinks over a relationship's stored links.
 *
 * The same reasoning as [PendingOverlay]: nothing is written to the store for a change that may still be refused, so a
 * change that leaves the queue leaves the view in the same moment. Both ends are read through [resolve], because a
 * queued link names a row by the identity the caller held when it was queued, and the server may have given that row
 * another since.
 *
 * ```kotlin
 * val visible = PendingLinks.overlay(stored, "tags", queue.pending()) { ids.resolveId(it) }
 * ```
 */
public object PendingLinks {

    /**
     * A relationship's links as the user left them.
     *
     * @param stored each owner's stored targets.
     * @param relation the relationship's name; changes to other relationships are ignored.
     * @param pending the queued changes, oldest first.
     * @param resolve turns a queued identity into the one the stored links use.
     * @return each owner's targets, owners without any left out.
     */
    public fun overlay(
        stored: Map<String, Set<String>>,
        relation: String,
        pending: List<PendingWrite>,
        resolve: (String) -> String = { it },
    ): Map<String, Set<String>> {
        val links =
            pending
                .filter { it.kind == PendingWriteKind.LINK || it.kind == PendingWriteKind.UNLINK }
                .map { it.kind to KmpJson.decodeFromString<LinkBody>(it.body.orEmpty()) }
                .filter { (_, link) -> link.relation == relation }

        if (links.isEmpty()) {
            return stored
        }
        val visible = LinkedHashMap<String, Set<String>>(stored)

        for ((kind, link) in links) {
            val owner = resolve(link.owner)
            val target = resolve(link.target)

            if (kind == PendingWriteKind.LINK) {
                visible[owner] = visible[owner].orEmpty() + target
            } else {
                val remaining = visible[owner].orEmpty() - target
                if (remaining.isEmpty()) visible.remove(owner) else visible[owner] = remaining
            }
        }
        return visible
    }
}

/**
 * The targets linked to one owner.
 *
 * @param owner the identity of the row that owns the relationship.
 * @return its targets, empty when it has none.
 */
public fun Map<String, Set<String>>.targetsOf(owner: String): Set<String> = this[owner].orEmpty()

/**
 * The owners linked to one target: the rows a filter by that target keeps.
 *
 * @param target the identity of the row linked.
 * @return the owners, in the order the links were stored.
 */
public fun Map<String, Set<String>>.ownersOf(target: String): Set<String> = filterValues { target in it }.keys

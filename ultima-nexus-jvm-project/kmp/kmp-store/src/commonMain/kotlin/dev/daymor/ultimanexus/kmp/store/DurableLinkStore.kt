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

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.SetSerializer
import kotlinx.serialization.builtins.serializer

/**
 * A [LinkStore] that survives a restart, on any engine behind a [DurableSnapshotStore].
 *
 * The browser counterpart of the SQLDelight link store: the links each relationship holds, as the server last said
 * them, in one snapshot per entity rewritten whole on every change. An owner with no links is not kept, so reading back
 * what was written is the same as [InMemoryLinkStore].
 *
 * ```kotlin
 * val links = DurableLinkStore(IndexedDbSnapshotStore("my-app"), "Track")
 * ```
 *
 * @param snapshots where the links are kept.
 * @param entity the entity that owns the relationships.
 */
public class DurableLinkStore(snapshots: DurableSnapshotStore, entity: String) : LinkStore {

    private val held =
        DurableState(
            snapshots,
            "links:$entity",
            MapSerializer(String.serializer(), MapSerializer(String.serializer(), SetSerializer(String.serializer()))),
            emptyMap(),
        )

    override fun observeAll(relation: String): Flow<Map<String, Set<String>>> =
        held.observe().map { it[relation].orEmpty() }

    override suspend fun all(relation: String): Map<String, Set<String>> = held.current()[relation].orEmpty()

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
        held.update { emptyMap() }
    }

    private suspend fun change(relation: String, transform: (Map<String, Set<String>>) -> Map<String, Set<String>>) {
        held.update { relations ->
            val changed = transform(relations[relation].orEmpty())
            if (changed.isEmpty()) relations - relation else relations + (relation to changed)
        }
    }
}

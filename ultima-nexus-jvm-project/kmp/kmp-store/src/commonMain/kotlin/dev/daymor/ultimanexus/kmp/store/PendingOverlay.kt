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

/**
 * Lays the queued changes over the rows the store holds, so a screen sees its own writes before the server has.
 *
 * The store holds what the server last said; the queue holds what the user did since. Showing only the store makes a
 * playlist created in a tunnel invisible until the next successful sync, and writing the queued change into the store
 * instead would have to be undone when the server refuses it, replaced when the server answers, and re-applied when a
 * pull overwrites it. The overlay avoids all three by never storing anything: it is computed from the store and the
 * queue every time either changes, so a change that leaves the queue — accepted, discarded or coalesced away — is gone
 * from the view in the same moment, and a refused change that stays queued stays visible until the user discards it.
 *
 * What a queued change does to a row is entity specific (the queue holds a request body and the store holds a
 * response), so the entity supplies [applyWrite]; the order, the identities and the removal are the overlay's.
 *
 * ```kotlin
 * val overlay = PendingOverlay<CompanyResponse>({ it.id.orEmpty() }) { write, current -> optimistic(write, current) }
 *
 * val visible = overlay.overlay(store.findAll(), queue.pending())
 * ```
 *
 * @param T the stored row type.
 * @property identity reads the identity a row is keyed by; must match the store's.
 * @property applyWrite the row a queued create or update leads to: given the change and the row it applies to (`null`
 *   for a create), it answers the row to show, or `null` when the change has no row form and stays invisible.
 */
public class PendingOverlay<T>(
    private val identity: (T) -> String,
    private val applyWrite: (write: PendingWrite, current: T?) -> T?,
) {

    /**
     * The rows as the user left them: the stored rows, then each queued create, with queued updates applied and queued
     * deletes removed.
     *
     * A queued create appears after the stored rows, in the order it was made. A create whose identity the server has
     * already answered ([resolved]) is not shown, because the server's row is in the store or arrives with the next
     * pull. Links are not rows and are ignored.
     *
     * @param rows the stored rows.
     * @param pending the queued changes, oldest first.
     * @param resolved the local identities the server has answered.
     * @return the rows to show.
     */
    public fun overlay(rows: List<T>, pending: List<PendingWrite>, resolved: Set<String> = emptySet()): List<T> {
        if (pending.isEmpty()) {
            return rows
        }
        val visible = LinkedHashMap<String, T>()
        rows.forEach { visible[identity(it)] = it }

        for (write in pending) {
            when (write.kind) {
                PendingWriteKind.SAVE ->
                    if (write.id !in resolved && write.id !in visible) {
                        applyWrite(write, null)?.let { visible[write.id] = it }
                    }
                PendingWriteKind.UPDATE ->
                    visible[write.id]?.let { current -> applyWrite(write, current)?.let { visible[write.id] = it } }
                PendingWriteKind.DELETE -> visible.remove(write.id)
                PendingWriteKind.LINK,
                PendingWriteKind.UNLINK -> Unit
            }
        }
        return visible.values.toList()
    }

    /**
     * One row as the user left it.
     *
     * @param id the identity asked for.
     * @param row the stored row with that identity, if any.
     * @param pending the queued changes, oldest first; those of other rows are ignored.
     * @param resolved the local identities the server has answered.
     * @return the row to show, or `null` when there is none or a delete is queued for it.
     */
    public fun overlayOne(id: String, row: T?, pending: List<PendingWrite>, resolved: Set<String> = emptySet()): T? =
        overlay(listOfNotNull(row), pending.filter { it.id == id }, resolved).firstOrNull()
}

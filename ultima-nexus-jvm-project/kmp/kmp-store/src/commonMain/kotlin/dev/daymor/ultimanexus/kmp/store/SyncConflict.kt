/*
 * Copyright (C) 2026 daymor.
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
 * A queued change the server refused because the row changed underneath it.
 *
 * The rule is *the server's version wins, and the device is told*. When two devices edit one row offline, the second to
 * sync sends a version the row no longer has; the server answers `412 Precondition Failed` (or `409 Conflict`). The
 * engine drops that change from the queue, so it is never retried into an endless refusal, keeps the server's row in
 * the store, and records the loss here. The user's work is not discarded silently: [rejectedBody] is exactly what they
 * wrote, so the screen can show the server's row beside it and offer to apply it again over the newer version.
 *
 * ```kotlin
 * repository.conflicts.collect { lost ->
 *     lost.forEach { conflict ->
 *         showBanner("${conflict.id} was changed elsewhere", onKeepMine = { repository.reapply(conflict) })
 *     }
 * }
 * ```
 *
 * @param T the stored row type.
 * @property entity the entity the refused change belonged to.
 * @property id the identity of the row.
 * @property kind what the refused change did: [PendingWriteKind.UPDATE] or [PendingWriteKind.DELETE].
 * @property rejectedBody the encoded request body the user's change carried, or `null` for a delete.
 * @property serverRow the row as the server holds it, or `null` until a pull brought it in (or when the row is gone).
 * @property baseVersion the version the refused change was based on.
 */
public data class SyncConflict<out T>(
    val entity: String,
    val id: String,
    val kind: PendingWriteKind,
    val rejectedBody: String?,
    val serverRow: T? = null,
    val baseVersion: String? = null,
)

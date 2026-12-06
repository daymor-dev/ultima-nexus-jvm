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
 * A queued change the server will never accept as it stands, dropped from the queue and reported instead of retried.
 *
 * Today the one reason is [SyncRejectionReason.KEY_REUSED]: the server had already seen the change's `Idempotency-Key`
 * with a different request body (`422`, problem code `idempotency_key_reused`). Sending it again cannot succeed — the
 * IETF draft requires the client to correct the request, and a corrected write is a new write with a new key — so the
 * engine does not count attempts against it, it removes it from the queue and keeps what the user wrote here, exactly
 * as a [SyncConflict] does for a version conflict. The screen offers to queue it again (a fresh key) or to give it up.
 *
 * ```kotlin
 * repository.rejections.collect { dropped ->
 *     dropped.forEach { showBanner("${it.id} was not saved", onRetry = { repository.retryRejected(it) }) }
 * }
 * ```
 *
 * @property entity the entity the dropped change belonged to.
 * @property id the identity of the row.
 * @property kind what the dropped change did.
 * @property rejectedBody the encoded request body the change carried, or `null` for a delete.
 * @property reason why the change was dropped.
 * @property baseVersion the version the change was based on.
 */
public data class SyncRejection(
    val entity: String,
    val id: String,
    val kind: PendingWriteKind,
    val rejectedBody: String?,
    val reason: SyncRejectionReason,
    val baseVersion: String? = null,
)

/** Why a queued change was dropped without being retried. */
public enum class SyncRejectionReason {

    /** The change's idempotency key was already used by the server for another request body. */
    KEY_REUSED
}

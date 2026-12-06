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
import dev.daymor.ultimanexus.kmp.client.newIdempotencyKey
import kotlinx.serialization.Serializable

/**
 * A local change that has not reached the server yet.
 *
 * An offline-capable write is accepted into the local store immediately and recorded here, so the screen advances at
 * once and reaching the server becomes a background concern. This type is what makes the difference between a store
 * that merely caches reads and one an application can be used from with no connection.
 *
 * The body travels as already-encoded text rather than as the typed value, for the same reason
 * [dev.daymor.ultimanexus.kmp.client.KmpClientRequest] does: a queue outlives the call that filled it and must survive
 * being written to disk, and no multiplatform target can rediscover a serializer for an erased type when the entry is
 * read back.
 *
 * ```kotlin
 * val write = PendingWrite(
 *     entity = "Company",
 *     id = company.id,
 *     kind = PendingWriteKind.SAVE,
 *     body = encodedBody(company),
 * )
 * ```
 *
 * @property entity the entity the change belongs to, so one queue can serve many.
 * @property id the identity the change applies to.
 * @property kind what kind of change it is.
 * @property body the encoded request body, or `null` for a delete.
 * @property attempts how many times pushing it has already failed, so a sync can stop retrying a change the server
 *   keeps refusing instead of blocking every change queued behind it.
 * @property baseVersion the version of the row the change was made against, or `null` when none is known. An update or
 *   delete pushes it as `If-Match`, so the server refuses the change when someone else saved the row in the meantime
 *   instead of silently replacing their work. Defaulted so a queue written before this field existed still reads.
 * @property idempotencyKey the random key that names this write on the wire, sent as `Idempotency-Key` on every retry
 *   of it so a server that already ran it answers the stored result instead of running it again. Assigned once when the
 *   queue first accepts the write (see [withIdempotencyKey]), never derived from the write's content and never shared
 *   by another write. `null` only for a write queued before this field existed; the sync engine gives it a key before
 *   it is first sent. Defaulted so a queue written before this field existed still reads.
 * @property dispatched whether the engine has started sending this write at least once. A request that was sent may
 *   have reached the server although no answer came back, so a create that was dispatched is never merged with a later
 *   edit (see [followedBy]): it keeps its body and its key, and the edit is queued after it. Defaulted so a queue
 *   written before this field existed still reads.
 */
@Serializable
public data class PendingWrite(
    val entity: String,
    val id: String,
    val kind: PendingWriteKind,
    val body: String? = null,
    val attempts: Int = 0,
    val baseVersion: String? = null,
    val idempotencyKey: String? = null,
    val dispatched: Boolean = false,
)

/**
 * Gives a write the key that names it on the wire, unless it already has one.
 *
 * Every [PendingWriteQueue] calls this when it accepts a write, so the key is minted exactly once, at enqueue, and
 * travels with the write through every retry and every restart.
 *
 * @return this write when it has a key, else a copy carrying a fresh random one.
 */
public fun PendingWrite.withIdempotencyKey(): PendingWrite =
    if (idempotencyKey != null) this else copy(idempotencyKey = newIdempotencyKey())

/**
 * Works out what a queue holds for a row once a second change to it arrives.
 *
 * The one rule every [PendingWriteQueue] implementation shares, kept in one place so they cannot drift. A row has at
 * most one queued change, so the two are merged into the single change that reaches the same end state:
 * - a create followed by an edit is still a create, carrying the edit's body: the server has never seen the row, so
 *   sending an update for it would address something that does not exist;
 * - a create followed by a delete is nothing at all: the server never hears of the row;
 * - anything else is replaced by the newer change, which keeps the version the first change was based on, because the
 *   row has not been pulled since and that is still what the server is expected to hold.
 *
 * The merged change keeps the first change's [PendingWrite.idempotencyKey] when it asks the server for exactly what the
 * first one did (same kind, same body): it is the same write, so a retry stays recognisable. When the merge changes
 * what is asked, the newer change's key is used, because a server refuses one key reused for another body.
 *
 * @param next the change being queued for the same row.
 * @return the change to hold, or `null` when the two cancel out and nothing should stay queued.
 */
public fun PendingWrite.coalescedWith(next: PendingWrite): PendingWrite? {
    val merged =
        when {
            kind == PendingWriteKind.SAVE && next.kind == PendingWriteKind.UPDATE ->
                copy(body = next.body, attempts = 0, idempotencyKey = next.idempotencyKey)
            kind == PendingWriteKind.SAVE && next.kind == PendingWriteKind.DELETE -> return null
            kind == PendingWriteKind.SAVE -> next
            else -> next.copy(baseVersion = baseVersion ?: next.baseVersion)
        }
    val sameRequest = merged.kind == kind && merged.body == body

    return if (sameRequest) {
        merged.copy(idempotencyKey = idempotencyKey ?: merged.idempotencyKey, dispatched = dispatched)
    } else {
        merged
    }
}

/**
 * What a queue holds for a row once [next] is queued behind this change, which is the row's last queued change.
 *
 * [coalescedWith] decides the ordinary merge. One case is not merged: a create that was already dispatched. The server
 * may have run it although the answer never came back, so folding a later edit into it would change the body under the
 * key that request carried (the server refuses that) or, with a fresh key, risk creating the row twice. The create
 * stays exactly as it was and the change follows it as a write of its own, which the engine sends after the create with
 * the identity the server gave the row. A create that was never sent has nothing to protect and merges as usual.
 *
 * @param next the change being queued for the same row.
 * @return the changes that replace this one, in queue order: this change and [next] when the create must stay as it
 *   was, the merged change otherwise, or nothing when the two cancel out.
 */
public fun PendingWrite.followedBy(next: PendingWrite): List<PendingWrite> =
    if (dispatched && kind == PendingWriteKind.SAVE) listOf(this, next) else listOfNotNull(coalescedWith(next))

/**
 * Whether this queued change is the one [target] names.
 *
 * A change is named by its key, which is unique per write; a target without a key (a caller that never read the change
 * back from the queue) names the row's changes instead. Matching on the key is what keeps a change edited while it was
 * being sent from being removed with the old one when that send completes.
 *
 * @param target the change a queue operation was asked about.
 * @return whether this is it.
 */
public fun PendingWrite.isNamedBy(target: PendingWrite): Boolean =
    entity == target.entity &&
        id == target.id &&
        (target.idempotencyKey == null || idempotencyKey == target.idempotencyKey)

/**
 * The key of one bulk request that sends several queued creates together.
 *
 * A bulk request is one request on the wire, so it needs one key, and the same key must come back for the same run of
 * writes on a retry while any change in the run (another write joined it, one was edited, one left) must produce
 * another: the server refuses one key used for two different bodies. The key is therefore a fixed 128-bit fold of the
 * members' own random keys, in order. It is not derived from any write's content, and it cannot be guessed without the
 * keys.
 *
 * @param writes the queued creates sent in the request, each already holding its key.
 * @return the request's key, or `null` when a write has no key (nothing is made replay-safe then).
 */
public fun batchIdempotencyKey(writes: List<PendingWrite>): String? {
    val keys = writes.mapNotNull { it.idempotencyKey }
    if (writes.isEmpty() || keys.size != writes.size) {
        return null
    }
    var high = FNV_OFFSET_HIGH
    var low = FNV_OFFSET_LOW
    for (key in keys) {
        for (char in key) {
            high = (high xor char.code.toLong()) * FNV_PRIME
            low = (low xor (char.code.toLong() + 1)) * FNV_PRIME
        }
        high = (high xor SEPARATOR) * FNV_PRIME
        low = (low xor SEPARATOR) * FNV_PRIME
    }
    return "batch-" +
        high.toULong().toString(HEX_RADIX).padStart(HEX_WIDTH, '0') +
        low.toULong().toString(HEX_RADIX).padStart(HEX_WIDTH, '0')
}

private const val FNV_OFFSET_HIGH: Long = -3750763034362895579L
private const val FNV_OFFSET_LOW: Long = 6035183912746213157L
private const val FNV_PRIME: Long = 1099511628211L
private const val SEPARATOR: Long = 0x1F
private const val HEX_RADIX: Int = 16
private const val HEX_WIDTH: Int = 16

/**
 * What a queued change does when it reaches the server.
 *
 * ```kotlin
 * when (write.kind) {
 *     PendingWriteKind.SAVE -> client.save(decoded)
 *     PendingWriteKind.UPDATE -> client.updateById(write.id, decoded)
 *     PendingWriteKind.DELETE -> client.deleteById(write.id)
 *     PendingWriteKind.LINK -> client.linkTags(link.owner, link.target)
 *     PendingWriteKind.UNLINK -> client.unlinkTags(link.owner, link.target)
 * }
 * ```
 */
@Serializable
public enum class PendingWriteKind {

    /** Creates the row. */
    SAVE,

    /** Replaces an existing row. */
    UPDATE,

    /** Removes the row. */
    DELETE,

    /** Adds a row to a to-many relationship of another row; the change is a [LinkBody]. */
    LINK,

    /** Removes a row from a to-many relationship of another row; the change is a [LinkBody]. */
    UNLINK,
}

/**
 * The body of a [PendingWriteKind.LINK] or [PendingWriteKind.UNLINK] change: which relationship of which row gains or
 * loses which target.
 *
 * It is the queued body, encoded like any other, so [rewrite] turns a local identity on either side into the server's
 * once the create it waits for has been pushed, and defers the change while that create is still queued.
 *
 * @property relation the relationship, as the generated client names it (`tags` for `linkTags`).
 * @property owner the row that owns the relationship.
 * @property target the row that is linked or unlinked.
 */
@Serializable public data class LinkBody(val relation: String, val owner: String, val target: String)

/**
 * Builds the queued change for linking or unlinking one pair.
 *
 * A link is not a change to a row, so it cannot be queued under the owner's identity: a row has at most one queued
 * change and the owner usually has several links. Its queue identity names the whole pair instead, so linking the same
 * pair twice is one change, and linking then unlinking it leaves the later intent, which is the one the user ended on.
 * Whether the pair was linked before is unknown here, so the two never cancel each other out.
 *
 * ```kotlin
 * queue.enqueue(linkWrite("Track", PendingWriteKind.LINK, "tags", trackId, tagId))
 * ```
 *
 * @param entity the entity that owns the relationship.
 * @param kind [PendingWriteKind.LINK] or [PendingWriteKind.UNLINK].
 * @param relation the relationship name.
 * @param owner the owning row's identity, local or the server's.
 * @param target the linked row's identity, local or the server's.
 * @return the change to enqueue.
 */
public fun linkWrite(
    entity: String,
    kind: PendingWriteKind,
    relation: String,
    owner: String,
    target: String,
): PendingWrite {
    require(kind == PendingWriteKind.LINK || kind == PendingWriteKind.UNLINK) {
        "A link change is a LINK or an UNLINK, not $kind"
    }
    return PendingWrite(
        entity = entity,
        id = "link:$relation:$owner:$target",
        kind = kind,
        body = KmpJson.encodeToString(LinkBody(relation, owner, target)),
    )
}

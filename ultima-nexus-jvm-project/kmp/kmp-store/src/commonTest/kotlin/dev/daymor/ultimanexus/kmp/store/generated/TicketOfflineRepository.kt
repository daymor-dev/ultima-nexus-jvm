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

package dev.daymor.ultimanexus.kmp.store.generated

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import dev.daymor.ultimanexus.kmp.client.KmpClientException
import dev.daymor.ultimanexus.kmp.client.KmpJson
import dev.daymor.ultimanexus.kmp.store.DEFAULT_SYNC_MAX_ATTEMPTS
import dev.daymor.ultimanexus.kmp.store.EntityStore
import dev.daymor.ultimanexus.kmp.store.InMemoryEntityStore
import dev.daymor.ultimanexus.kmp.store.InMemoryLocalIdMap
import dev.daymor.ultimanexus.kmp.store.InMemoryPendingWriteQueue
import dev.daymor.ultimanexus.kmp.store.LocalIdMap
import dev.daymor.ultimanexus.kmp.store.PendingOverlay
import dev.daymor.ultimanexus.kmp.store.PendingWrite
import dev.daymor.ultimanexus.kmp.store.PendingWriteKind
import dev.daymor.ultimanexus.kmp.store.PendingWriteQueue
import dev.daymor.ultimanexus.kmp.store.ProgressivePull
import dev.daymor.ultimanexus.kmp.store.SyncConflict
import dev.daymor.ultimanexus.kmp.store.SyncEngine
import dev.daymor.ultimanexus.kmp.store.SyncInterruption
import dev.daymor.ultimanexus.kmp.store.SyncProgress
import dev.daymor.ultimanexus.kmp.store.SyncRejection
import dev.daymor.ultimanexus.kmp.store.SyncState
import dev.daymor.ultimanexus.kmp.store.newLocalId
import dev.daymor.ultimanexus.kmp.store.resolveId
import dev.daymor.ultimanexus.kmp.store.rewrite
import dev.daymor.ultimanexus.kmp.store.targetOf
import dev.daymor.ultimanexus.kmp.store.BatchOutcome
import dev.daymor.ultimanexus.kmp.store.DEFAULT_SYNC_BATCH_SIZE
import dev.daymor.ultimanexus.kmp.store.SyncDeferred
import dev.daymor.ultimanexus.kmp.store.batchIdempotencyKey
import dev.daymor.ultimanexus.kmp.store.toBatchOutcomes
import dev.daymor.ultimanexus.kmp.store.InMemoryLinkStore
import dev.daymor.ultimanexus.kmp.store.LinkBody
import dev.daymor.ultimanexus.kmp.store.LinkPull
import dev.daymor.ultimanexus.kmp.store.LinkStore
import dev.daymor.ultimanexus.kmp.store.PendingLinks
import dev.daymor.ultimanexus.kmp.store.linkWrite
import dev.daymor.ultimanexus.kmp.store.ownersOf
import dev.daymor.ultimanexus.kmp.store.resolver
import dev.daymor.ultimanexus.kmp.store.targetsOf
import dev.daymor.ultimanexus.kmp.client.KmpReference

/**
 * Offline-capable repository for `Ticket`.
 *
 * Do not edit; regenerated on every build.
 */
public class TicketOfflineRepository(
    private val client: TicketClient,
    private val store: EntityStore<TicketResponse> = InMemoryEntityStore { it.id.orEmpty() },
    private val queue: PendingWriteQueue = InMemoryPendingWriteQueue(),
    private val progressive: Boolean = false,
    private val ids: LocalIdMap = InMemoryLocalIdMap(),
    private val versionOf: (TicketResponse) -> String? = { it.version?.toString() },
    private val maxAttempts: Int = DEFAULT_SYNC_MAX_ATTEMPTS,
    private val links: LinkStore = InMemoryLinkStore(),
    private val linkPull: LinkPull? = null,
    private val batchSize: Int = DEFAULT_SYNC_BATCH_SIZE,
) {

    private val engine = SyncEngine(
        store = store,
        queue = queue,
        push = ::push,
        pull = ::pull,
        progressive = if (progressive) ProgressivePull({ it.id.orEmpty() }, ::pullPages) else null,
        versionOf = versionOf,
        maxAttempts = maxAttempts,
        afterPull = ::pullLinks,
        pushBatch = ::pushBatch,
        batchSize = batchSize,
    )

    private val overlay = PendingOverlay<TicketResponse>({ it.id.orEmpty() }, ::optimistic)

    /**
     * How many rows a progressive pull has stored so far; stays idle unless the repository was built with
     * `progressive = true`.
     */
    public val progress: StateFlow<SyncProgress> = engine.progress

    /**
     * The changes the server refused because the row was changed elsewhere first. The server's version won
     * and is in the store; each conflict carries what the user wrote so it can be offered again with
     * `reapply`, or given up with `dismissConflict`.
     */
    public val conflicts: StateFlow<List<SyncConflict<TicketResponse>>> = engine.conflicts

    // What the user sees is the store with the queue laid over it: a row created offline is a row at
    // once, an edit shows over the stored row, and a deleted row stays hidden until the server agrees.
    // Nothing is written to the store for a change the server may still refuse, so a change that leaves
    // the queue, sent or discarded, leaves the view in the same emission, and the server's row replaces
    // the local one.
    public fun observeAll(): Flow<List<TicketResponse>> =
        combine(store.observeAll(), queue.observePending()) { rows, pending ->
            overlay.overlay(rows, pending, resolvedIds())
        }

    public fun observeById(id: String): Flow<TicketResponse?> =
        combine(store.observeById(id), queue.observePending()) { row, pending ->
            overlay.overlayOne(id, row, pending, resolvedIds())
        }

    public fun observePendingCount(): Flow<Int> = queue.observePendingCount()

    // The identities of the rows with a create or an edit that has not reached the server yet, so a
    // screen can mark them; and, of those, the ones the server refused until the retry ceiling.
    public fun observeUnsyncedIds(): Flow<Set<String>> =
        queue.observePending().map { pending -> pending.filter { it.isRowWrite() }.map { it.id }.toSet() }

    public fun observeRefusedIds(): Flow<Set<String>> =
        queue.observePending().map { pending ->
            pending.filter { it.isRowWrite() && it.attempts >= maxAttempts }.map { it.id }.toSet()
        }

    public suspend fun findAll(): List<TicketResponse> =
        overlay.overlay(store.findAll(), queue.pending(), resolvedIds())

    public suspend fun findById(id: String): TicketResponse? =
        overlay.overlayOne(id, store.findById(id), queue.pending(), resolvedIds())

    // Queued, not applied locally. The request and the stored row are different types —
    // the server owns fields the request cannot carry, an assigned id among them — so
    // writing the request into the store would invent a row that does not exist yet.
    // The change is durable the moment it is queued, and the next pull brings back the
    // row the server actually made.
    //
    // The identity the create is queued under is returned, so a later write can name the
    // row before the server has seen it: the id map turns it into the server's identity
    // when that later write is pushed.
    public suspend fun save(value: TicketRequest, id: String = newLocalId()): String {
        ids.expect(id)
        queue.enqueue(
            PendingWrite(
                entity = "Ticket",
                id = id,
                kind = PendingWriteKind.SAVE,
                body = KmpJson.encodeToString(value),
            ),
        )
        return id
    }

    // The server's identity for a row created here, or the given one when it needs no
    // translation; a screen holding the identity save returned asks this after a sync.
    public suspend fun resolveId(id: String): String = ids.resolveId(id)

    // Keep mine: queue the refused change again over the server's newer version.
    public suspend fun reapply(conflict: SyncConflict<TicketResponse>) {
        engine.reapply(conflict)
    }

    // Keep theirs: forget the refused change; the server's row stays.
    public fun dismissConflict(conflict: SyncConflict<TicketResponse>) {
        engine.dismissConflict(conflict)
    }

    // A change the server will never accept as it stands (its idempotency key was already used for
    // another body) is dropped from the queue and reported here instead of retried; the user's work is
    // in the rejection, to queue again under a new key or to give up.
    public val rejections: StateFlow<List<SyncRejection>> = engine.rejections

    public suspend fun retryRejected(rejection: SyncRejection) {
        engine.retryRejected(rejection)
    }

    public fun dismissRejection(rejection: SyncRejection) {
        engine.dismissRejection(rejection)
    }

    // Queued rather than applied for the same reason a create is: the request cannot say
    // what the whole row will become, and the next pull brings back what the server made
    // of it.
    //
    // The change records the version the row had when it was edited, so the push can ask the
    // server to refuse it if someone else saved the row first. An edit of a row created on
    // this device is addressed by the identity the server gave it once there is one.
    public suspend fun update(value: TicketRequest, id: String, baseVersion: String? = null) {
        val target = ids.resolveId(id)
        queue.enqueue(
            PendingWrite(
                entity = "Ticket",
                id = target,
                kind = PendingWriteKind.UPDATE,
                body = KmpJson.encodeToString(value),
                baseVersion = baseVersion ?: store.findById(target)?.let(versionOf),
            ),
        )
    }

    // A delete is applied locally at once, because unlike a create it needs nothing from
    // the server to be shown: the row is already there, and hiding it immediately is what
    // the user asked for.
    public suspend fun delete(id: String, baseVersion: String? = null) {
        val target = ids.resolveId(id)
        val version = baseVersion ?: store.findById(target)?.let(versionOf)
        store.removeById(target)
        queue.enqueue(
            PendingWrite(
                entity = "Ticket",
                id = target,
                kind = PendingWriteKind.DELETE,
                baseVersion = version,
            ),
        )
    }

    // A link is queued like any other change and sent in order, after the creates ahead of it.
    // Both ends are named by the identity the caller holds, local or the server's, and are translated
    // when the change is pushed, so a row created here can be linked before the server has seen it.
    // A link is not a change to a row, so it never merges with the row's own queued change.
    public suspend fun linkLabels(id: String, targetId: String) {
        queue.enqueue(
            linkWrite(
                "Ticket", PendingWriteKind.LINK, "labels", ids.resolveId(id), ids.resolveId(targetId),
            ),
        )
    }

    public suspend fun unlinkLabels(id: String, targetId: String) {
        queue.enqueue(
            linkWrite(
                "Ticket", PendingWriteKind.UNLINK, "labels", ids.resolveId(id), ids.resolveId(targetId),
            ),
        )
    }

    // Read from the device: the links the server last said, with the queued links and unlinks laid
    // over them, so a link made offline reads back at once. Each owner maps to the identities of its
    // targets, and a link enters the stored links as it leaves the queue, so a reader never sees it twice.
    public fun observeAllLinkedLabels(): Flow<Map<String, Set<String>>> =
        combine(links.observeAll("labels"), queue.observePending()) { stored, pending ->
            PendingLinks.overlay(stored, "labels", pending, ids.resolver())
        }

    public suspend fun allLinkedLabels(): Map<String, Set<String>> =
        PendingLinks.overlay(links.all("labels"), "labels", queue.pending(), ids.resolver())

    public fun observeLinkedLabels(id: String): Flow<Set<String>> =
        observeAllLinkedLabels().map { all -> all.targetsOf(ids.resolveId(id)) }

    public suspend fun linkedLabels(id: String): Set<String> =
        allLinkedLabels().targetsOf(ids.resolveId(id))

    public fun observeRowsLinkedToLabels(targetId: String): Flow<List<TicketResponse>> =
        combine(observeAll(), observeAllLinkedLabels()) { rows, all ->
            val owners = all.ownersOf(ids.resolveId(targetId))
            rows.filter { it.id.orEmpty() in owners }
        }

    public suspend fun findRowsLinkedToLabels(targetId: String): List<TicketResponse> {
        val owners = allLinkedLabels().ownersOf(ids.resolveId(targetId))
        return findAll().filter { it.id.orEmpty() in owners }
    }

    public suspend fun sync(): SyncState = engine.sync()

    // Both halves, because either alone leaves the device holding someone's data: dropping
    // only the rows still leaks their queued edits, and dropping only the queue would push
    // them under whoever signs in next. Sign-out and account-switch are the callers.
    public suspend fun forgetLocalData() {
        queue.clear()
        store.clear()
        ids.clear()
        links.clear()
        engine.clearConflicts()
    }

    // Resolving a change the server kept refusing is the user's decision, so both outcomes
    // are exposed rather than decided here: discarding gives that work up, retrying is for
    // a refusal whose cause has since been fixed.
    public suspend fun discardStuck() {
        engine.discardStuck()
    }

    public suspend fun retryStuck() {
        engine.retryStuck()
    }

    private fun PendingWrite.isRowWrite(): Boolean =
        kind == PendingWriteKind.SAVE || kind == PendingWriteKind.UPDATE

    private suspend fun resolvedIds(): Set<String> = ids.entries().filterValues { it != null }.keys

    // The queued body is the request and the store holds the response, so the change is laid over
    // the row through JSON: every field the request carries lands on the field of the same name, with
    // nothing mapped by hand per entity. A field left at its default is not in the body and keeps the
    // row's value. A response that requires a field the request does not carry cannot be built, and
    // the change then has no row form: it stays queued and invisible until the server answers.
    private fun optimistic(write: PendingWrite, current: TicketResponse?): TicketResponse? {
        try {
            val patch = KmpJson.parseToJsonElement(write.body.orEmpty()).jsonObject
            val base = current?.let { KmpJson.encodeToJsonElement(it).jsonObject } ?: JsonObject(emptyMap())
            val merged = JsonObject(base + patch + ("id" to JsonPrimitive(write.id)))
            return KmpJson.decodeFromJsonElement<TicketResponse>(merged)
        } catch (unreadable: IllegalArgumentException) {
            return null
        }
    }

    // Adapting the transport failure keeps the message the server sent — the part a screen
    // can show — while the cause keeps the stack trace for a log.
    private suspend fun push(write: PendingWrite) {
        try {
            when (write.kind) {
                PendingWriteKind.SAVE -> {
                    val created = client.save(decodeBody(write), idempotencyKey = write.idempotencyKey)
                    created?.id?.let { ids.resolve(write.id, it) }
                    created?.let { store.put(it) }
                }
                PendingWriteKind.UPDATE -> client.updateById(ids.targetOf(write.id), decodeBody(write), ifMatch = write.baseVersion, idempotencyKey = write.idempotencyKey)
                PendingWriteKind.DELETE -> client.deleteById(ids.targetOf(write.id), ifMatch = write.baseVersion, idempotencyKey = write.idempotencyKey)
                PendingWriteKind.LINK, PendingWriteKind.UNLINK -> pushLink(write)
            }
        } catch (failure: KmpClientException) {
            throw SyncInterruption(failure.message, failure)
        }
    }

    // Rewritten first: a body may name a row created on this device, whose local identity the
    // server has never heard of. The rewrite swaps in the identity the server gave it, or
    // defers the write while that create is still waiting in a queue.
    private suspend fun decodeBody(write: PendingWrite): TicketRequest =
        KmpJson.decodeFromString(ids.rewrite(write.body.orEmpty()))

    // The relationship and both ends travel in the body, so the rewrite that serves a create's
    // references turns a local identity into the server's, or defers the change while that
    // create is still queued. A relationship this build does not know is a failure the user can
    // discard, not a change to drop silently.
    private suspend fun pushLink(write: PendingWrite) {
        val link: LinkBody = KmpJson.decodeFromString(ids.rewrite(write.body.orEmpty()))
        val linking = write.kind == PendingWriteKind.LINK
        val key = write.idempotencyKey
        when (link.relation) {
            "labels" ->
                if (linking) {
                    client.linkLabels(link.owner, link.target, idempotencyKey = key)
                    links.add(link.relation, link.owner, link.target)
                } else {
                    client.unlinkLabels(link.owner, link.target, idempotencyKey = key)
                    links.remove(link.relation, link.owner, link.target)
                }
            else -> error("Unknown relationship " + link.relation + " in a queued link")
        }
    }

    // The creates go in one request, each named by the identity it was queued under, so the answer
    // says which server identity belongs to which of them whatever order it reports them in. A
    // create whose body names a row created here and not yet sent stays behind: that row may be
    // earlier in this very batch, and the server cannot translate a local identity. The batch ends
    // before it and the engine sends it with the next one, by when its dependency has an identity.
    private suspend fun pushBatch(writes: List<PendingWrite>): List<BatchOutcome> {
        val sendable = ArrayList<PendingWrite>()
        val bodies = ArrayList<TicketRequest>()
        for (write in writes) {
            try {
                bodies.add(decodeBody(write))
            } catch (deferred: SyncDeferred) {
                break
            }
            sendable.add(write)
        }
        if (sendable.isEmpty()) {
            return emptyList()
        }
        try {
            val key = batchIdempotencyKey(sendable)
            val result = client.saveAll(bodies, sendable.map { it.id }, idempotencyKey = key)
            return result.toBatchOutcomes(sendable) { write, serverId ->
                serverId?.let { ids.resolve(write.id, it) }
            }
        } catch (failure: KmpClientException) {
            throw SyncInterruption(failure.message, failure)
        }
    }

    // The links are read after the rows, because the server answers a relationship one row at a time.
    // A relationship the client cannot read keeps only the links accepted on this device, and `linkPull`
    // replaces the per-row reads with one call when the server offers it. The links are replaced as a
    // whole, so one someone else removed disappears.
    private suspend fun pullLinks() {
        val owners = store.findAll().mapNotNull { it.id }
        for (relation in listOf("labels")) {
            val read = linkPull?.invoke(relation, owners) ?: readLinks(relation, owners) ?: continue
            links.replaceAll(relation, read)
        }
    }

    private suspend fun readLinks(relation: String, owners: List<String>): Map<String, Set<String>>? =
        when (relation) {
            "labels" -> owners.associateWith { owner ->
                readTargets { page -> client.findLabels(owner, page = page, size = PAGE_SIZE) }
            }
            else -> null
        }

    // Paged like the rows, and ended the same way: by a page with nothing new, never by a short page.
    private suspend fun readTargets(read: suspend (page: Int) -> List<KmpReference>): Set<String> {
        val seen = LinkedHashSet<String>()
        var page = FIRST_PAGE
        try {
            while (page <= MAX_PAGES) {
                val fresh = read(page).count { reference -> reference.id?.let { seen.add(it) } == true }
                if (fresh == 0) {
                    return seen
                }
                page++
            }
        } catch (failure: KmpClientException) {
            throw SyncInterruption(failure.message, failure)
        }
        throw SyncInterruption("The server kept returning new links past " + MAX_PAGES + " pages")
    }

    // A server answers one page at a time, so a single call stores only the first page of a
    // longer list and the rest silently never reaches the device. Every page is read: the
    // all-at-once pull collects them before returning, because the engine replaces the store
    // with the result and a pull that stopped half way must fail instead of replacing the rows
    // with a partial list. The progressive pull hands each page over as it arrives instead.
    //
    // The end is an empty page or a page with nothing new, never a short page: a server may
    // cap the size it was asked for, which makes every page look short. A page with nothing
    // new is a server that ignores paging and repeats its first answer.
    //
    // A row the server returned with no id has nothing to be keyed, updated, or deleted
    // by, so it is not a storable row; keying it by an empty string would collapse every
    // such row onto one entry that silently overwrites the others.
    private suspend fun pullPages(emit: suspend (List<TicketResponse>) -> Unit) {
        val seen = HashSet<String>()
        var page = FIRST_PAGE
        try {
            while (page <= MAX_PAGES) {
                val received = client.findAll(page = page, size = PAGE_SIZE)
                val fresh = received.filter { row -> row.id?.let { id -> seen.add(id) } == true }
                if (fresh.isEmpty()) {
                    return
                }
                emit(fresh)
                page++
            }
        } catch (failure: KmpClientException) {
            throw SyncInterruption(failure.message, failure)
        }
        throw SyncInterruption("The server kept returning new rows past " + MAX_PAGES + " pages")
    }

    private suspend fun pull(): List<TicketResponse> {
        val rows = ArrayList<TicketResponse>()
        pullPages { page -> rows.addAll(page) }
        return rows
    }

    private companion object {
        const val FIRST_PAGE = 1
        const val PAGE_SIZE = 500
        const val MAX_PAGES = 1000
    }
}

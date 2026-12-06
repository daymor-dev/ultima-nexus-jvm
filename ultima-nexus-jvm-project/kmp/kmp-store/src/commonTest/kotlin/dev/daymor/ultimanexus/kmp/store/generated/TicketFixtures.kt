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

import dev.daymor.ultimanexus.kmp.client.KmpBulkError
import dev.daymor.ultimanexus.kmp.client.KmpBulkOutcome
import dev.daymor.ultimanexus.kmp.client.KmpBulkResult
import dev.daymor.ultimanexus.kmp.client.KmpClientException
import dev.daymor.ultimanexus.kmp.client.KmpClientTransport
import dev.daymor.ultimanexus.kmp.client.KmpReference
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * The types the checked-in generated repository is typed against.
 *
 * They stand in for the DTOs and the multiplatform client a real build emits beside the repository. Their only job is
 * to give the generated source something to compile and run against, so it is exercised exactly as it would be in a
 * consumer's build rather than only asserted as text.
 *
 * @property id the identifier, as it travels on the wire.
 * @property title the ticket title.
 * @property priority how urgent it is, numerically.
 * @property urgent whether it needs attention now.
 * @property version the row's version, which an update or delete must name to be accepted.
 */
@Serializable
public data class TicketResponse(
    val id: String? = null,
    val title: String? = null,
    val priority: Int? = null,
    val urgent: Boolean? = null,
    val version: Long? = null,
)

/**
 * The request body the generated repository queues and pushes.
 *
 * @property title the ticket title.
 * @property priority how urgent it is, numerically.
 * @property urgent whether it needs attention now.
 * @property parent the ticket this one belongs to, as a relationship travels: a reference carrying its id.
 */
@Serializable
public data class TicketRequest(
    val title: String? = null,
    val priority: Int? = null,
    val urgent: Boolean = false,
    val parent: KmpReference? = null,
)

/**
 * A stand-in for the generated multiplatform client, recording what the repository asked of it and replaying whatever
 * the test set up.
 *
 * @property listed what the next [findAll] returns.
 * @property failure the failure the next call raises, when the test wants one.
 * @property pageCap the most rows one page may hold, however many the caller asked for; mirrors a server's size clamp.
 * @property ignorePaging whether every page answers with the whole list, the way a server that ignores paging does.
 */
public class TicketClient(
    public var listed: List<TicketResponse> = emptyList(),
    public var failure: KmpClientException? = null,
    public var pageCap: Int = Int.MAX_VALUE,
    public var ignorePaging: Boolean = false,
) {

    /** The shape the generated `OfflineData` builds a client in; the stand-in never touches the transport. */
    public constructor(@Suppress("UNUSED_PARAMETER") transport: KmpClientTransport) : this()

    /** What [save] answers for a body; by default a row with a fresh server identity (`server-1`, `server-2`, ...). */
    public var saveAnswer: (TicketRequest) -> TicketResponse? = { body ->
        TicketResponse(id = "server-${saved.size}", title = body.title, version = 0)
    }

    /** Runs at the start of every [updateById] and [deleteById]; lets a test play a server refusing a stale version. */
    public var guardWrite: (id: String, ifMatch: String?) -> Unit = { _, _ -> }

    /** The `If-Match` values [updateById] was called with, in call order. */
    public val updatedIfMatch: MutableList<String?> = mutableListOf()

    /** The `If-Match` values [deleteById] was called with, in call order. */
    public val deletedIfMatch: MutableList<String?> = mutableListOf()

    /** The `Idempotency-Key` of every write call, in call order, as `operation` or `operation:id` and the key sent. */
    public val sentKeys: MutableList<Pair<String, String?>> = mutableListOf()

    /** Every write call as its key and the body it carried, in call order: `save` or `update:id`. */
    public val sentBodies: MutableList<Triple<String, String?, TicketRequest>> = mutableListOf()

    /** The bodies [save] was called with, in call order. */
    public val saved: MutableList<TicketRequest> = mutableListOf()

    /** The identifier-and-body pairs [updateById] was called with, in call order. */
    public val updated: MutableList<Pair<String, TicketRequest>> = mutableListOf()

    /** The identifiers [deleteById] was called with, in call order. */
    public val deleted: MutableList<String> = mutableListOf()

    /** How many times [findAll] was called. */
    public var pulls: Int = 0
        private set

    /** The page numbers [findAll] was asked for, in call order. */
    public val requestedPages: MutableList<Int> = mutableListOf()

    /** Runs at the start of every [findAll], before it answers; lets a test look at the store mid-pull. */
    public var onRequest: suspend () -> Unit = {}

    /** When set, [findAll] raises [failure] from this one-based page on, after serving the earlier ones. */
    public var failFromPage: Int? = null

    /**
     * Returns the requested page of the configured list, or raises the configured failure.
     *
     * @param page the one-based page number.
     * @param size the page size the caller asked for.
     * @return the tickets on that page; empty past the last one.
     */
    public suspend fun findAll(page: Int? = null, size: Int? = null): List<TicketResponse> {
        pulls++
        val number = page ?: 1
        requestedPages.add(number)
        onRequest()
        failure?.let { throw it }
        failFromPage?.let { if (number >= it) throw KmpClientException("page $number failed") }
        if (ignorePaging) {
            return listed
        }
        val effective = minOf(size ?: DEFAULT_PAGE_SIZE, pageCap)
        return listed.drop((number - 1) * effective).take(effective)
    }

    private companion object {
        const val DEFAULT_PAGE_SIZE = 20
    }

    /**
     * Records the submitted body, or raises the configured failure.
     *
     * @param body the submitted request.
     * @param idempotencyKey the key naming this write.
     * @return the created row, as [saveAnswer] makes it.
     */
    public suspend fun save(body: TicketRequest, idempotencyKey: String? = null): TicketResponse? {
        sentKeys.add("save" to idempotencyKey)
        sentBodies.add(Triple("save", idempotencyKey, body))
        failure?.let { throw it }
        saved.add(body)
        return saveAnswer(body)
    }

    /**
     * Records the replacement, or raises the configured failure.
     *
     * @param id the identifier being replaced.
     * @param body the replacement request.
     * @param ifMatch the version the replacement is based on.
     * @param idempotencyKey the key naming this write.
     * @return the body, echoed back.
     */
    public suspend fun updateById(
        id: String,
        body: TicketRequest,
        ifMatch: String? = null,
        idempotencyKey: String? = null,
    ): TicketRequest {
        sentKeys.add("update:$id" to idempotencyKey)
        sentBodies.add(Triple("update:$id", idempotencyKey, body))
        failure?.let { throw it }
        guardWrite(id, ifMatch)
        updated.add(id to body)
        updatedIfMatch.add(ifMatch)
        return body
    }

    /**
     * Records the removal, or raises the configured failure.
     *
     * @param id the identifier being removed.
     * @param ifMatch the version the removal is based on.
     * @param idempotencyKey the key naming this write.
     */
    public suspend fun deleteById(id: String, ifMatch: String? = null, idempotencyKey: String? = null) {
        sentKeys.add("delete:$id" to idempotencyKey)
        failure?.let { throw it }
        guardWrite(id, ifMatch)
        deleted.add(id)
        deletedIfMatch.add(ifMatch)
    }

    /** The bulk requests [saveAll] was called with, in call order: the bodies and the names sent with them. */
    public val bulkRequests: MutableList<Pair<List<TicketRequest>, List<String>?>> = mutableListOf()

    /** Decides whether [saveAll] refuses an item; return the error to refuse it, `null` to accept it. */
    public var refuse: (TicketRequest) -> KmpBulkError? = { null }

    /** Whether [saveAll] reports its outcomes in reverse order, the way a server may. */
    public var reverseOutcomes: Boolean = false

    /** Whether [saveAll] leaves out the names it was sent, the way a server that ignores them would. */
    public var dropClientIds: Boolean = false

    /** The `(owner, target)` pairs [linkLabels] was called with, in call order. */
    public val linked: MutableList<Pair<String, String>> = mutableListOf()

    /** The `(owner, target)` pairs [unlinkLabels] was called with, in call order. */
    public val unlinked: MutableList<Pair<String, String>> = mutableListOf()

    /**
     * Creates every accepted item the way [save] would, and answers one outcome per item.
     *
     * @param items the submitted requests.
     * @param clientIds the caller's names for the items.
     * @param idempotencyKey the key naming this request.
     * @return the per-item answer; an item [refuse] rejects fails and is not stored.
     */
    public suspend fun saveAll(
        items: List<TicketRequest>,
        clientIds: List<String>? = null,
        idempotencyKey: String? = null,
    ): KmpBulkResult {
        sentKeys.add("saveAll" to idempotencyKey)
        failure?.let { throw it }
        bulkRequests.add(items to clientIds)
        val outcomes =
            items.mapIndexed { index, body ->
                val name = if (dropClientIds) null else clientIds?.get(index)
                val error = refuse(body)
                if (error != null) {
                    KmpBulkOutcome(index = index, clientId = name, status = "FAILED", error = error)
                } else {
                    saved.add(body)
                    val row = saveAnswer(body)
                    KmpBulkOutcome(
                        index = index,
                        clientId = name,
                        status = "CREATED",
                        item = row?.id?.let { JsonObject(mapOf("id" to JsonPrimitive(it))) },
                    )
                }
            }
        return KmpBulkResult(
            outcomes = if (reverseOutcomes) outcomes.reversed() else outcomes,
            successCount = outcomes.count { it.succeeded },
            failureCount = outcomes.count { !it.succeeded },
        )
    }

    /**
     * Records the link, or raises the configured failure.
     *
     * @param id the owning row.
     * @param targetId the row being linked.
     * @param idempotencyKey the key naming this write.
     */
    public suspend fun linkLabels(id: String, targetId: String, idempotencyKey: String? = null) {
        sentKeys.add("link:$id" to idempotencyKey)
        failure?.let { throw it }
        linked.add(id to targetId)
    }

    /**
     * Records the removal of the link, or raises the configured failure.
     *
     * @param id the owning row.
     * @param targetId the row being unlinked.
     * @param idempotencyKey the key naming this write.
     */
    public suspend fun unlinkLabels(id: String, targetId: String, idempotencyKey: String? = null) {
        sentKeys.add("unlink:$id" to idempotencyKey)
        failure?.let { throw it }
        unlinked.add(id to targetId)
    }

    /** What [findLabels] answers for an owner: the identities of the labels linked to it, in order. */
    public val labelsOf: MutableMap<String, List<String>> = mutableMapOf()

    /** How many times [findLabels] was called. */
    public var labelReads: Int = 0
        private set

    /**
     * Returns the requested page of the labels linked to an owner, or raises the configured failure.
     *
     * @param id the owning row.
     * @param page the one-based page number.
     * @param size the page size the caller asked for.
     * @return the references to the linked labels on that page; empty past the last one.
     */
    public suspend fun findLabels(id: String, page: Int? = null, size: Int? = null): List<KmpReference> {
        labelReads++
        failure?.let { throw it }
        val effective = minOf(size ?: DEFAULT_PAGE_SIZE, pageCap)
        return labelsOf[id].orEmpty().drop(((page ?: 1) - 1) * effective).take(effective).map { KmpReference(it) }
    }
}

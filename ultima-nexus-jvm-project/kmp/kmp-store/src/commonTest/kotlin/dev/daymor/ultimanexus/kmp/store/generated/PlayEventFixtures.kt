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
import dev.daymor.ultimanexus.kmp.client.KmpFailure
import dev.daymor.ultimanexus.kmp.client.KmpFailureKind
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * The row the server stores for a play event.
 *
 * @property id the identifier, as it travels on the wire.
 */
@Serializable public data class PlayEventResponse(val id: String? = null)

/**
 * The request body the queue-only repository queues and pushes.
 *
 * @property track the track that was played.
 * @property playedAt when it was played, in epoch milliseconds.
 */
@Serializable public data class PlayEventRequest(val track: String? = null, val playedAt: Long? = null)

/**
 * A stand-in for the generated multiplatform client of an append-only entity.
 *
 * @property failure the failure the next call raises, when the test wants one.
 */
public class PlayEventClient(public var failure: KmpClientException? = null) {

    /** The shape the generated `OfflineData` builds a client in; the stand-in never touches the transport. */
    public constructor(@Suppress("UNUSED_PARAMETER") transport: KmpClientTransport) : this()

    /** The bodies [save] and [saveAll] stored, in the order they arrived. */
    public val saved: MutableList<PlayEventRequest> = mutableListOf()

    /** The `Idempotency-Key` of every call, in call order: `save` or `saveAll` and the key sent. */
    public val sentKeys: MutableList<Pair<String, String?>> = mutableListOf()

    /** How many requests reached the server, whether single or bulk. */
    public var requests: Int = 0
        private set

    /**
     * Stores one event, or raises the configured failure.
     *
     * @param body the submitted event.
     * @param idempotencyKey the key naming this write.
     * @return the stored row, with an identity of its own.
     */
    public suspend fun save(body: PlayEventRequest, idempotencyKey: String? = null): PlayEventResponse? {
        sentKeys.add("save" to idempotencyKey)
        failure?.let { throw it }
        requests++
        if (body.track == REFUSED) {
            throw KmpClientException(
                "The track is unknown",
                failure = KmpFailure(KmpFailureKind.INVALID, "The track is unknown"),
                status = 422,
            )
        }
        saved.add(body)
        return PlayEventResponse(id = "event-${saved.size}")
    }

    /**
     * Stores every event of a bulk request and answers one outcome per event.
     *
     * @param items the submitted events.
     * @param clientIds the caller's names for the events.
     * @param idempotencyKey the key naming this request.
     * @return the per-item answer.
     */
    public suspend fun saveAll(
        items: List<PlayEventRequest>,
        clientIds: List<String>? = null,
        idempotencyKey: String? = null,
    ): KmpBulkResult {
        sentKeys.add("saveAll" to idempotencyKey)
        failure?.let { throw it }
        requests++
        val outcomes =
            items.mapIndexed { index, body ->
                if (body.track == REFUSED) {
                    KmpBulkOutcome(
                        index = index,
                        clientId = clientIds?.get(index),
                        status = "FAILED",
                        error = KmpBulkError(title = "Invalid", status = 422, detail = "The track is unknown"),
                    )
                } else {
                    saved.add(body)
                    KmpBulkOutcome(
                        index = index,
                        clientId = clientIds?.get(index),
                        status = "CREATED",
                        item = JsonObject(mapOf("id" to JsonPrimitive("event-${saved.size}"))),
                    )
                }
            }
        return KmpBulkResult(
            outcomes = outcomes,
            successCount = outcomes.count { it.succeeded },
            failureCount = outcomes.count { !it.succeeded },
        )
    }

    public companion object {

        /** The track name the server refuses, so a test can make one item of a batch fail. */
        public const val REFUSED: String = "refused"
    }
}

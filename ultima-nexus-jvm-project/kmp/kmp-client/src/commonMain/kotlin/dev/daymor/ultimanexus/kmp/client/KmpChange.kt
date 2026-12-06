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

package dev.daymor.ultimanexus.kmp.client

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.serializer

/**
 * One change on an entity's live feed (`@ExposeStream`), typed with the entity it carries.
 *
 * @param T the entity as the feed delivers it.
 */
public sealed interface KmpChange<out T> {

    /**
     * The feed sequence number of the change, or `null` when the server sent none. It strictly increases; it is also
     * the id the subscription resumes from after a reconnect.
     */
    public val sequence: Long?

    /**
     * A row was created.
     *
     * @property entityId the id of the row.
     * @property entity the row as it was committed.
     */
    public data class Created<out T>(val entityId: String, val entity: T, override val sequence: Long?) : KmpChange<T>

    /**
     * A row was updated.
     *
     * @property entityId the id of the row.
     * @property entity the row as it was committed.
     */
    public data class Updated<out T>(val entityId: String, val entity: T, override val sequence: Long?) : KmpChange<T>

    /**
     * A row was deleted. A delete carries no snapshot, only the id of the row to drop.
     *
     * @property entityId the id of the row.
     */
    public data class Deleted(val entityId: String, override val sequence: Long?) : KmpChange<Nothing>

    /**
     * The server could not resume the subscription from the id it sent: it is older than the server's replay window, or
     * from before a restart. Changes may have been missed, so the caller discards what it knows of the entity and
     * reloads it, for instance from the entity's list; the feed stays open and live changes follow.
     *
     * @property reason why the server could not resume, as it states it, or `null`.
     */
    public data class Resync(val reason: String?, override val sequence: Long?) : KmpChange<Nothing>
}

/**
 * Subscribes to an entity's change feed and decodes each event into a [KmpChange].
 *
 * Built on [serverSentEvents], so it reconnects with `Last-Event-ID` as [policy] describes and ends only when the
 * collector is cancelled or a failure is not retryable. Events with a name this client does not know are ignored, so a
 * server that learns a new kind of event does not break an older client. An event that is known but cannot be read ends
 * the flow with a non-retryable [KmpClientException] of kind [KmpFailureKind.SERVER_ERROR]: dropping it silently would
 * leave the caller's view of the entity wrong without saying so.
 *
 * ```kotlin
 * companyClient.changes().collect { change ->
 *     when (change) {
 *         is KmpChange.Created -> add(change.entity)
 *         is KmpChange.Updated -> replace(change.entity)
 *         is KmpChange.Deleted -> remove(change.entityId)
 *         is KmpChange.Resync -> reload()
 *     }
 * }
 * ```
 *
 * @param request the request opening the feed.
 * @param entity how to decode the entity snapshot of a create or update.
 * @param policy how to reconnect.
 * @param resumeFrom the sequence to resume after on the first connection, for a caller that kept it from a previous
 *   run.
 * @param onConnection told when the stream is connected and when it is lost.
 * @return the typed changes, in order, across reconnections.
 */
public fun <T> KmpClientTransport.changeFeed(
    request: KmpClientRequest,
    entity: KSerializer<T>,
    policy: KmpReconnectPolicy = KmpReconnectPolicy(),
    resumeFrom: String? = null,
    onConnection: (KmpStreamConnection) -> Unit = {},
): Flow<KmpChange<T>> =
    serverSentEvents(request, policy, resumeFrom, onConnection).mapNotNull { event ->
        decodeChange(event, entity, KmpJson)
    }

/**
 * Subscribes to an entity's change feed, decoding the entity as [T].
 *
 * @param request the request opening the feed.
 * @param policy how to reconnect.
 * @param resumeFrom the sequence to resume after on the first connection.
 * @param onConnection told when the stream is connected and when it is lost.
 * @return the typed changes, in order, across reconnections.
 */
public inline fun <reified T> KmpClientTransport.changeFeed(
    request: KmpClientRequest,
    policy: KmpReconnectPolicy = KmpReconnectPolicy(),
    resumeFrom: String? = null,
    noinline onConnection: (KmpStreamConnection) -> Unit = {},
): Flow<KmpChange<T>> = changeFeed(request, serializer<T>(), policy, resumeFrom, onConnection)

@Serializable private class ChangeEnvelope(val entityId: String? = null, val payload: JsonElement? = null)

@Serializable private class ResyncEnvelope(val sequence: Long? = null, val reason: String? = null)

private fun <T> decodeChange(event: KmpSseEvent, entity: KSerializer<T>, json: Json): KmpChange<T>? {
    val sequence = event.id?.toLongOrNull()

    return try {
        when (event.event) {
            "created",
            "updated",
            // A state-machine entity announces a change of state as "transitioned" and carries the row after the move,
            // which for a client is an update of that row.
            "transitioned" -> {
                val envelope = json.decodeFromString<ChangeEnvelope>(event.data)
                val payload = envelope.payload
                require(payload != null && payload !is JsonNull) { "a ${event.event} event carries no entity" }
                val id = requireNotNull(envelope.entityId) { "a ${event.event} event carries no entity id" }
                val row = json.decodeFromJsonElement(entity, payload)
                if (event.event == "created") KmpChange.Created(id, row, sequence)
                else KmpChange.Updated(id, row, sequence)
            }
            "deleted" -> {
                val id =
                    requireNotNull(json.decodeFromString<ChangeEnvelope>(event.data).entityId) {
                        "a deleted event carries no entity id"
                    }
                KmpChange.Deleted(id, sequence)
            }
            "resync" -> {
                val envelope = json.decodeFromString<ResyncEnvelope>(event.data)
                KmpChange.Resync(envelope.reason, envelope.sequence ?: sequence)
            }
            else -> null
        }
    } catch (unreadable: IllegalArgumentException) {
        throw unreadableChange(event, unreadable)
    }
}

// SerializationException is an IllegalArgumentException, so one catch covers a malformed document and a missing field.
private fun unreadableChange(event: KmpSseEvent, cause: Throwable): KmpClientException {
    val detail = "The ${event.event} event of the change feed could not be read: ${cause.message}"

    return KmpClientException(detail, KmpFailure(KmpFailureKind.SERVER_ERROR, detail, retryable = false), cause)
}

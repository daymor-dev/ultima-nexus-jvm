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

package dev.daymor.ultimanexus.kmp.frontend.generated

import dev.daymor.ultimanexus.kmp.client.KmpClientException

/**
 * The types the checked-in generated screen is typed against.
 *
 * They stand in for the DTOs and the multiplatform client a real build emits beside the screen. Their only job is to
 * give the generated source something to compile and run against, so it is exercised exactly as it would be in a
 * consumer's build rather than only asserted as text.
 *
 * @property id the identifier, as it travels on the wire.
 * @property title the ticket title.
 * @property priority how urgent it is, numerically.
 * @property urgent whether it needs attention now.
 */
public data class TicketResponse(
    val id: String? = null,
    val title: String? = null,
    val priority: Int? = null,
    val urgent: Boolean? = null,
)

/**
 * The request body the generated state holder submits.
 *
 * @property title the ticket title.
 * @property priority how urgent it is, numerically.
 * @property urgent whether it needs attention now.
 */
public data class TicketRequest(val title: String? = null, val priority: Int? = null, val urgent: Boolean = false)

/**
 * A stand-in for the generated multiplatform client, recording what the state holder asked of it and replaying whatever
 * the test set up.
 *
 * @property listed what the next [findAll] returns.
 * @property failure the failure the next call raises, when the test wants one.
 * @property answersWithBody whether a write answers with the stored row, as a real server does, or with no body, as a
 *   server answering `201` with only a `Location` header does.
 */
public class TicketClient(
    private val listed: List<TicketResponse> = emptyList(),
    private val failure: KmpClientException? = null,
    private val answersWithBody: Boolean = true,
) {

    /** The bodies [save] was called with, in call order. */
    public val saved: MutableList<TicketRequest> = mutableListOf()

    /** The identifier-and-body pairs [updateById] was called with, in call order. */
    public val updated: MutableList<Pair<String, TicketRequest>> = mutableListOf()

    /** The identifiers [deleteById] was called with, in call order. */
    public val deleted: MutableList<String> = mutableListOf()

    /** How many times [findAll] was called. */
    public var loads: Int = 0
        private set

    /**
     * Returns the configured list, or raises the configured failure.
     *
     * @return the configured tickets.
     */
    public suspend fun findAll(): List<TicketResponse> {
        loads++
        failure?.let { throw it }
        return listed
    }

    /**
     * Returns the configured record whose id matches, or raises the configured failure.
     *
     * @param id the identifier to look up.
     * @return the matching ticket, or `null` when none matches.
     */
    public suspend fun findById(id: String): TicketResponse? {
        loads++
        failure?.let { throw it }
        return listed.firstOrNull { it.id == id }
    }

    /**
     * Records the submitted body, or raises the configured failure.
     *
     * @param body the submitted request.
     * @return the row the server stored, with the identifier it assigned, or `null` when configured to answer without a
     *   body.
     */
    public suspend fun save(body: TicketRequest): TicketResponse? {
        failure?.let { throw it }
        saved.add(body)
        return stored(STORED_ID, body)
    }

    /**
     * Records the replacement, or raises the configured failure.
     *
     * @param id the identifier being replaced.
     * @param body the replacement request.
     * @return the row as the server stored it, or `null` when configured to answer without a body.
     */
    public suspend fun updateById(id: String, body: TicketRequest): TicketResponse? {
        failure?.let { throw it }
        updated.add(id to body)
        return stored(id, body)
    }

    /**
     * Records the removal, or raises the configured failure.
     *
     * @param id the identifier being removed.
     */
    public suspend fun deleteById(id: String) {
        failure?.let { throw it }
        deleted.add(id)
    }

    private fun stored(id: String, body: TicketRequest): TicketResponse? =
        if (answersWithBody) {
            TicketResponse(id = id, title = body.title, priority = body.priority, urgent = body.urgent)
        } else {
            null
        }

    public companion object {

        /** The identifier the stand-in server assigns to a created ticket. */
        public const val STORED_ID: String = "created"
    }
}

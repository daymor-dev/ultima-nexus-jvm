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

import dev.daymor.ultimanexus.kmp.client.KmpClientTransport
import dev.daymor.ultimanexus.kmp.store.DEFAULT_SYNC_BATCH_SIZE
import dev.daymor.ultimanexus.kmp.store.DEFAULT_SYNC_MAX_ATTEMPTS
import dev.daymor.ultimanexus.kmp.store.LinkPull
import dev.daymor.ultimanexus.kmp.store.OfflineStoreFactory
import dev.daymor.ultimanexus.kmp.store.SyncState
import dev.daymor.ultimanexus.kmp.store.settle

/**
 * Every offline repository of this module, opened over one set of stores.
 *
 * The repositories share one local-identity map, because a queued write names rows of other entities, and one
 * [OfflineStoreFactory], which decides where the data lives. Build it with [open], which takes each
 * repository's own settings as one options object per entity.
 *
 * Do not edit; regenerated on every build.
 */
public class OfflineData(
    public val playEvent: PlayEventOfflineRepository,
    public val ticket: TicketOfflineRepository,
) {

    /**
     * Sends what is queued and pulls what changed, repository by repository.
     *
     * A write naming a create that is still waiting is postponed, not failed, so another pass runs while a
     * pass still leaves less waiting than the one before; the number of repositories bounds a chain of such
     * references.
     *
     * @return the worst outcome of the last pass: a lost conflict, then a failure, then work still waiting.
     */
    public suspend fun syncAll(): SyncState =
        settle(2) {
            listOf(
                playEvent.sync(),
                ticket.sync(),
            )
        }

    /**
     * Gives up every change the server refused because another device changed the row first.
     *
     * The server's row is already the one the device holds, so this keeps it.
     */
    public fun dismissConflicts() {
        ticket.conflicts.value.forEach(ticket::dismissConflict)
    }

    /**
     * Drops every row and every queued write.
     *
     * Both halves, because a store left behind shows the previous person's data and a queue left behind
     * pushes their edits under whoever signs in next. Sign-out and account switch are the callers.
     */
    public suspend fun forgetLocalData() {
        playEvent.forgetLocalData()
        ticket.forgetLocalData()
    }

    public companion object {

        /**
         * Opens the stores of this platform and builds the repositories over them.
         *
         * @param transport where the generated clients send their requests.
         * @param factory opens the stores, queues and identity map, see `platformOfflineStores`.
         * @param progressive whether a pull stores each page as it arrives, so a long list paints with its
         *   first page.
         * @param playEventOptions the settings of the PlayEvent repository, see [PlayEventOfflineOptions].
         * @param ticketOptions the settings of the Ticket repository, see [TicketOfflineOptions].
         * @return the bundle, ready to observe and sync.
         */
        public suspend fun open(
            transport: KmpClientTransport,
            factory: OfflineStoreFactory,
            progressive: Boolean = false,
            playEventOptions: PlayEventOfflineOptions = PlayEventOfflineOptions(),
            ticketOptions: TicketOfflineOptions = TicketOfflineOptions(),
        ): OfflineData {
            val ids = factory.localIds()

            return OfflineData(
                playEvent = PlayEventOfflineRepository(
                    client = PlayEventClient(transport),
                    queue = factory.pendingWrites("PlayEvent"),
                    ids = ids,
                    maxAttempts = playEventOptions.maxAttempts,
                    batchSize = playEventOptions.batchSize,
                ),
                ticket = TicketOfflineRepository(
                    client = TicketClient(transport),
                    store = factory.store("Ticket", TicketResponse.serializer()) { it.id.orEmpty() },
                    queue = factory.pendingWrites("Ticket"),
                    progressive = progressive,
                    ids = ids,
                    links = factory.links("Ticket"),
                    versionOf = ticketOptions.versionOf,
                    maxAttempts = ticketOptions.maxAttempts,
                    linkPull = ticketOptions.linkPull,
                    batchSize = ticketOptions.batchSize,
                ),
            )
        }
    }
}

/**
 * The settings of the `PlayEvent` repository, passed to [OfflineData.open] as `playEventOptions`.
 *
 * Every setting defaults to what the repository does without it, so naming none changes nothing.
 *
 * @property maxAttempts how many times a refused change is sent before it counts as abandoned.
 * @property batchSize how many queued creates one bulk request carries at most.
 */
public class PlayEventOfflineOptions(
    public val maxAttempts: Int = DEFAULT_SYNC_MAX_ATTEMPTS,
    public val batchSize: Int = DEFAULT_SYNC_BATCH_SIZE,
)

/**
 * The settings of the `Ticket` repository, passed to [OfflineData.open] as `ticketOptions`.
 *
 * Every setting defaults to what the repository does without it, so naming none changes nothing.
 *
 * @property versionOf reads the version a change to a stored row is based on, `null` for none.
 * @property maxAttempts how many times a refused change is sent before it counts as abandoned.
 * @property linkPull reads the links of many rows in one call, replacing one request per row; `null`
 *   reads them per row.
 * @property batchSize how many queued creates one bulk request carries at most.
 */
public class TicketOfflineOptions(
    public val versionOf: (TicketResponse) -> String? = { it.version?.toString() },
    public val maxAttempts: Int = DEFAULT_SYNC_MAX_ATTEMPTS,
    public val linkPull: LinkPull? = null,
    public val batchSize: Int = DEFAULT_SYNC_BATCH_SIZE,
)

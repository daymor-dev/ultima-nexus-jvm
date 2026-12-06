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

package dev.daymor.ultimanexus.kmp.client

import kotlinx.serialization.Serializable

/**
 * An explicit request to have the AI redo rows that already have a value — the multiplatform mirror of the server's
 * `ReprocessRequest`.
 *
 * Name the rows ([ofIds]) or ask for one bounded page of all rows of the source ([all]), never both. A row whose AI
 * value an owner removed by hand is redone only when [includeReverted] is `true`, so a removal is never silently
 * undone; the embedding indexer has no such mark and ignores the flag.
 *
 * ```kotlin
 * val named = KmpReprocessRequest.ofIds(listOf("42", "43"))
 * val page = KmpReprocessRequest.all(after = previous.nextAfter, includeReverted = true)
 * ```
 *
 * @property ids the identifiers of the rows to redo, `null` for an "all rows" page.
 * @property all whether this is a page of all rows of the source.
 * @property after for an "all rows" page, the `nextAfter` of the previous answer, `null` for the first page.
 * @property includeReverted whether rows whose AI value was removed by hand are redone too.
 */
@Serializable
public data class KmpReprocessRequest(
    public val ids: List<String>? = null,
    public val all: Boolean = false,
    public val after: String? = null,
    public val includeReverted: Boolean = false,
) {

    init {
        require(all != (ids != null) && (all || after == null)) {
            "Name the rows to redo, or ask for all rows, and give a cursor only with all rows."
        }
    }

    public companion object {

        /**
         * Asks for named rows.
         *
         * @param ids the identifiers; repeated ones count once.
         * @param includeReverted whether rows whose AI value was removed by hand are redone too.
         * @return the request.
         */
        public fun ofIds(ids: List<String>, includeReverted: Boolean = false): KmpReprocessRequest =
            KmpReprocessRequest(ids = ids, includeReverted = includeReverted)

        /**
         * Asks for one page of all rows of the source.
         *
         * @param after the `nextAfter` of the previous answer, `null` for the first page.
         * @param includeReverted whether rows whose AI value was removed by hand are redone too.
         * @return the request.
         */
        public fun all(after: String? = null, includeReverted: Boolean = false): KmpReprocessRequest =
            KmpReprocessRequest(all = true, after = after, includeReverted = includeReverted)
    }
}

/**
 * What a reprocess request queued, so the caller knows what it costs — the multiplatform mirror of the server's
 * `ReprocessResult` and `EmbeddingReprocessResult`.
 *
 * Every batch is one model call (one embedding request for a collection) when it runs, so [batches] is the number of
 * calls queued and [queued] the rows they cover. [reason] is one of `QUEUED`, `NOTHING_TO_DO`, `QUOTA_EXHAUSTED` or,
 * for an embedding collection that is switched off, `PAUSED`, kept as text so a client built against this runtime still
 * decodes a reason a newer server adds. With `QUOTA_EXHAUSTED`, or [deferred] above zero, ask again from [nextAfter]
 * (or the same rows) once the quota opens at [resumeAt].
 *
 * ```kotlin
 * val result = admin.reprocessEnrichment("track-tags", KmpReprocessRequest.ofIds(listOf("42")))
 * if (result.queued > 0) showQueued(result.queued, result.batches)
 * ```
 *
 * @property reason why the request ended as it did.
 * @property batches the batches queued; one model call each.
 * @property queued the rows in those batches.
 * @property skippedReverted the named rows left alone because an owner removed their AI value.
 * @property skipped the named rows an embedding collection does not have.
 * @property deferred the rows left out because the quota had no room.
 * @property nextAfter where the next page of "all rows" starts, `null` at the end.
 * @property resumeAt when the quota opens again (an ISO-8601 instant), `null` when it is not known or not spent.
 * @property run the run that follows the queued batches (see [KmpRunProgressAdmin]), `null` from a server that does not
 *   name one.
 */
@Serializable
public data class KmpReprocessResult(
    public val reason: String,
    public val batches: Int = 0,
    public val queued: Int = 0,
    public val skippedReverted: Int = 0,
    public val skipped: Int = 0,
    public val deferred: Int = 0,
    public val nextAfter: String? = null,
    public val resumeAt: String? = null,
    public val run: KmpRunRef? = null,
)

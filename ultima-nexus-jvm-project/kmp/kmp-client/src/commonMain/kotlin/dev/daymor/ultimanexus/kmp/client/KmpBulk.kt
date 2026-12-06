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

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * The body of a bulk create: the rows to create and, optionally, the caller's own name for each.
 *
 * The names come back on the matching outcome, which is how a caller that queued the rows under local identities learns
 * which server identity belongs to which of them without relying on the order of the answer.
 *
 * ```kotlin
 * val body = KmpBulkRequest(items = listOf(first, second), clientIds = listOf("local-1", "local-2"))
 * ```
 *
 * @param T the request type of the entity.
 * @property items the rows to create.
 * @property clientIds the caller's name for each item, in the same order, or `null` when it needs none.
 */
@Serializable public data class KmpBulkRequest<T>(val items: List<T>, val clientIds: List<String>? = null)

/**
 * Why the server refused one item of a bulk request.
 *
 * @property type a URI naming the kind of problem, when the server gave one.
 * @property title a short summary of the problem.
 * @property status the HTTP status the item would have had on its own.
 * @property detail the explanation, when the server gave one.
 */
@Serializable
public data class KmpBulkError(
    val type: String? = null,
    val title: String = "",
    val status: Int = 0,
    val detail: String? = null,
)

/**
 * What the server did with one item of a bulk request.
 *
 * The status is kept as the server's word rather than an enum, so a status a newer server adds does not stop an older
 * client from reading the rest of the answer; only `FAILED` means the item was refused.
 *
 * @property index the item's position in the request.
 * @property clientId the caller's name for the item, echoed from the request, or `null` when none was sent.
 * @property status the server's outcome: `CREATED`, `UPDATED`, `DELETED`, `SKIPPED` or `FAILED`.
 * @property item the stored row, as the server represents it, or `null` when the item failed or the body was trimmed.
 * @property error why the item failed, or `null` when it did not.
 */
@Serializable
public data class KmpBulkOutcome(
    val index: Int = 0,
    val clientId: String? = null,
    val status: String = "",
    val item: JsonObject? = null,
    val error: KmpBulkError? = null,
) {

    /** Whether the server accepted the item. */
    public val succeeded: Boolean
        get() = status != FAILED && status != SKIPPED

    /** The identity the server gave the stored row, or `null` when the item carries none. */
    public val itemId: String?
        get() = (item?.get("id") as? JsonPrimitive)?.contentOrNull

    private companion object {

        const val FAILED: String = "FAILED"

        const val SKIPPED: String = "SKIPPED"
    }
}

/**
 * The server's answer to a bulk request: one outcome per item, and the totals.
 *
 * @property outcomes what happened to each item, in request order.
 * @property successCount how many items were accepted.
 * @property failureCount how many items were refused.
 * @property affectedRows how many rows the request changed.
 */
@Serializable
public data class KmpBulkResult(
    val outcomes: List<KmpBulkOutcome> = emptyList(),
    val successCount: Int = 0,
    val failureCount: Int = 0,
    val affectedRows: Int = 0,
)

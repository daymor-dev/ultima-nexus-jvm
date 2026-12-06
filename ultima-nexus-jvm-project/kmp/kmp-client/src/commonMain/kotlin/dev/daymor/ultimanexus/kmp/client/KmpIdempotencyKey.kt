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

import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** The request header that names one logical write, so a retry of it is recognised. */
public const val IDEMPOTENCY_KEY_HEADER: String = "Idempotency-Key"

/** The problem `code` of the `409` that refuses a duplicate of a key whose first request is still running. */
public const val IDEMPOTENCY_IN_FLIGHT_CODE: String = "idempotency_in_flight"

/** The problem `code` of the `422` that refuses a key reused with a different request body. */
public const val IDEMPOTENCY_KEY_REUSED_CODE: String = "idempotency_key_reused"

private const val MAX_KEY_LENGTH: Int = 255
private const val FIRST_PRINTABLE: Char = ' '
private const val LAST_PRINTABLE: Char = '~'

/**
 * Mints the key of one write.
 *
 * Random on purpose: `draft-ietf-httpapi-idempotency-key-header-08` (22 October 2026, an active Internet-Draft, read on
 * 2026-11-07) recommends "a UUID or a similar random identifier", and a key derived from the request's content would
 * let anyone who can guess the content guess the key. Generate it once when the write is created and send the same key
 * on every retry of that write; a different write, or the same write with another body, gets its own.
 *
 * The experimental opt-in is confined here for the reason `newLocalId` confines it: generated code must not carry it.
 *
 * ```kotlin
 * val key = newIdempotencyKey()
 * ```
 *
 * @return a fresh random key.
 */
@OptIn(ExperimentalUuidApi::class) public fun newIdempotencyKey(): String = Uuid.random().toString()

/**
 * The header that makes a write replay-safe.
 *
 * The value is sent as the structured-field string the draft specifies (`Idempotency-Key: "8e03978e-..."`). A key the
 * header cannot carry is refused here rather than sent: only printable ASCII without `"` or `\` and at most 255
 * characters is accepted, so no key can break the header or smuggle a second one.
 *
 * Generated clients call this for the optional `idempotencyKey` argument of every write.
 *
 * ```kotlin
 * val request = KmpClientRequest(method = KmpHttpMethod.POST, service = SERVICE, pathTemplate = "/companies",
 *     headers = idempotencyKeyHeaders(idempotencyKey))
 * ```
 *
 * @param key the write's key, or `null` for a write that is not made replay-safe.
 * @return the header to send, empty when there is no key.
 * @throws IllegalArgumentException when the key cannot be carried by the header.
 */
public fun idempotencyKeyHeaders(key: String?): Map<String, String> {
    if (key.isNullOrBlank()) {
        return emptyMap()
    }
    require(key.isCarriable()) {
        "An idempotency key is printable ASCII without quotes or backslashes, at most $MAX_KEY_LENGTH characters"
    }
    return mapOf(IDEMPOTENCY_KEY_HEADER to "\"$key\"")
}

private fun String.isCarriable(): Boolean =
    length <= MAX_KEY_LENGTH && all { it in FIRST_PRINTABLE..LAST_PRINTABLE && it != '"' && it != '\\' }

/**
 * Whether the server refused this request because a duplicate of the same key is still running.
 *
 * A `409` carrying the framework's `idempotency_in_flight` problem code: the first request of the key has not finished,
 * so the same key is sent again after [KmpClientException.retryAfter]. Any other `409` (a version conflict, for one) is
 * not this.
 */
public val KmpClientException.isIdempotencyInFlight: Boolean
    get() = status == HTTP_CONFLICT_STATUS && problemCode == IDEMPOTENCY_IN_FLIGHT_CODE

/**
 * Whether the server refused this request because its key was already used with a different body.
 *
 * A `422` carrying the framework's `idempotency_key_reused` problem code. Sending it again cannot succeed: the draft
 * requires the client to correct the request, and a changed write is a new write with a new key.
 */
public val KmpClientException.isIdempotencyKeyReused: Boolean
    get() = status == HTTP_UNPROCESSABLE_STATUS && problemCode == IDEMPOTENCY_KEY_REUSED_CODE

private const val HTTP_CONFLICT_STATUS: Int = 409
private const val HTTP_UNPROCESSABLE_STATUS: Int = 422

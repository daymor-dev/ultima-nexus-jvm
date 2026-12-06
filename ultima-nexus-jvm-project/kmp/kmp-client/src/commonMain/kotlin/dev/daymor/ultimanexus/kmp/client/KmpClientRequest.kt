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

import kotlinx.serialization.json.Json

/**
 * One request a generated multiplatform client hands to its transport.
 *
 * The request names a *logical* service rather than a URL, so the same generated client runs against a local, staging,
 * or production backend by configuring the transport instead of regenerating. The path template keeps its `{name}`
 * placeholders; expanding them is the transport's job, which is what lets an implementation log or cache by route.
 *
 * ```kotlin
 * val request = KmpClientRequest(
 *     method = KmpHttpMethod.GET,
 *     service = "companies",
 *     pathTemplate = "/companies/{id}",
 *     pathVariables = mapOf("id" to id),
 * )
 * ```
 *
 * @property method the HTTP method.
 * @property service the logical service the transport resolves a base URL from.
 * @property pathTemplate the path, relative to the service base, with `{name}` placeholders.
 * @property pathVariables the values the placeholders expand to.
 * @property queryParameters the query string values, in order. A list of pairs rather than a map because a collection
 *   filter is sent as the key repeated once per value — which is what the server binds natively — and a map can only
 *   hold one value per key.
 * @property headers the request headers.
 * @property file the file to send as a multipart part, or `null` when the request carries none. Exclusive with [body]:
 *   a request is either JSON or an upload, which is what the two generated shapes are.
 * @property body the already-encoded request body, or `null` for a bodiless request. It arrives encoded because a
 *   multiplatform transport has no reflection to discover a value's serializer from: the generated client knows the
 *   body's static type and encodes it with [KmpClientRequest.encodedBody] at the call site.
 * @property timeouts the timeouts of this request alone, overriding the client's and the service's, or `null` to keep
 *   them. A call that stays open on purpose — a stream — says so here.
 */
public data class KmpClientRequest(
    val method: KmpHttpMethod,
    val service: String,
    val pathTemplate: String,
    val pathVariables: Map<String, String> = emptyMap(),
    val queryParameters: List<Pair<String, String>> = emptyList(),
    val headers: Map<String, String> = emptyMap(),
    val body: String? = null,
    val file: KmpFileUpload? = null,
    val timeouts: KmpClientTimeouts? = null,
) {

    /**
     * The path with every placeholder replaced by its value.
     *
     * A placeholder with no matching entry is left as written, so a missing value surfaces as a recognisable `404` on a
     * URL that still names the offending segment, rather than as a silently malformed request.
     *
     * @return the expanded path.
     */
    public fun expandedPath(): String =
        pathVariables.entries.fold(pathTemplate) { path, (name, value) -> path.replace("{$name}", value) }
}

/**
 * Encodes a request body for [KmpClientRequest.body].
 *
 * Generated clients call this at the point where the body's type is still statically known, which is the only place a
 * multiplatform build can resolve a serializer without reflection.
 *
 * @param value the body to encode.
 * @return the encoded JSON text.
 */
public inline fun <reified T> encodedBody(value: T): String = KmpJson.encodeToString(value)

/**
 * The codec generated clients and the Ktor transport share.
 *
 * Tolerates fields the generated model does not declare, so a backend adding a field does not break a deployed client.
 * Defaults are not encoded — stated explicitly rather than inherited, because it is a wire contract: every generated
 * property defaults to `null` meaning "not supplied", so an untouched field stays off the wire instead of travelling as
 * an explicit `null`, which matters most for a partial update where sending it would overwrite.
 */
public val KmpJson: Json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = false
}

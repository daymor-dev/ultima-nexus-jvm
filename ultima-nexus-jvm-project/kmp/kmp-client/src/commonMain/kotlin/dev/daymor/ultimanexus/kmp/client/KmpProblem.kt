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

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

/**
 * The RFC 9457 problem document a failed response carried, read into typed members.
 *
 * Exists so an application branches on what the server said instead of parsing the response text: a `422` with code
 * `no_matching_tracks` and a `503` with code `ai_unavailable` are told apart by [code], and a machine-readable member
 * such as `resumeAt` is read through [extension]. Every member is optional because a downstream service may answer with
 * a sparse document.
 *
 * ```kotlin
 * try {
 *     client.generate(request)
 * } catch (rejected: KmpClientException) {
 *     when (rejected.problem?.code) {
 *         "ai_quota_exhausted" -> scheduleRetryAt(rejected.problem?.extension("resumeAt"))
 *         else -> throw rejected
 *     }
 * }
 * ```
 *
 * @property type the problem-type URI.
 * @property title the short summary.
 * @property status the status member of the document.
 * @property detail the explanation. Developer-facing: log it, never render it.
 * @property instance the URI identifying this occurrence.
 * @property code the application's machine-readable problem code.
 * @property extensions every other member of the document, as received (for example `resumeAt` or `errors`).
 */
public data class KmpProblem(
    val type: String? = null,
    val title: String? = null,
    val status: Int? = null,
    val detail: String? = null,
    val instance: String? = null,
    val code: String? = null,
    val extensions: Map<String, JsonElement> = emptyMap(),
) {

    /**
     * The textual value of the extension member [name].
     *
     * @return the member as text, or `null` when it is absent, `null` or not a JSON primitive.
     */
    public fun extension(name: String): String? = (extensions[name] as? JsonPrimitive)?.contentOrNull
}

private val STANDARD_MEMBERS = setOf("type", "title", "status", "detail", "instance", "code")

/**
 * Reads [body] as a problem document.
 *
 * @return the problem, or `null` when [body] is blank or not a JSON object.
 */
internal fun problemOf(body: String, json: Json): KmpProblem? {
    if (body.isBlank()) {
        return null
    }
    val root =
        try {
            json.parseToJsonElement(body) as? JsonObject
        } catch (_: SerializationException) {
            null
        } ?: return null

    fun text(name: String): String? = (root[name] as? JsonPrimitive)?.contentOrNull

    return KmpProblem(
        type = text("type"),
        title = text("title"),
        status = (root["status"] as? JsonPrimitive)?.intOrNull,
        detail = text("detail"),
        instance = text("instance"),
        code = text("code"),
        extensions = root.filterKeys { it !in STANDARD_MEMBERS },
    )
}

/**
 * Reads a `Retry-After` header given in delay-seconds.
 *
 * @return the delay, or `null` when the header is absent or is an HTTP date, which carries no delay without a clock.
 */
internal fun retryAfterOf(header: String?): Duration? = header?.trim()?.toLongOrNull()?.takeIf { it >= 0 }?.seconds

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

import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * One page of a collection response.
 *
 * @property content the elements this page carries.
 * @property totalElements how many rows match the request across all pages, or `null` when the server was not asked to
 *   count them (the request carried no `total=true`) or answered a plain array.
 */
public data class KmpPage<T>(val content: List<T>, val totalElements: Long? = null)

/**
 * Decodes a collection response whether or not it is paginated.
 *
 * A collection endpoint answers with a page envelope — `{"content": [...], "pageRequest": {...}}` — while a plain array
 * is what an unpaginated endpoint, a hand-written controller, or another service returns. A generated client cannot
 * know which it will meet, and the difference is not something an application should have to configure, so both are
 * read here into the same list.
 *
 * Accepting both is deliberate rather than lenient: the two shapes are unambiguous at the first token, so there is no
 * input that could be read as either and silently taken the wrong way.
 */
public class KmpPageSerializer<T>(private val element: KSerializer<T>) : KSerializer<KmpPage<T>> {

    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("KmpPage")

    override fun deserialize(decoder: Decoder): KmpPage<T> {
        val json =
            decoder as? JsonDecoder ?: throw KmpClientException("A collection response can only be read from JSON.")

        return when (val body = json.decodeJsonElement()) {
            is JsonArray -> KmpPage(json.json.decodeFromJsonElement(ListSerializer(element), body))
            is JsonObject -> KmpPage(readContent(json, body), readTotal(body))
            else -> throw KmpClientException("A collection response must be an array or a page object, but was: $body")
        }
    }

    // A page whose content key is absent is an empty page rather than a defect: the framework's
    // own REST layer omits the key for a page with no rows.
    private fun readContent(json: JsonDecoder, body: JsonObject): List<T> {
        val content = body[CONTENT_KEY] ?: return emptyList()

        return json.json.decodeFromJsonElement(ListSerializer(element), content)
    }

    // The server writes the total only when the request asked for it; otherwise the key is null or absent.
    private fun readTotal(body: JsonObject): Long? = (body[TOTAL_KEY] as? JsonPrimitive)?.longOrNull

    override fun serialize(encoder: Encoder, value: KmpPage<T>) {
        ListSerializer(element).serialize(encoder, value.content)
    }

    private companion object {

        /** The key the page envelope carries its elements under. */
        private const val CONTENT_KEY = "content"

        /** The key the page envelope carries the matching-row count under. */
        private const val TOTAL_KEY = "totalElementsOrNull"
    }
}

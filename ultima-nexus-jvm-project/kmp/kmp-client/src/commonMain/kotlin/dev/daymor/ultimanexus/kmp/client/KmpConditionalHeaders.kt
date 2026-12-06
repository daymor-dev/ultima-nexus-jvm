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

/** The request header a conditional write carries. */
private const val IF_MATCH: String = "If-Match"

/**
 * The headers that make a write conditional on the version the caller last saw.
 *
 * A server that versions its rows answers `412 Precondition Failed` to a write whose `If-Match` no longer names the
 * row's current version, instead of silently replacing what someone else saved in the meantime. The version travels as
 * the strong entity tag the server emits for it, which is the version in double quotes; a bare version such as `5` is
 * quoted here, so a caller can hand over exactly what it stored. A value that already is a tag (`"5"`) or the wildcard
 * (`*`) is passed through unchanged.
 *
 * Generated clients call this for the optional `ifMatch` argument of an update, patch or delete.
 *
 * ```kotlin
 * val request = KmpClientRequest(method = KmpHttpMethod.PUT, service = SERVICE, pathTemplate = "/companies/{id}",
 *     headers = ifMatchHeaders(ifMatch))
 * ```
 *
 * @param version the version the write is based on, or `null` for an unconditional write.
 * @return the header to send, empty when there is no version.
 */
public fun ifMatchHeaders(version: String?): Map<String, String> =
    when {
        version.isNullOrBlank() -> emptyMap()
        version == "*" || version.startsWith("\"") || version.startsWith("W/") -> mapOf(IF_MATCH to version)
        else -> mapOf(IF_MATCH to "\"$version\"")
    }

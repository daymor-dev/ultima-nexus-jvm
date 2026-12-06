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

/**
 * One attachment already stored against a record, as the server lists it.
 *
 * The read peer of [KmpFileUpload], and the multiplatform mirror of the server's own listing contract. Written by hand
 * rather than generated for the same reason [KmpFileUpload] is: it is the same shape for every entity, so generating a
 * copy per entity would multiply an identical class and force every screen to name the entity's variant of it.
 *
 * [id] is the only field a caller sends back — it is what the download and delete operations accept. The rest describes
 * the attachment well enough to decide how to present it without fetching any content: an image preview, an audio
 * player, or a plain download link.
 *
 * ```kotlin
 * val attachments = client.listFiles(trackId)
 * val audio = attachments.filter { it.contentType.startsWith("audio/") }
 * ```
 *
 * @property id the attachment's identity, accepted by download and delete.
 * @property filename the name recorded when the file was uploaded.
 * @property contentType the media type recorded when the file was uploaded.
 * @property size the stored length in bytes.
 * @property checksum the SHA-256 of the stored bytes as lower-case hexadecimal, when the attachment identifies files by
 *   their content; `null` otherwise.
 * @property ownerId the owner's id as text, set by the listing that spans several owners ([listFilesByOwners] style
 *   calls) so a caller can tell whose file it is; `null` in the listing of a single owner.
 */
@Serializable
public data class KmpStoredFile(
    public val id: String,
    public val filename: String,
    public val contentType: String,
    public val size: Long,
    public val checksum: String? = null,
    public val ownerId: String? = null,
)

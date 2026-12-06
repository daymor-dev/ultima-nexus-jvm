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
import dev.daymor.ultimanexus.kmp.client.KmpFileUpload
import dev.daymor.ultimanexus.kmp.client.KmpStoredFile

/**
 * The body the checked-in attachment-carrying screen is typed against.
 *
 * The peer of [TicketResponse] for the file-storing entity: an entity that stores attachments still has ordinary
 * fields, and the generated holder submits this same type on the write path.
 *
 * @property id the identifier, as it travels on the wire.
 * @property title the album title.
 */
public data class AlbumResponse(val id: String? = null, val title: String? = null)

/**
 * A stand-in for the generated multiplatform client of a file-storing entity.
 *
 * Its attachment methods record what they were asked to do and answer from a mutable list, so a test can prove the
 * holder re-reads the listing after a write rather than trusting its own optimism.
 *
 * @property failure the failure the next call raises, when the test wants one.
 */
public class AlbumClient(private val failure: KmpClientException? = null) {

    /** The attachments the next [listFiles] answers with. */
    public val attachments: MutableList<KmpStoredFile> = mutableListOf()

    /** The files [uploadFile] was handed, in call order. */
    public val uploaded: MutableList<KmpFileUpload> = mutableListOf()

    /** The owner-and-file pairs [deleteFile] was called with, in call order. */
    public val removed: MutableList<Pair<String, String>> = mutableListOf()

    /** How many times [listFiles] was called. */
    public var listings: Int = 0
        private set

    /**
     * Returns the recorded attachments, or raises the configured failure.
     *
     * @param id the owning record's identifier.
     * @return the attachments currently held.
     */
    public suspend fun listFiles(id: String): List<KmpStoredFile> {
        listings++
        failure?.let { throw it }
        return attachments.toList()
    }

    /**
     * Records the upload and adds it to the held attachments.
     *
     * @param id the owning record's identifier.
     * @param file the file being attached.
     * @return the new attachment's identifier.
     */
    public suspend fun uploadFile(id: String, file: KmpFileUpload): String {
        failure?.let { throw it }
        uploaded.add(file)
        val fileId = "file-" + uploaded.size
        attachments.add(KmpStoredFile(fileId, file.filename, file.contentType, 0))
        return fileId
    }

    /**
     * Records the removal and drops the attachment.
     *
     * @param id the owning record's identifier.
     * @param fileId the attachment being removed.
     */
    public suspend fun deleteFile(id: String, fileId: String) {
        failure?.let { throw it }
        removed.add(id to fileId)
        attachments.removeAll { it.id == fileId }
    }

    /**
     * Answers an empty list; the attachment tests never read the rows.
     *
     * @return no records.
     */
    public suspend fun findAll(): List<AlbumResponse> = emptyList()

    /**
     * Answers nothing; the attachment tests never read one record.
     *
     * @param id the identifier to look up.
     * @return `null` always.
     */
    public suspend fun findById(id: String): AlbumResponse? = null

    /**
     * Echoes the submitted body back.
     *
     * @param body the submitted request.
     * @return the body.
     */
    public suspend fun save(body: AlbumResponse): AlbumResponse = body

    /**
     * Echoes the replacement back.
     *
     * @param id the identifier being replaced.
     * @param body the replacement request.
     * @return the body.
     */
    public suspend fun updateById(id: String, body: AlbumResponse): AlbumResponse = body

    /**
     * Accepts the removal; the attachment tests never delete a record.
     *
     * @param id the identifier being removed.
     */
    public suspend fun deleteById(id: String) {

        // The holder needs the method to exist; no attachment test calls it.
    }
}

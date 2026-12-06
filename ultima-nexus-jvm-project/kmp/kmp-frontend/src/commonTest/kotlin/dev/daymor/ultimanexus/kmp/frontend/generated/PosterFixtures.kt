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

import dev.daymor.ultimanexus.kmp.client.KmpByteStream
import dev.daymor.ultimanexus.kmp.client.KmpClientException
import dev.daymor.ultimanexus.kmp.client.KmpFileUpload
import dev.daymor.ultimanexus.kmp.client.KmpStoredFile
import kotlin.math.min

/**
 * The body the checked-in picture-carrying screen is typed against.
 *
 * @property id the identifier, as it travels on the wire.
 * @property title the poster title.
 */
public data class PosterResponse(val id: String? = null, val title: String? = null)

/**
 * A stand-in for the generated multiplatform client of an entity with a picture: an attachment people upload a photo
 * to, and the rendition set the server derives from it.
 *
 * It records what it was asked to do, so a test can prove the holder sends a new picture to the source attachment and
 * reads the renditions by the variant the declaration names.
 *
 * @property failure the failure the next call raises, when the test wants one.
 */
public class PosterClient(private val failure: KmpClientException? = null) {

    /** The photos [uploadPhotoFile] was handed, in call order. */
    public val photos: MutableList<KmpFileUpload> = mutableListOf()

    /** The owner-and-variant pairs [downloadPhotoThumbnailVariant] was asked for, in call order. */
    public val variantsRead: MutableList<Pair<String, String>> = mutableListOf()

    /** The variants the server renders for the thumbnail, as the generated client nests them. */
    public enum class PhotoThumbnailVariant(public val wireName: String) {
        SIZE_144("144.webp"),
        SIZE_512("512.webp");

        override fun toString(): String = wireName

        public companion object {

            /** The variant a wire name names. */
            public fun fromWireName(wireName: String): PhotoThumbnailVariant = entries.first { it.wireName == wireName }
        }
    }

    /**
     * Records the photo, as the generated upload to the source attachment would send it.
     *
     * @param id the owning record's identifier.
     * @param file the photo being sent.
     * @return the new file's identifier.
     */
    public suspend fun uploadPhotoFile(id: String, file: KmpFileUpload): String {
        failure?.let { throw it }
        photos.add(file)
        return "photo-" + photos.size
    }

    /**
     * Streams a few bytes standing in for one rendition, as the generated read by variant would.
     *
     * @param id the owning record's identifier.
     * @param variant the rendition asked for, such as [PhotoThumbnailVariant.SIZE_144].
     * @param consume reads the stream.
     * @return what [consume] made of it.
     */
    public suspend fun <T> downloadPhotoThumbnailVariant(
        id: String,
        variant: PhotoThumbnailVariant,
        consume: suspend (KmpByteStream) -> T,
    ): T {
        failure?.let { throw it }
        variantsRead.add(id to variant.wireName)
        return consume(BytesStream(RENDITION_BYTES))
    }

    /**
     * Answers no attachment; the picture tests never list the generic attachments.
     *
     * @param id the owning record's identifier.
     * @return no attachments.
     */
    public suspend fun listFiles(id: String): List<KmpStoredFile> = emptyList()

    /**
     * Accepts an upload to the generic attachment; the picture tests never send one.
     *
     * @param id the owning record's identifier.
     * @param file the file being attached.
     * @return a fixed identifier.
     */
    public suspend fun uploadFile(id: String, file: KmpFileUpload): String = "file-1"

    /**
     * Accepts a removal; the picture tests never remove a generic attachment.
     *
     * @param id the owning record's identifier.
     * @param fileId the attachment being removed.
     */
    public suspend fun deleteFile(id: String, fileId: String) {

        // The holder needs the method to exist; no picture test calls it.
    }

    /**
     * Answers an empty list; the picture tests never read the rows.
     *
     * @return no records.
     */
    public suspend fun findAll(): List<PosterResponse> = emptyList()

    /**
     * Answers nothing; the picture tests never read one record.
     *
     * @param id the identifier to look up.
     * @return `null` always.
     */
    public suspend fun findById(id: String): PosterResponse? = null

    /**
     * Echoes the submitted body back.
     *
     * @param body the submitted request.
     * @return the body.
     */
    public suspend fun save(body: PosterResponse): PosterResponse = body

    /**
     * Echoes the replacement back.
     *
     * @param id the identifier being replaced.
     * @param body the replacement request.
     * @return the body.
     */
    public suspend fun updateById(id: String, body: PosterResponse): PosterResponse = body

    /**
     * Accepts the removal; the picture tests never delete a record.
     *
     * @param id the identifier being removed.
     */
    public suspend fun deleteById(id: String) {

        // The holder needs the method to exist; no picture test calls it.
    }

    private companion object {

        /** What every rendition streams: not an image, which the tests' codec never decodes anyway. */
        val RENDITION_BYTES: ByteArray = byteArrayOf(1, 2, 3)
    }
}

/**
 * A stream over bytes held in memory, standing in for a download's body.
 *
 * @property bytes what the stream yields.
 */
private class BytesStream(private val bytes: ByteArray) : KmpByteStream {

    private var position = 0

    override val contentLength: Long = bytes.size.toLong()

    override val contentType: String = "image/webp"

    override suspend fun readChunk(destination: ByteArray, offset: Int, length: Int): Int {
        if (position >= bytes.size) {
            return -1
        }
        val count = min(length, bytes.size - position)
        bytes.copyInto(destination, offset, position, position + count)
        position += count
        return count
    }
}

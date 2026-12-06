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

import kotlinx.io.Buffer
import kotlinx.io.RawSource
import kotlinx.io.write

/**
 * A file a generated client sends as a multipart part.
 *
 * The upload peer of [KmpByteStream], and deliberately its mirror image: a download hands the caller a stream to read,
 * an upload takes a source the transport reads. Neither names the HTTP library, so the generated client stays free of
 * it and the transport stays replaceable.
 *
 * The bytes arrive through [open] rather than as a `ByteArray` so a large file is never required to be whole in memory
 * — the same reason a download streams. [open] is called once per send attempt, so a retried request reads from the
 * start rather than resuming a drained source.
 *
 * [open] suspends because some platforms can only reach a file's bytes by waiting for them: a browser `File` is read
 * through promises, never synchronously. An upload built with [lazy] therefore reads nothing until the request is sent,
 * so a picker can hand back many chosen files without holding any of them, and a batch reads one file at a time. The
 * constructor taking a plain `() -> RawSource` stays for sources that open without waiting.
 *
 * Content is a `kotlinx.io` [RawSource] because it is the one byte abstraction that exists on every target: a JVM
 * `InputStream`, an `NSInputStream` and a browser `Blob` share no supertype, and `kotlinx-io` is what the multiplatform
 * ecosystem — the HTTP client included — settled on to bridge them.
 *
 * ```kotlin
 * val cover = KmpFileUpload("cover.jpg", "image/jpeg") {
 *     SystemFileSystem.source(Path("cover.jpg"))
 * }
 * client.uploadFile(trackId, cover)
 *
 * val chosen = KmpFileUpload.lazy("song.flac", "audio/flac") { Buffer().apply { write(file.awaitBytes()) } }
 * ```
 *
 * @property filename the name the server records for the stored file.
 * @property contentType the media type of the content.
 * @property size the content length when known, or `null` when it is not.
 */
public class KmpFileUpload
private constructor(
    public val filename: String,
    public val contentType: String,
    private val source: suspend () -> RawSource,
    public val size: Long?,
) {

    /**
     * A file whose source opens without waiting.
     *
     * @param filename the name the server records.
     * @param contentType the media type.
     * @param size the content length when known.
     * @param content opens the bytes for reading, once per send attempt.
     */
    public constructor(
        filename: String,
        contentType: String,
        size: Long? = null,
        content: () -> RawSource,
    ) : this(filename, contentType, suspendingOf(content), size)

    /**
     * Opens the bytes for reading.
     *
     * Each call yields a fresh source positioned at the start; the caller closes it.
     *
     * @return the content.
     */
    public suspend fun open(): RawSource = source()

    /**
     * The same content under another media type, still unread.
     *
     * @param contentType the media type to record.
     * @return the upload.
     */
    public fun withContentType(contentType: String): KmpFileUpload = KmpFileUpload(filename, contentType, source, size)

    public companion object {

        /**
         * A file whose content is reached by suspending, and not before the upload needs it.
         *
         * For platforms where bytes only arrive asynchronously — a browser file — and for any pick whose read should
         * wait for its turn: nothing is read, or held, until [open] runs.
         *
         * @param filename the name the server records.
         * @param contentType the media type.
         * @param size the content length when known.
         * @param content opens the bytes for reading, once per send attempt.
         * @return the upload.
         */
        public fun lazy(
            filename: String,
            contentType: String,
            size: Long? = null,
            content: suspend () -> RawSource,
        ): KmpFileUpload = KmpFileUpload(filename, contentType, content, size)

        /**
         * A file whose content is already in memory.
         *
         * For content small enough that holding it is already a decision the caller has made — a captured photo, a
         * short recording. Anything read from a file should supply a source instead, so it never has to be whole in
         * memory.
         *
         * @param filename the name the server records.
         * @param contentType the media type.
         * @param bytes the content.
         * @return the upload.
         */
        public fun ofBytes(filename: String, contentType: String, bytes: ByteArray): KmpFileUpload =
            KmpFileUpload(filename, contentType, bytes.size.toLong()) { Buffer().apply { write(bytes) } }

        private fun suspendingOf(content: () -> RawSource): suspend () -> RawSource = { content() }
    }
}

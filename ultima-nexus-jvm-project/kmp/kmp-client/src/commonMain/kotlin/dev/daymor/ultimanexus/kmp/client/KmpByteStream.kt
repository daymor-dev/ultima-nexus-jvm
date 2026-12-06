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

/**
 * A response body read incrementally rather than held in memory.
 *
 * The multiplatform peer of the JVM side's `InputStream`-based download: the carrier a generated client hands back for
 * a body that is not JSON. It exists so that a generated client never names a Ktor type — the transport is replaceable,
 * and a caller that pattern-matched on `ByteReadChannel` would pin the implementation the way the JSON path
 * deliberately does not.
 *
 * The contract is one method, [readChunk], because that is the smallest thing every engine on every target can honour.
 * Everything else — copying to a sink, collecting to an array when the size is known to be small — is built on top of
 * it rather than baked in.
 *
 * A stream is valid only inside the `sendForStream` block that produced it. Reading one afterwards fails, because the
 * connection it draws from is already released.
 *
 * ```kotlin
 * transport.sendForStream(request) { stream ->
 *     val buffer = ByteArray(64 * 1024)
 *     while (true) {
 *         val read = stream.readChunk(buffer)
 *         if (read <= 0) break
 *         sink.write(buffer, 0, read)
 *     }
 * }
 * ```
 */
public interface KmpByteStream {

    /**
     * The body's length in bytes when the server declared one.
     *
     * `null` when the response is chunked or the length is otherwise unknown, which is why a caller must never treat it
     * as a guarantee of how much [readChunk] will ultimately produce.
     */
    public val contentLength: Long?

    /** The body's declared media type, or `null` when the server named none. */
    public val contentType: String?

    /**
     * Reads the next bytes into [destination].
     *
     * @param destination the array to read into.
     * @param offset the index to start writing at.
     * @param length the maximum number of bytes to read.
     * @return the number of bytes read, or `-1` once the body is exhausted.
     */
    public suspend fun readChunk(destination: ByteArray, offset: Int = 0, length: Int = destination.size - offset): Int
}

/**
 * The chunk size a stream is drained in when the caller names none.
 *
 * Sized to move a large body in few enough reads to stay cheap, while staying small enough that several concurrent
 * transfers do not themselves become the memory problem streaming exists to avoid.
 */
public const val DEFAULT_STREAM_CHUNK_SIZE: Int = 64 * 1024

/**
 * Reads the whole stream, handing each chunk to [consume].
 *
 * The building block for writing a body to a file or a platform sink without ever holding more than one chunk. The
 * array passed to [consume] is reused between calls, so a consumer that needs to keep the bytes must copy them.
 *
 * @param bufferSize the size of the reusable buffer.
 * @param consume receives each chunk as an array and the count of valid bytes.
 * @return the total number of bytes read.
 */
public suspend inline fun KmpByteStream.consumeEachChunk(
    bufferSize: Int = DEFAULT_STREAM_CHUNK_SIZE,
    consume: (ByteArray, Int) -> Unit,
): Long {
    val buffer = ByteArray(bufferSize)
    var total = 0L
    while (true) {
        val read = readChunk(buffer)
        if (read <= 0) {
            break
        }
        consume(buffer, read)
        total += read
    }

    return total
}

/**
 * Collects the whole stream into a single array.
 *
 * Deliberately named for what it costs: it puts the entire body on the heap, which is the thing streaming exists to
 * avoid. Use it only for a body already known to be small — a thumbnail, a short document — and never for media.
 *
 * @return the body's bytes.
 */
public suspend fun KmpByteStream.readAllBytes(): ByteArray {
    val chunks = mutableListOf<ByteArray>()
    var total = 0
    consumeEachChunk { buffer, read ->
        chunks += buffer.copyOfRange(0, read)
        total += read
    }
    val result = ByteArray(total)
    var offset = 0
    for (chunk in chunks) {
        chunk.copyInto(result, offset)
        offset += chunk.size
    }

    return result
}

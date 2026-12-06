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

package dev.daymor.ultimanexus.jvm.infrastructure.file.local.reactive;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.AsynchronousFileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.concurrent.atomic.AtomicLong;

import org.jspecify.annotations.Nullable;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferFactory;
import org.springframework.core.io.buffer.DataBufferUtils;
import reactor.core.publisher.Flux;

import dev.daymor.ultimanexus.jvm.application.contract.file.ByteRange;

/**
 * Reads a stored file as a stream of buffers, whole or over a byte range.
 *
 * <p>
 * The read half of {@link ReactiveLocalFileStorage}, separated so the storage
 * class stays about storing and this one about the mechanics of getting bytes
 * off a file without blocking. Both paths emit {@link ByteBuffer} chunks the
 * caller consumes as they arrive, so a file of any size costs a buffer rather
 * than its own length in heap.
 * </p>
 *
 * {@snippet :
 *
 * final ReactiveFileReader reader = new ReactiveFileReader(new DefaultDataBufferFactory(), 8192);
 *
 * final Flux<ByteBuffer> chunks = reader.readRange(path, ByteRange.of(0L, 1023L));
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveLocalFileStorage
 * @since  0.9.0
 */
final class ReactiveFileReader {

    /** The media type reported when the file's own cannot be determined. */
    private static final String DEFAULT_CONTENT_TYPE = "application/octet-stream";

    /** Factory the read path allocates buffers through. */
    private final DataBufferFactory bufferFactory;

    /** Chunk size, in bytes, each read emits. */
    private final int chunkSize;

    /**
     * Creates a reader emitting chunks of the given size.
     *
     * @param bufferFactory the factory buffers are allocated through.
     * @param chunkSize     the size, in bytes, of each emitted chunk.
     */
    ReactiveFileReader(final DataBufferFactory bufferFactory, final int chunkSize) {

        this.bufferFactory = bufferFactory;
        this.chunkSize = chunkSize;
    }

    /**
     * Reads the whole file.
     *
     * @param  source the file to read.
     * @return        the file's bytes as a stream of chunks.
     */
    Flux<ByteBuffer> readWhole(final Path source) {

        return DataBufferUtils.read(source, bufferFactory, chunkSize).map(ReactiveFileReader::toByteBuffer);
    }

    /**
     * Reads the part of the file the range covers.
     *
     * <p>
     * Opens the file positioned at the range's first byte rather than reading
     * from the start and discarding, so the bytes before the range are never
     * touched.
     * </p>
     *
     * @param  source the file to read.
     * @param  range  the resolved byte interval wanted.
     * @return        the range's bytes as a stream of chunks.
     */
    Flux<ByteBuffer> readRange(final Path source, final ByteRange range) {

        return DataBufferUtils
            .readAsynchronousFileChannel(() -> AsynchronousFileChannel.open(source, StandardOpenOption.READ),
                range.firstByteOrStart(), bufferFactory, chunkSize)
            .map(ReactiveFileReader::toByteBuffer)
            .as(chunks -> takeAtMost(chunks, range.length()));
    }

    // The position-aware read starts in the right place but still runs to the end of the file,
    // so the trailing bytes are trimmed here.
    private static Flux<ByteBuffer> takeAtMost(final Flux<ByteBuffer> chunks, final long limit) {

        return Flux.defer(() -> {

            final AtomicLong remaining = new AtomicLong(limit);

            return chunks.map(chunk -> trimTo(chunk, remaining)).takeWhile(ByteBuffer::hasRemaining);
        });
    }

    // Cuts inside the chunk that crosses the boundary rather than dropping whole chunks, which is
    // what keeps an arbitrary range exact instead of rounded up to the read size. The counter is
    // confined to one subscriber because Flux.defer allocates it per subscription.
    private static ByteBuffer trimTo(final ByteBuffer chunk, final AtomicLong remaining) {

        final long room = remaining.get();

        if (room <= 0) {

            return ByteBuffer.allocate(0);
        }
        ByteBuffer emitted = chunk;

        if (chunk.remaining() > room) {

            emitted = chunk.slice(0, (int) room);
        }
        remaining.addAndGet(-emitted.remaining());

        return emitted;
    }

    /**
     * The file's media type, falling back when it cannot be determined.
     *
     * @param  path the file to probe.
     * @return      the media type, never {@code null}.
     */
    String contentTypeOf(final Path path) {

        try {

            final String probed = Files.probeContentType(path);

            if (probed == null) {

                return DEFAULT_CONTENT_TYPE;
            }

            return probed;
        } catch (final IOException exception) {

            return DEFAULT_CONTENT_TYPE;
        }
    }

    /**
     * The file's length, or {@code null} when it cannot be determined.
     *
     * @param  path the file to probe.
     * @return      the length in bytes, or {@code null}.
     */
    @Nullable
    Long sizeOf(final Path path) {

        try {

            return Files.size(path);
        } catch (final IOException exception) {

            return null;
        }
    }

    private static ByteBuffer toByteBuffer(final DataBuffer buffer) {

        final byte[] chunk = new byte[buffer.readableByteCount()];
        buffer.read(chunk);
        DataBufferUtils.release(buffer);

        return ByteBuffer.wrap(chunk);
    }
}

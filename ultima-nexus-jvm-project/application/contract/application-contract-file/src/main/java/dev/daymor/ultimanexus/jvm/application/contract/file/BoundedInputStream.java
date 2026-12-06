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

package dev.daymor.ultimanexus.jvm.application.contract.file;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * A stream that stops after a fixed number of bytes.
 *
 * <p>
 * The piece that turns a whole-object stream into a ranged one: the default
 * {@link FileStoragePort#retrieve(FileRef, ByteRange)} seeks to the range's
 * first byte and wraps the rest in this, so the caller sees exactly the
 * requested interval and no more. Reading stops at the limit even when the
 * underlying object continues, which is what keeps a ranged download from
 * spilling into the bytes that follow it.
 * </p>
 *
 * <p>
 * The bytes are never accumulated — each read is delegated straight through
 * with a shortened length — so a range of any size costs a buffer, not a copy
 * of the range. Closing this closes the stream underneath it.
 * </p>
 *
 * {@snippet :
 *
 * try (InputStream ranged = new BoundedInputStream(objectStream, 1024L)) {
 *
 *     ranged.transferTo(responseOutputStream);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FileStoragePort
 * @since  0.9.0
 */
public final class BoundedInputStream extends FilterInputStream {

    /** The number of bytes still allowed through. */
    private long remaining;

    /**
     * Wraps a stream so that at most {@code limit} bytes can be read from it.
     *
     * @param source the stream to bound, never {@code null}.
     * @param limit  the maximum number of bytes to let through.
     */
    public BoundedInputStream(final InputStream source, final long limit) {

        super(source);
        this.remaining = limit;
    }

    /**
     * Reads a single byte, or reports the end once the limit is reached.
     *
     * @return             the byte read, or {@code -1} at the limit or the end
     *                     of the underlying stream.
     * @throws IOException when the underlying stream cannot be read.
     */
    @Override
    public int read() throws IOException {

        if (remaining <= 0) {

            return -1;
        }
        final int value = super.read();

        if (value >= 0) {

            remaining--;
        }

        return value;
    }

    /**
     * Reads into part of an array, never past the limit.
     *
     * @param  buffer      the destination array.
     * @param  offset      the offset to write from.
     * @param  length      the maximum number of bytes to read.
     * @return             the number of bytes read, or {@code -1} at the limit
     *                     or the end of the underlying stream.
     * @throws IOException when the underlying stream cannot be read.
     */
    @Override
    public int read(final byte[] buffer, final int offset, final int length) throws IOException {

        if (remaining <= 0) {

            return -1;
        }
        final int read = super.read(buffer, offset, (int) Math.min(length, remaining));

        if (read > 0) {

            remaining -= read;
        }

        return read;
    }

    /**
     * Skips forward, never past the limit.
     *
     * @param  count       the number of bytes to skip.
     * @return             the number of bytes actually skipped.
     * @throws IOException when the underlying stream cannot be skipped.
     */
    @Override
    public long skip(final long count) throws IOException {

        final long skipped = super.skip(Math.min(count, remaining));
        remaining -= skipped;

        return skipped;
    }

    /**
     * The number of bytes readable without blocking, capped at the limit.
     *
     * @return             the available byte count.
     * @throws IOException when the underlying stream cannot be queried.
     */
    @Override
    public int available() throws IOException {

        return (int) Math.min(super.available(), remaining);
    }
}

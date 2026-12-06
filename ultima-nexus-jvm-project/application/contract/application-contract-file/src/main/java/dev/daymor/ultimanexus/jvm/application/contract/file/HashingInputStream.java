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
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * A stream that computes the SHA-256 of the bytes read through it.
 *
 * <p>
 * The piece that lets a file be identified by its content without a second read of it: the upload streams to
 * the object store through this, and once the store has consumed the stream the {@link #checksum()} is ready.
 * Every byte that leaves the stream, whether by {@code read} or by {@code skip}, is part of the digest, so the
 * checksum always describes what the consumer saw. Marking is unsupported, since a digest cannot rewind.
 * </p>
 *
 * {@snippet :
 *
 * HashingInputStream hashing = new HashingInputStream(upload.openStream());
 * storage.store(FileStorageRequest.of(bucket, key, contentType, hashing));
 * String checksum = hashing.checksum();
 * }
 *
 * @author Malcolm Rozé
 * @see    FileWrites#storeDeduplicated
 * @since  0.9.0
 */
public final class HashingInputStream extends FilterInputStream {

    /** The digest algorithm every checksum of the framework uses. */
    private static final String ALGORITHM = "SHA-256";

    /** The size of the buffer a skip is read through. */
    private static final int SKIP_BUFFER_SIZE = 8192;

    /** The stream feeding the digest, which every read of this stream goes through. */
    private final DigestInputStream hashed;

    /** How many bytes have been read. */
    private long consumed;

    /**
     * Wraps a stream so the bytes read from it are hashed.
     *
     * @param source the stream to hash, never {@code null}.
     */
    public HashingInputStream(final InputStream source) {

        this(new DigestInputStream(source, newDigest()));
    }

    private HashingInputStream(final DigestInputStream hashed) {

        super(hashed);
        this.hashed = hashed;
    }

    private static MessageDigest newDigest() {

        try {

            return MessageDigest.getInstance(ALGORITHM);
        } catch (final NoSuchAlgorithmException exception) {

            throw new IllegalStateException(ALGORITHM + " is required of every Java platform", exception);
        }
    }

    /**
     * Reads a single byte into the digest.
     *
     * @return             the byte read, or {@code -1} at the end of the stream.
     * @throws IOException when the underlying stream cannot be read.
     */
    @Override
    public int read() throws IOException {

        final int value = super.read();

        if (value >= 0) {

            consumed++;
        }

        return value;
    }

    /**
     * Reads into part of an array, hashing what was read.
     *
     * @param  buffer      the destination array.
     * @param  offset      the offset to write from.
     * @param  length      the maximum number of bytes to read.
     * @return             the number of bytes read, or {@code -1} at the end of the stream.
     * @throws IOException when the underlying stream cannot be read.
     */
    @Override
    public int read(final byte[] buffer, final int offset, final int length) throws IOException {

        final int read = super.read(buffer, offset, length);

        if (read > 0) {

            consumed += read;
        }

        return read;
    }

    /**
     * Skips bytes by reading them, so they are hashed like any other.
     *
     * @param  count       the number of bytes to skip.
     * @return             the number of bytes skipped.
     * @throws IOException when the underlying stream cannot be read.
     */
    @Override
    public long skip(final long count) throws IOException {

        final byte[] sink = new byte[(int) Math.min(SKIP_BUFFER_SIZE, Math.max(count, 0))];
        long skipped = 0;

        while (skipped < count) {

            final int read = read(sink, 0, (int) Math.min(sink.length, count - skipped));

            if (read < 0) {

                break;
            }
            skipped += read;
        }

        return skipped;
    }

    /**
     * Whether the stream can be marked.
     *
     * @return {@code false}: a digest cannot rewind.
     */
    @Override
    public boolean markSupported() {

        return false;
    }

    /**
     * Marking is ignored, since a digest cannot rewind.
     *
     * @param readLimit ignored.
     */
    @Override
    public void mark(final int readLimit) {

        // Unsupported: see markSupported()
    }

    /**
     * Rewinding is refused, since a digest cannot rewind.
     *
     * @throws IOException always.
     */
    @Override
    public void reset() throws IOException {

        throw new IOException("A hashing stream cannot be reset");
    }

    /**
     * How many bytes have been read through this stream.
     *
     * @return the byte count.
     */
    public long bytesRead() {

        return consumed;
    }

    /**
     * The SHA-256 of the bytes read so far, as lower-case hexadecimal.
     *
     * <p>
     * The checksum of the whole content once the stream has been read to its end.
     * </p>
     *
     * @return the 64-character checksum.
     */
    public String checksum() {

        try {

            return HexFormat.of().formatHex(((MessageDigest) hashed.getMessageDigest().clone()).digest());
        } catch (final CloneNotSupportedException exception) {

            throw new IllegalStateException("The SHA-256 digest of the platform cannot be copied", exception);
        }
    }
}

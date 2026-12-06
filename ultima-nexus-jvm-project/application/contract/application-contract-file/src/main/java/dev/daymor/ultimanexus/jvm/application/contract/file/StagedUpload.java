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

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.FileAttribute;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Objects;
import java.util.Set;

/**
 * A stored source file being staged on local disk, chunk by chunk, so a derivation can read it as a file instead of
 * the framework holding it whole in memory.
 *
 * <p>
 * The reactive derivation job receives the stored source as a stream of buffers; it writes each buffer here and,
 * once the last one is in, hands the derivation an {@link UploadedFile} that reads the staged file lazily. Peak
 * memory is one buffer, whatever the size of the track.
 * </p>
 *
 * <p>
 * <strong>Security.</strong> The file is created with {@code CREATE_NEW} and, where the file system has POSIX
 * permissions, owner read and write only, in the creation call itself rather than a later {@code chmod} (the race
 * CWE-377 describes): another local user can neither guess its name nor open it. The number of bytes is bounded by
 * the stored length, so a store that answers more than it recorded cannot fill the disk. {@link #close()} deletes the
 * file, is idempotent and is meant for {@code finally}, {@code try}-with-resources and a reactive cleanup alike, so
 * a failure or a cancellation leaves nothing behind. Nothing is registered for deletion at exit: that would hold
 * the name for the life of the JVM.
 * </p>
 *
 * {@snippet :
 *
 * try (StagedUpload staged = StagedUpload.begin("a.flac", "audio/flac", stored.size())) {
 *
 *     chunks.forEach(staged::write);
 *     UploadedFile upload = staged.finish();
 *
 *     return derivation.derive(upload);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    <a href="https://cwe.mitre.org/data/definitions/377.html">CWE-377, Insecure Temporary File</a>
 * @since  0.9.0
 */
public final class StagedUpload implements AutoCloseable {

    /** The prefix of the staged file's name. */
    private static final String PREFIX = "ultima-nexus-source-";

    /** The suffix of the staged file's name. */
    private static final String SUFFIX = ".part";

    /** The name shown in a size failure. */
    private static final String SIZE_MESSAGE = "The stored source ";

    /** The staged file's name as the upload reports it. */
    private final String filename;

    /** The media type the upload reports. */
    private final String contentType;

    /** The number of bytes the store recorded; no more are accepted. */
    private final long expectedSize;

    /** The staged file. */
    private final Path file;

    /** The channel the chunks are written to. */
    private final FileChannel channel;

    /** Whether the channel was closed, by {@link #finish()} or {@link #close()}. */
    private boolean sealed;

    /** How many bytes were written. */
    private long written;

    private StagedUpload(
        final String filename, final String contentType, final long expectedSize, final Path file,
        final FileChannel channel) {

        this.filename = filename;
        this.contentType = contentType;
        this.expectedSize = expectedSize;
        this.file = file;
        this.channel = channel;
    }

    /**
     * Starts staging a source of a known length.
     *
     * @param  filename             the source's name, reported by the staged upload.
     * @param  contentType          the source's media type.
     * @param  expectedSize         the number of bytes the store recorded for it; exactly this many must be written.
     * @return                      the staging, to be closed.
     * @throws UncheckedIOException when the private file cannot be created.
     */
    public static StagedUpload begin(final String filename, final String contentType, final long expectedSize) {

        Objects.requireNonNull(filename, "filename");
        Objects.requireNonNull(contentType, "contentType");

        if (expectedSize < 0) {

            throw new IllegalArgumentException("A stored size is not negative: " + expectedSize);
        }

        try {

            final Path file = Files.createTempFile(PREFIX, SUFFIX, ownerOnly());

            return new StagedUpload(filename, contentType, expectedSize, file, openOrDelete(file));
        } catch (final IOException failure) {

            throw new UncheckedIOException("Failed to create a private file to stage " + filename, failure);
        }
    }

    /**
     * Writes the next chunk of the source.
     *
     * @param  chunk                 the bytes, from their position to their limit.
     * @throws IllegalStateException when more bytes arrive than the store recorded, or after {@link #finish()}.
     * @throws UncheckedIOException  when the file cannot be written.
     */
    public void write(final ByteBuffer chunk) {

        if (sealed) {

            throw new IllegalStateException(SIZE_MESSAGE + filename + " is already staged or closed.");
        }

        if (written + chunk.remaining() > expectedSize) {

            throw new IllegalStateException(
                SIZE_MESSAGE + filename + " is longer than the " + expectedSize + " bytes the store recorded.");
        }

        try {

            while (chunk.hasRemaining()) {

                written += channel.write(chunk);
            }
        } catch (final IOException failure) {

            throw new UncheckedIOException("Failed to stage " + filename, failure);
        }
    }

    /**
     * Ends staging and returns the staged source as an upload that reads the file when asked.
     *
     * @return                       the upload; it is valid until {@link #close()}.
     * @throws IllegalStateException when fewer bytes arrived than the store recorded.
     * @throws UncheckedIOException  when the file cannot be closed.
     */
    public UploadedFile finish() {

        if (written != expectedSize) {

            throw new IllegalStateException(SIZE_MESSAGE
                + filename
                + " is shorter than the "
                + expectedSize
                + " bytes the store recorded: "
                + written);
        }
        seal();

        return new UploadedFile(filename, contentType, written, this::open);
    }

    /**
     * The staged file, for a test to inspect.
     *
     * @return the path.
     */
    public Path path() {

        return file;
    }

    /** Deletes the staged file. Idempotent. */
    @Override
    public void close() {

        try {

            seal();
        } catch (final UncheckedIOException ignored) {

            // The file is being thrown away: a channel that cannot flush loses nothing anyone wants.
        }

        try {

            Files.deleteIfExists(file);
        } catch (final IOException failure) {

            throw new UncheckedIOException("Failed to remove the staged file of " + filename, failure);
        }
    }

    private InputStream open() throws IOException {

        return Files.newInputStream(file);
    }

    private void seal() {

        if (!sealed) {

            sealed = true;

            try {

                channel.close();
            } catch (final IOException failure) {

                throw new UncheckedIOException("Failed to close the staged file of " + filename, failure);
            }
        }
    }

    private static FileChannel openOrDelete(final Path file) throws IOException {

        try {

            return FileChannel.open(file, StandardOpenOption.WRITE);
        } catch (final IOException failure) {

            Files.deleteIfExists(file);
            throw failure;
        }
    }

    private static FileAttribute<?>[] ownerOnly() {

        if (FileSystems.getDefault().supportedFileAttributeViews().contains("posix")) {

            final Set<PosixFilePermission> owner = PosixFilePermissions.fromString("rw-------");

            return new FileAttribute<?>[] {
                PosixFilePermissions.asFileAttribute(owner)
            };
        }

        return new FileAttribute<?>[0];
    }
}

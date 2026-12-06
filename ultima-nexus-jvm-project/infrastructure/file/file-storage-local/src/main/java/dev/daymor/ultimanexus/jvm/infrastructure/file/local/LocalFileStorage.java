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

package dev.daymor.ultimanexus.jvm.infrastructure.file.local;

import java.io.IOException;
import java.io.InputStream;
import java.nio.channels.Channels;
import java.nio.channels.SeekableByteChannel;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.application.contract.file.BoundedInputStream;
import dev.daymor.ultimanexus.jvm.application.contract.file.ByteRange;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileContent;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileInventorySource;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileRef;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStorageException;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStoragePort;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStorageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.file.StoredObjectNotFoundException;

/**
 * {@link FileStoragePort} backed by the local filesystem.
 *
 * <p>
 * The default file-storage backend. Objects live under a configured base
 * directory, one subdirectory per logical bucket, with the object key mapped
 * to a relative path beneath it. The upload stream is written to a sibling
 * temporary file and atomically moved into place, so a reader never observes a
 * half-written object, and reads stream straight off disk so a large object is
 * never buffered in the heap. Bucket and key are validated to stay within the
 * base directory, so a crafted key cannot escape the storage root. Any
 * {@link IOException} is translated into a {@link FileStorageException} so the
 * neutral contract never leaks an I/O type.
 * </p>
 *
 * {@snippet :
 *
 * FileStoragePort port = new LocalFileStorage(Path.of("/var/lib/app/files"));
 *
 * FileRef ref = port.store(FileStorageRequest.of("invoices", key, "application/pdf", uploadStream));
 * }
 *
 * @author Malcolm Rozé
 * @see    FileStoragePort
 * @since  0.9.0
 */
public final class LocalFileStorage implements FileStoragePort, FileInventorySource {

    /** The failure reason a missing object is reported with. */
    private static final String NOT_FOUND = "Object not found";

    /** Extension of the sibling temporary file written before an atomic move. */
    private static final String TEMP_SUFFIX = ".tmp";

    /** Fallback MIME type when the content type cannot be probed. */
    private static final String DEFAULT_CONTENT_TYPE = "application/octet-stream";

    /** Root directory every bucket subdirectory sits under. */
    private final Path baseDirectory;

    /**
     * Creates a backend rooted at the given base directory.
     *
     * @param baseDirectory the directory bucket subdirectories are created
     *                      under, never {@code null}.
     */
    public LocalFileStorage(final Path baseDirectory) {

        this.baseDirectory = Objects.requireNonNull(baseDirectory, "baseDirectory").toAbsolutePath().normalize();
    }

    @Override
    public FileRef store(final FileStorageRequest request) {

        final Path target = resolve(request.bucket(), request.key());
        final Path parent = target.getParent();

        if (parent == null) {

            throw new FileStorageException(failure("Resolved path has no parent", request.bucket(), request.key()));
        }
        final Path temp = target.resolveSibling(target.getFileName() + TEMP_SUFFIX);

        try (InputStream content = request.content()) {

            Files.createDirectories(parent);
            Files.copy(content, temp, StandardCopyOption.REPLACE_EXISTING);
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            return new FileRef(request.bucket(), request.key());
        } catch (final IOException exception) {

            deleteQuietly(temp);
            throw new FileStorageException(failure("Failed to store object", request.bucket(), request.key()),
                exception);
        }
    }

    @Override
    public FileContent retrieve(final FileRef ref) {

        final Path source = resolve(ref.bucket(), ref.key());

        try {

            final long size = Files.size(source);
            return new FileContent(Files.newInputStream(source), probeContentType(source), size);
        } catch (final NoSuchFileException exception) {

            throw new StoredObjectNotFoundException(failure(NOT_FOUND, ref.bucket(), ref.key()), exception);
        } catch (final IOException exception) {

            throw new FileStorageException(failure("Failed to read object", ref.bucket(), ref.key()), exception);
        }
    }

    /**
     * Opens part of the stored file by seeking straight to the range's first
     * byte.
     *
     * <p>
     * Overrides the port's read-and-discard default: a local file is seekable,
     * so the bytes before the range are never read at all. That is what makes
     * scrubbing to the middle of a long recording cost the same as playing
     * from its start.
     * </p>
     *
     * @param  ref                  the handle to the file.
     * @param  range                the resolved byte interval wanted.
     * @return                      the streamed content covering the range.
     * @throws FileStorageException when the file is missing or unreadable.
     */
    @Override
    public FileContent retrieve(final FileRef ref, final ByteRange range) {

        final Path source = resolve(ref.bucket(), ref.key());

        try {

            final SeekableByteChannel channel = Files.newByteChannel(source, StandardOpenOption.READ);
            channel.position(range.firstByteOrStart());

            return new FileContent(new BoundedInputStream(Channels.newInputStream(channel), range.length()),
                probeContentType(source), range.length());
        } catch (final NoSuchFileException exception) {

            throw new StoredObjectNotFoundException(failure(NOT_FOUND, ref.bucket(), ref.key()), exception);
        } catch (final IOException exception) {

            throw new FileStorageException(failure("Failed to read object range", ref.bucket(), ref.key()), exception);
        }
    }

    @Override
    public void delete(final FileRef ref) {

        try {

            Files.deleteIfExists(resolve(ref.bucket(), ref.key()));
        } catch (final IOException exception) {

            throw new FileStorageException(failure("Failed to delete object", ref.bucket(), ref.key()), exception);
        }
    }

    @Override
    public LocalFileInventory inventory() {

        return new LocalFileInventory(baseDirectory);
    }

    private Path resolve(final String bucket, final String key) {

        final Path resolved = baseDirectory.resolve(bucket).resolve(key).normalize();

        if (!resolved.startsWith(baseDirectory)) {

            throw new FileStorageException(failure("Resolved path escapes the storage root", bucket, key));
        }
        return resolved;
    }

    private static String failure(final String reason, final String bucket, final String key) {

        return reason + " (bucket '" + bucket + "', key '" + key + "')";
    }

    private static String probeContentType(final Path path) {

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

    private static void deleteQuietly(final Path path) {

        try {

            Files.deleteIfExists(path);
        } catch (final IOException ignored) {

            // Best-effort cleanup on the failure path; the original failure is already being thrown.
        }
    }
}

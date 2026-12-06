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
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Objects;
import java.util.concurrent.Flow;

import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferFactory;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.core.io.buffer.DefaultDataBufferFactory;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.file.ByteRange;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileInventorySource;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileRef;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStorageException;
import dev.daymor.ultimanexus.jvm.application.contract.file.ReactiveFileContent;
import dev.daymor.ultimanexus.jvm.application.contract.file.ReactiveFileStoragePort;
import dev.daymor.ultimanexus.jvm.application.contract.file.ReactiveFileStorageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.file.StoredObjectNotFoundException;
import dev.daymor.ultimanexus.jvm.infrastructure.file.local.LocalFileInventory;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * {@link ReactiveFileStoragePort} backed by the local filesystem.
 *
 * <p>
 * The reactive twin of {@code LocalFileStorage} and the default reactive
 * backend. Objects live under a configured base directory, one subdirectory
 * per logical bucket, with the object key mapped to a relative path beneath it.
 * Upload chunks are written to a sibling temporary file through a non-blocking
 * {@link java.nio.channels.AsynchronousFileChannel} and the file is atomically
 * moved into place once the stream completes, so a reader never observes a
 * half-written object and no chunk blocks the event loop. Reads stream straight
 * off disk through the same asynchronous channel, so a large object is never
 * buffered in the heap. Bucket and key are validated to stay within the base
 * directory, so a crafted key cannot escape the storage root. Reactor stays
 * confined to this backend: every method bridges its {@code Mono} / {@code Flux}
 * to the neutral {@link java.util.concurrent.Flow.Publisher} at the boundary.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveFileStoragePort port = new ReactiveLocalFileStorage(Path.of("/var/lib/app/files"));
 *
 * Flow.Publisher<FileRef> ref
 *     = port.store(ReactiveFileStorageRequest.of("invoices", key, "application/pdf", byteChunks));
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveFileStoragePort
 * @since  0.9.0
 */
public final class ReactiveLocalFileStorage implements ReactiveFileStoragePort, FileInventorySource {

    /** The failure reason a missing object is reported with. */
    private static final String NOT_FOUND = "Object not found";

    /** Extension of the sibling temporary file written before an atomic move. */
    private static final String TEMP_SUFFIX = ".tmp";

    /** Chunk size, in bytes, each read emits. */
    private static final int READ_CHUNK_SIZE = 8192;

    /** Root directory every bucket subdirectory sits under. */
    private final Path baseDirectory;

    /** Factory the read path allocates response buffers through. */
    private final DataBufferFactory bufferFactory;

    /** The read half, which turns a file into a stream of chunks. */
    private final ReactiveFileReader reader;

    /**
     * Creates a backend rooted at the given base directory.
     *
     * @param baseDirectory the directory bucket subdirectories are created
     *                      under, never {@code null}.
     */
    public ReactiveLocalFileStorage(final Path baseDirectory) {

        this.baseDirectory = Objects.requireNonNull(baseDirectory, "baseDirectory").toAbsolutePath().normalize();
        this.bufferFactory = new DefaultDataBufferFactory();
        this.reader = new ReactiveFileReader(bufferFactory, READ_CHUNK_SIZE);
    }

    @Override
    public Flow.Publisher<FileRef> store(final ReactiveFileStorageRequest request) {

        final Mono<FileRef> stored = Mono.fromCallable(() -> resolve(request.bucket(), request.key()))
            .flatMap(target -> writeToTemp(target, request))
            .onErrorMap(this::notAlready,
                exception -> storageException("Failed to store object", request.bucket(), request.key(), exception));

        return ReactorFlow.toFlow(stored);
    }

    @Override
    public Flow.Publisher<ReactiveFileContent> retrieve(final FileRef ref) {

        final Mono<ReactiveFileContent> content = Mono.fromCallable(() -> resolvedSource(ref))
            .map(this::readFrom)
            .onErrorMap(NoSuchFileException.class,
                exception -> missingException(NOT_FOUND, ref.bucket(), ref.key(), exception))
            .onErrorMap(this::notAlready,
                exception -> storageException("Failed to read object", ref.bucket(), ref.key(), exception));

        return ReactorFlow.toFlow(content);
    }

    /**
     * Opens part of the stored file by reading from the range's first byte.
     *
     * <p>
     * Seeks with the position-aware read rather than draining and discarding:
     * the bytes before the range are never read, which is what makes scrubbing
     * into a large object cost the same as reading from its start.
     * </p>
     *
     * @param  ref   the handle to the file.
     * @param  range the resolved byte interval wanted.
     * @return       a publisher emitting the content covering the range.
     */
    @Override
    public Flow.Publisher<ReactiveFileContent> retrieve(final FileRef ref, final ByteRange range) {

        final Mono<ReactiveFileContent> content = Mono.fromCallable(() -> resolvedSource(ref))
            .map(source -> readRangeFrom(source, range))
            .onErrorMap(NoSuchFileException.class,
                exception -> missingException(NOT_FOUND, ref.bucket(), ref.key(), exception))
            .onErrorMap(this::notAlready,
                exception -> storageException("Failed to read object range", ref.bucket(), ref.key(), exception));

        return ReactorFlow.toFlow(content);
    }

    @Override
    public Flow.Publisher<Void> delete(final FileRef ref) {

        final Mono<Void> deleted = Mono.fromCallable(() -> {

            Files.deleteIfExists(resolve(ref.bucket(), ref.key()));
            return true;
        })
            .onErrorMap(this::notAlready,
                exception -> storageException("Failed to delete object", ref.bucket(), ref.key(), exception))
            .then();

        return ReactorFlow.toFlow(deleted);
    }

    private Mono<FileRef> writeToTemp(final Path target, final ReactiveFileStorageRequest request) {

        final Path parent = target.getParent();

        if (parent == null) {

            return Mono.error(
                new FileStorageException(failure("Resolved path has no parent", request.bucket(), request.key())));
        }
        final Path temp = target.resolveSibling(target.getFileName() + TEMP_SUFFIX);
        final Flux<DataBuffer> buffers = ReactorFlow.toFlux(request.content()).map(bufferFactory::wrap);

        return Mono.fromCallable(() -> {

            Files.createDirectories(parent);
            return true;
        })
            .then(DataBufferUtils.write(buffers, temp, StandardOpenOption.CREATE, StandardOpenOption.WRITE,
                StandardOpenOption.TRUNCATE_EXISTING))
            .then(Mono.fromCallable(() -> {

                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                return new FileRef(request.bucket(), request.key());
            }))
            .doOnError(error -> deleteQuietly(temp));
    }

    private ReactiveFileContent readFrom(final Path source) {

        return new ReactiveFileContent(ReactorFlow.toFlow(reader.readWhole(source)), reader.contentTypeOf(source),
            reader.sizeOf(source));
    }

    private ReactiveFileContent readRangeFrom(final Path source, final ByteRange range) {

        return new ReactiveFileContent(ReactorFlow.toFlow(reader.readRange(source, range)),
            reader.contentTypeOf(source), range.length());
    }

    private Path resolvedSource(final FileRef ref) throws IOException {

        final Path source = resolve(ref.bucket(), ref.key());

        if (!Files.exists(source)) {

            throw new NoSuchFileException(source.toString());
        }
        return source;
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

    private boolean notAlready(final Throwable throwable) {

        return !(throwable instanceof FileStorageException);
    }

    private static StoredObjectNotFoundException missingException(
        final String reason, final String bucket, final String key, final Throwable cause) {

        return new StoredObjectNotFoundException(failure(reason, bucket, key), cause);
    }

    private static FileStorageException storageException(
        final String reason, final String bucket, final String key, final Throwable cause) {

        return new FileStorageException(failure(reason, bucket, key), cause);
    }

    private static String failure(final String reason, final String bucket, final String key) {

        return reason + " (bucket '" + bucket + "', key '" + key + "')";
    }

    private static void deleteQuietly(final Path path) {

        try {

            Files.deleteIfExists(path);
        } catch (final IOException ignored) {

            // Best-effort cleanup on the failure path; the original failure is already being propagated.
        }
    }
}

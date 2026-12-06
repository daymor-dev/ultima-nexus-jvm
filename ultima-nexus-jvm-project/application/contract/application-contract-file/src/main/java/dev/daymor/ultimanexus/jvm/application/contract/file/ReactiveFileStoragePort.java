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

import java.util.concurrent.Flow;

/**
 * Non-blocking outbound port the generated reactive multipart endpoints call
 * to store, read, and delete a file.
 *
 * <p>
 * The reactive twin of {@link FileStoragePort}: the single seam between the
 * framework's generated reactive (WebFlux) file-storage endpoints and whichever
 * object store is active. Every method returns a
 * {@link java.util.concurrent.Flow.Publisher} rather than a blocking value, and
 * content crosses the seam as a {@code Flow.Publisher} of
 * {@link java.nio.ByteBuffer} chunks in both directions, so a large file is
 * never held in the heap and no thread blocks on I/O — exactly as the reactive
 * R2DBC persistence adapter fulfils the reactive persistence ports without
 * blocking. The port stays vendor-neutral: no Reactor, no Spring, no concrete
 * store leaks through it, so a backend confines its reactive library to its own
 * module and bridges to this neutral publisher at the boundary.
 * </p>
 *
 * <p>
 * A {@link FileRef} names a logical bucket, not a filesystem path or a cloud
 * URL; the active backend resolves the bucket to a concrete location from
 * configuration. The framework ships a reactive local-filesystem backend and a
 * reactive S3-compatible backend; an application supplies its own by
 * implementing this port.
 * </p>
 *
 * {@snippet :
 * ReactiveFileStoragePort port = ...;
 *
 * Flow.Publisher<FileRef> stored
 *     = port.store(ReactiveFileStorageRequest.of("invoices", key, "application/pdf", byteChunks));
 *
 * Flow.Publisher<ReactiveFileContent> download = port.retrieve(ref);
 *
 * Flow.Publisher<Void> deleted = port.delete(ref);
 * }
 *
 * @author Malcolm Rozé
 * @see    FileStoragePort
 * @see    ReactiveFileStorageRequest
 * @see    ReactiveFileContent
 * @since  0.9.0
 */
public interface ReactiveFileStoragePort {

    /**
     * Stores the request's streamed content and emits a handle to it.
     *
     * @param  request the object to store, never {@code null}; its content
     *                 publisher is consumed.
     * @return         a publisher emitting the handle to the stored object once
     *                 the upload completes, never {@code null}; it signals
     *                 {@link FileStorageException} when the object cannot be
     *                 written.
     */
    Flow.Publisher<FileRef> store(ReactiveFileStorageRequest request);

    /**
     * Opens the stored object for streamed reading.
     *
     * @param  ref the handle to the object, never {@code null}.
     * @return     a publisher emitting the streamed content, never
     *             {@code null}; it signals {@link FileStorageException} when the
     *             object is missing or cannot be read.
     */
    Flow.Publisher<ReactiveFileContent> retrieve(FileRef ref);

    /**
     * Opens part of the stored object for streamed reading.
     *
     * <p>
     * The reactive peer of {@link FileStoragePort#retrieve(FileRef,
     * ByteRange)}, and the seam that makes seeking cheap on the reactive
     * stack: a backend that can position itself reads only the requested
     * bytes, so jumping into the middle of a large object never transfers
     * what precedes it.
     * </p>
     *
     * <p>
     * There is deliberately no default implementation. A range applied after
     * the fact would mean draining and discarding the leading bytes of a
     * publisher, which on this stack costs the very I/O the range exists to
     * avoid; every reactive backend implements the seek itself.
     * </p>
     *
     * @param  ref   the handle to the object, never {@code null}.
     * @param  range the resolved byte interval wanted, never {@code null};
     *               both bounds must be set.
     * @return       a publisher emitting the streamed content covering the
     *               range, never {@code null}; it signals
     *               {@link FileStorageException} when the object is missing or
     *               cannot be read.
     */
    Flow.Publisher<ReactiveFileContent> retrieve(FileRef ref, ByteRange range);

    /**
     * Deletes the stored object.
     *
     * <p>
     * Deleting an object that does not exist is a no-op, so the operation is
     * idempotent.
     * </p>
     *
     * @param  ref the handle to the object, never {@code null}.
     * @return     a publisher that completes once the object is deleted, never
     *             {@code null}; it signals {@link FileStorageException} when the
     *             object cannot be deleted.
     */
    Flow.Publisher<Void> delete(FileRef ref);
}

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

/**
 * Outbound port the generated multipart endpoints call to store, read,
 * and delete a file.
 *
 * <p>
 * The single seam between the framework's generated file-storage endpoints
 * and whichever object store is active. The default implementation writes to
 * the local filesystem; alternative backends (an S3-compatible cloud store, a
 * database blob store) implement the same port. The generated endpoints depend
 * only on this port, so swapping the backend never touches generated code —
 * exactly as {@code HttpClientPort} decouples the HTTP output adapter from its
 * client.
 * </p>
 *
 * <p>
 * A {@link FileRef} names a logical bucket, not a filesystem path or a cloud
 * URL; the active backend resolves the bucket to a concrete location from
 * configuration. Content crosses the seam as an {@link java.io.InputStream} in
 * both directions, so a large file is never held in the heap.
 * </p>
 *
 * {@snippet :
 * FileStoragePort fileStoragePort = ...;
 * FileRef ref = fileStoragePort.store(FileStorageRequest.of("invoices", key, "application/pdf", uploadStream));
 *
 * try (FileContent content = fileStoragePort.retrieve(ref)) {
 *
 *     content.content().transferTo(out);
 * }
 * fileStoragePort.delete(ref);
 * }
 *
 * @author Malcolm Rozé
 * @see    FileStorageRequest
 * @see    FileRef
 * @see    FileContent
 * @since  0.9.0
 */
public interface FileStoragePort {

    /**
     * Stores the request's content and returns a handle to it.
     *
     * @param  request              the object to store, never {@code null};
     *                              its content stream is consumed and closed.
     * @return                      a handle to the stored object, never
     *                              {@code null}.
     * @throws FileStorageException when the object cannot be written.
     */
    FileRef store(FileStorageRequest request);

    /**
     * Opens the stored object for reading.
     *
     * @param  ref                  the handle to the object, never
     *                              {@code null}.
     * @return                      the streamed content, never {@code null};
     *                              the caller closes it.
     * @throws FileStorageException when the object is missing or cannot be
     *                              read.
     */
    FileContent retrieve(FileRef ref);

    /**
     * Opens part of the stored object for reading.
     *
     * <p>
     * The seam that makes seeking in a large object cheap: a backend that can
     * position itself (a local file seeking its channel, an object store
     * speaking its own range protocol) reads only the requested bytes, so a
     * player jumping to the middle of a long recording never transfers what
     * precedes it. The returned content's {@code size} is the length of the
     * range, not of the whole object.
     * </p>
     *
     * <p>
     * There is deliberately no default implementation. Reading from the start
     * and discarding the leading bytes would satisfy the signature while
     * costing exactly the I/O the range exists to avoid, and a backend
     * inheriting that silently would look range-capable while being anything
     * but. Implementing the seek is the point of the method.
     * </p>
     *
     * @param  ref                  the handle to the object, never
     *                              {@code null}.
     * @param  range                the resolved byte interval wanted, never
     *                              {@code null}; both bounds must be set.
     * @return                      the streamed content covering the range,
     *                              never {@code null}; the caller closes it.
     * @throws FileStorageException when the object is missing or cannot be
     *                              read.
     */
    FileContent retrieve(FileRef ref, ByteRange range);

    /**
     * Deletes the stored object.
     *
     * <p>
     * Deleting an object that does not exist is a no-op, so the operation is
     * idempotent.
     * </p>
     *
     * @param  ref                  the handle to the object, never
     *                              {@code null}.
     * @throws FileStorageException when the object cannot be deleted.
     */
    void delete(FileRef ref);
}

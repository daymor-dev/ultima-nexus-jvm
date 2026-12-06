/*
 * Copyright (C) 2026 daymor.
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

import java.util.Optional;
import java.util.stream.Stream;

/**
 * Outbound port that lets an administrator see, and remove, what a store holds, whichever backend it is.
 *
 * <p>
 * {@link FileStoragePort} can only address an object whose key the caller already knows. Finding the objects no
 * record refers to (the leftover of an upload that never recorded its row, or of a database restored under the
 * store) needs the opposite direction, which is what this port offers: list a bucket, look at one object, remove
 * one. The local filesystem and the S3-compatible backends implement it beside their storage port, so a
 * reconciliation works the same on every backend and never touches a path.
 * </p>
 *
 * <p>
 * A listing is lazy: a bucket of millions of objects is read page by page and never held in the heap, so the
 * caller closes the stream. Nothing here follows a symbolic link out of the store, and a key that cannot name an
 * object of the bucket (one that climbs out of it) names nothing.
 * </p>
 *
 * {@snippet :
 *
 * try (Stream<StoredObject> objects = inventory.list("invoices")) {
 *
 *     objects.filter(object -> !isReferenced(object.key()))
 *         .forEach(object -> inventory.remove("invoices", object.key()));
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FileStoragePort
 * @see    StoredObject
 * @since  0.9.0
 */
public interface FileInventoryPort {

    /**
     * Lists the objects of a bucket, in no particular order.
     *
     * @param  bucket               the logical bucket, never {@code null}.
     * @return                      the objects, read lazily; an unknown bucket lists nothing. The caller closes the
     *                              stream.
     * @throws FileStorageException when the bucket cannot be read.
     */
    Stream<StoredObject> list(String bucket);

    /**
     * Describes one object.
     *
     * @param  bucket               the logical bucket, never {@code null}.
     * @param  key                  the object's key, never {@code null}.
     * @return                      the object, or empty when it does not exist (or the key cannot name an object of
     *                              the bucket).
     * @throws FileStorageException when the object cannot be read for a reason other than being absent.
     */
    Optional<StoredObject> stat(String bucket, String key);

    /**
     * Removes one object.
     *
     * <p>
     * Removing an object that does not exist is a no-op. This is the destructive half of a reconciliation and
     * is called only for objects the caller has just proven unreferenced.
     * </p>
     *
     * @param  bucket               the logical bucket, never {@code null}.
     * @param  key                  the object's key, never {@code null}.
     * @throws FileStorageException when the object cannot be removed.
     */
    void remove(String bucket, String key);
}

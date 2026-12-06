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

import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The writes one non-blocking attachment operation made, so a failure part-way can take them back.
 *
 * <p>
 * The reactive peer of {@link FileWrites}. A non-blocking operation is one chain of steps that may each
 * run on a different thread, so what it wrote is recorded here — each object before it is written, each
 * row once inserted — and a failing chain removes {@link #rowsNewestFirst() the rows} and then
 * {@link #objects() the objects}. The identifiers of the rows written are also what an attachment holding
 * one file keeps when it removes the files it replaced.
 * </p>
 *
 * <p>
 * Thread-safe, because the steps of a chain are not bound to one thread; one instance per operation.
 * </p>
 *
 * {@snippet :
 *
 * AttachmentWriteLog log = new AttachmentWriteLog();
 * FileRef object = log.object(BUCKET, key);
 *
 * return ReactorFlow.toFlux(fileStoragePort.store(request))
 *     .then(Mono.defer(() -> template.insert(row)))
 *     .map(inserted -> log.row(inserted.getId(), inserted));
 * }
 *
 * @author Malcolm Rozé
 * @see    FileWrites
 * @since  0.9.0
 */
public final class AttachmentWriteLog {

    /** The objects written so far, in writing order. */
    private final List<FileRef> written = new CopyOnWriteArrayList<>();

    /** The rows inserted so far, newest first. */
    private final Deque<Object> inserted = new ConcurrentLinkedDeque<>();

    /** The references taken on shared objects so far, in the order they were taken. */
    private final List<HeldReference> held = new CopyOnWriteArrayList<>();

    /** The identifiers of the rows inserted so far. */
    private final Set<UUID> insertedIds = ConcurrentHashMap.newKeySet();

    /**
     * Records an object about to be written.
     *
     * <p>
     * Recorded before the write, so a write that fails part-way still has its partial object removed;
     * removing an object that was never written is a no-op.
     * </p>
     *
     * @param  bucket the bucket the object is written into.
     * @param  key    the object's key.
     * @return        the handle to the object.
     */
    public FileRef object(final String bucket, final String key) {

        final FileRef object = new FileRef(bucket, key);
        written.add(object);

        return object;
    }

    /**
     * Records the reference an upload took on the object holding its content.
     *
     * <p>
     * The object the upload wrote under its candidate key is no longer the upload's to delete: it may be the one
     * every file with this content shares, or it may have been dropped as a duplicate of one that exists. The
     * candidate leaves {@link #objects()}, and the undo gives the reference back and deletes the shared object only
     * if that was the last one.
     * </p>
     *
     * @param  checksum  the content's checksum.
     * @param  shared    the object holding the content.
     * @param  candidate the object the upload wrote, which the claim made the ledger's or dropped.
     * @return           the handle to the shared object.
     */
    public FileRef hold(final String checksum, final FileRef shared, final FileRef candidate) {

        written.remove(candidate);
        held.add(new HeldReference(checksum, shared));

        return shared;
    }

    /**
     * Records an inserted row.
     *
     * @param  <T> the row type.
     * @param  id  the row's identifier.
     * @param  row the row as inserted.
     * @return     the same row.
     */
    public <T> T row(final UUID id, final T row) {

        inserted.push(row);
        insertedIds.add(id);

        return row;
    }

    /**
     * Returns the rows inserted so far, newest first — the order to remove them in.
     *
     * @return the rows.
     */
    public List<Object> rowsNewestFirst() {

        return List.copyOf(new ArrayList<>(inserted));
    }

    /**
     * Returns the objects written so far, in writing order.
     *
     * @return the objects.
     */
    public List<FileRef> objects() {

        return List.copyOf(written);
    }

    /**
     * Returns the references taken on shared objects so far, in the order they were taken.
     *
     * @return the references, each to give back on undo.
     */
    public List<HeldReference> references() {

        return List.copyOf(held);
    }

    /**
     * Returns the identifiers of the rows inserted so far.
     *
     * @return the identifiers.
     */
    public Set<UUID> kept() {

        return Set.copyOf(insertedIds);
    }

    /**
     * A reference an upload took on a shared object.
     *
     * @param checksum the content's checksum.
     * @param object   the object holding the content.
     */
    public record HeldReference(String checksum, FileRef object) {}
}

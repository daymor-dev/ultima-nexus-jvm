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
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

/**
 * The writes one attachment operation made, so a failure part-way can take every one of them back.
 *
 * <p>
 * Storing an attachment is several writes to two stores that share no transaction: the object, its
 * row, then every derived file and its row. Each is recorded here as it is made. When a later one
 * fails, the {@link #undoSteps()} remove the rows newest first and then the objects, so what stays
 * behind is exactly what was there before — an object with no row would be unreachable for ever, and a
 * row with no object would fail every download.
 * </p>
 *
 * <p>
 * Used by the generated blocking attachment service; one instance per operation, never shared between
 * threads.
 * </p>
 *
 * {@snippet :
 *
 * FileWrites writes = new FileWrites();
 *
 * try {
 *
 *     String key = writes.store(fileStoragePort, BUCKET, upload);
 *     return writes.record(
 *         () -> repository.save(new TrackFileEntity(id, key, upload.filename(), upload.contentType(), upload.size())),
 *         repository::delete);
 * } catch (RuntimeException exception) {
 *
 *     for (Runnable step: writes.undoSteps()) {
 *
 *         step.run(); // each in its own try, adding a failure to exception as suppressed
 *     }
 *     throw exception;
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FileStoragePort
 * @since  0.9.0
 */
public final class FileWrites {

    /** Opens the message of a file that could not be read while it was stored. */
    private static final String UNREADABLE = "Failed to read the file stored as ";

    /** Separates the generated identifier from the filename in a storage key. */
    private static final String KEY_SEPARATOR = "-";

    /** What every key starts with: the tenant's prefix, empty for an entity no tenant owns. */
    private final String keyPrefix;

    /** How to remove each object written so far, in writing order. */
    private final List<Runnable> objectRemovals = new ArrayList<>();

    /** How to remove each row recorded so far, newest first. */
    private final Deque<Runnable> rowRemovals = new ArrayDeque<>();

    /**
     * Creates the record of an operation on files no tenant owns: keys carry no prefix.
     */
    public FileWrites() {

        this(null);
    }

    /**
     * Creates the record of an operation on the files of one tenant.
     *
     * <p>
     * Every key the operation writes starts with {@link TenantObjectKey#prefixOf(String) the tenant's prefix}, so the
     * objects of two tenants never share a key, a directory or a deduplicated object.
     * </p>
     *
     * {@snippet :
     *
     * FileWrites writes = new FileWrites(tenantContext.requireTenantId());
     * }
     *
     * @param tenant the tenant owning the files, {@code null} when no tenant owns them.
     */
    public FileWrites(final @Nullable String tenant) {

        if (tenant == null) {

            this.keyPrefix = "";
        } else {

            this.keyPrefix = TenantObjectKey.prefixOf(tenant);
        }
    }

    /**
     * Stores a file under a new key and records the object.
     *
     * <p>
     * The object is recorded before it is written, so a store that fails part-way still has its partial
     * object removed on undo; removing an object that was never written is a no-op.
     * </p>
     *
     * @param  storage              where the object is written and, on undo, removed from.
     * @param  bucket               the bucket to write into.
     * @param  file                 the file to write.
     * @return                      the key the object was stored under.
     * @throws UncheckedIOException when the file's content cannot be opened.
     */
    public String store(final FileStoragePort storage, final String bucket, final UploadedFile file) {

        final String key = newKey(file);
        final FileRef object = new FileRef(bucket, key);
        objectRemovals.add(() -> storage.delete(object));

        try (InputStream content = file.source().open()) {

            storage.store(new FileStorageRequest(bucket, key, file.contentType(), content, file.size()));
        } catch (final IOException exception) {

            throw new UncheckedIOException(UNREADABLE + key, exception);
        }

        return key;
    }

    /**
     * Stores an upload by its content: the bytes are written once however many files carry them.
     *
     * <p>
     * The upload streams to the store through a {@link HashingInputStream}, so its checksum is known the moment
     * the store has consumed it and the bytes are never read a second time. The ledger then settles which
     * object holds that content ({@link ContentBlobs#claim}): when the content is new the object just written
     * is kept; when an object already holds it the one just written is deleted and the existing one is shared.
     * Either way the file takes a reference, and undoing the writes gives it back — deleting the object only
     * when no other file uses it.
     * </p>
     *
     * {@snippet :
     *
     * StoredContent stored = writes.storeDeduplicated(fileStoragePort, BUCKET, upload, blobs);
     * }
     *
     * @param  storage the store to write to.
     * @param  bucket  the bucket to write to.
     * @param  file    the upload.
     * @param  blobs   the attachment's ledger of shared objects.
     * @return         the key of the object holding the bytes and the bytes' checksum.
     */
    public StoredContent storeDeduplicated(
        final FileStoragePort storage, final String bucket, final UploadedFile file, final ContentBlobs blobs) {

        final String candidateKey = newKey(file);
        final String checksum = storeHashed(storage, bucket, candidateKey, file);
        final BlobClaim claim = claim(storage, new FileRef(bucket, candidateKey), checksum, blobs);
        final FileRef object = new FileRef(bucket, claim.storageKey());
        objectRemovals.add(() -> {

            if (blobs.release(checksum)) {

                storage.delete(object);
            }
        });

        return new StoredContent(claim.storageKey(), checksum);
    }

    // A failed write leaves no partial object behind: the removal runs whatever interrupted the write.
    private static String storeHashed(
        final FileStoragePort storage, final String bucket, final String key, final UploadedFile file) {

        boolean written = false;

        try (HashingInputStream content = new HashingInputStream(file.source().open())) {

            storage.store(new FileStorageRequest(bucket, key, file.contentType(), content, file.size()));
            written = true;

            return content.checksum();
        } catch (final IOException exception) {

            throw new UncheckedIOException(UNREADABLE + key, exception);
        } finally {

            if (!written) {

                storage.delete(new FileRef(bucket, key));
            }
        }
    }

    // The candidate object is deleted at once when an existing object already holds the content, and a
    // failure to delete it gives the reference back: the upload fails, and nothing is left counting it.
    private static BlobClaim claim(
        final FileStoragePort storage, final FileRef candidate, final String checksum, final ContentBlobs blobs) {

        final BlobClaim claim;
        boolean claimed = false;

        try {

            claim = blobs.claim(checksum, candidate.key());
            claimed = true;
        } finally {

            if (!claimed) {

                storage.delete(candidate);
            }
        }

        if (!claim.created()) {

            discardDuplicate(storage, candidate, checksum, blobs);
        }

        return claim;
    }

    private static void discardDuplicate(
        final FileStoragePort storage, final FileRef candidate, final String checksum, final ContentBlobs blobs) {

        boolean discarded = false;

        try {

            storage.delete(candidate);
            discarded = true;
        } finally {

            if (!discarded) {

                blobs.release(checksum);
            }
        }
    }

    private String newKey(final UploadedFile file) {

        return keyPrefix + UUID.randomUUID() + KEY_SEPARATOR + file.filename();
    }

    /**
     * Inserts a row and records how to remove it.
     *
     * @param  <T>     the row type.
     * @param  insert  inserts the row and returns it as persisted.
     * @param  removal removes that row again.
     * @return         the persisted row.
     */
    public <T> T record(final Supplier<T> insert, final Consumer<? super T> removal) {

        final T row = insert.get();
        rowRemovals.push(() -> removal.accept(row));

        return row;
    }

    /**
     * Returns the steps that take back every write recorded so far, in the order to run them.
     *
     * <p>
     * Rows first, newest first, then objects in writing order. The caller runs each step whatever the
     * previous one did, and attaches a step's failure to the one that interrupted the operation as
     * suppressed, so the operation's own failure is still what its caller learns.
     * </p>
     *
     * @return the undo steps; empty when nothing was written.
     */
    public List<Runnable> undoSteps() {

        final List<Runnable> steps = new ArrayList<>(rowRemovals);
        steps.addAll(objectRemovals);

        return List.copyOf(steps);
    }
}

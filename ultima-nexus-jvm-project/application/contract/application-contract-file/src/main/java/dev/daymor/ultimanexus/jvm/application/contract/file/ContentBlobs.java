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

import java.util.Optional;

import org.jspecify.annotations.Nullable;

/**
 * The ledger of an attachment's stored objects, counting the files that share each one.
 *
 * <p>
 * An attachment declaring {@code dedupe = CHECKSUM} keeps one object per distinct content. This ledger holds,
 * per checksum, the key of that object and how many files reference it. Its five primitives are each a single
 * atomic statement of the store the ledger lives in, and the rules built on them are what keep concurrent
 * uploads and removals correct:
 * </p>
 * <ul>
 * <li>{@link #claim} makes a unique key on the checksum the arbiter: of two uploads of the same bytes racing,
 * one {@link #create creates} the blob and the other {@link #acquire acquires} a reference on it, so one object
 * and two references result however they interleave.</li>
 * <li>{@link #release} decrements the count and removes the blob only when nothing references it any more; a
 * claim arriving between the two statements finds the count above zero and the blob is kept.</li>
 * </ul>
 *
 * <p>
 * A blob dropped is dropped before its object is deleted, and a later claim of the same content stores a new
 * object under a key of its own, so the deletion of the old object can never remove the new one.
 * </p>
 *
 * {@snippet :
 *
 * BlobClaim claim = blobs.claim(checksum, candidateKey);
 *
 * boolean unused = blobs.release(checksum);
 *
 * if (unused) {
 *
 *     storage.delete(new FileRef(bucket, storageKey));
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FileWrites#storeDeduplicated
 * @since  0.9.0
 */
public interface ContentBlobs {

    /** How many times a claim retries after the blob it found was dropped before it could be acquired. */
    int CLAIM_ATTEMPTS = 8;

    /**
     * Registers a blob with one reference when the content has none yet.
     *
     * @param  checksum   the content's checksum.
     * @param  storageKey the key of the object holding the content.
     * @return            {@code true} when the blob was created, {@code false} when one already existed.
     */
    boolean create(String checksum, String storageKey);

    /**
     * Adds a reference to an existing blob.
     *
     * @param  checksum the content's checksum.
     * @return          {@code true} when the blob existed and now has one more reference.
     */
    boolean acquire(String checksum);

    /**
     * Reads the key of the object holding the content.
     *
     * @param  checksum the content's checksum.
     * @return          the key, empty when no blob exists.
     */
    Optional<String> storageKeyOf(String checksum);

    /**
     * Removes one reference from a blob.
     *
     * @param checksum the content's checksum.
     */
    void decrement(String checksum);

    /**
     * Removes the blob when no file references it.
     *
     * @param  checksum the content's checksum.
     * @return          {@code true} when the blob was removed, so its object is no longer used.
     */
    boolean dropIfUnreferenced(String checksum);

    /**
     * Settles which object holds the content and takes a reference on it.
     *
     * @param  checksum     the content's checksum.
     * @param  candidateKey the key of the object this caller just stored, kept only when no object holds the
     *                      content yet.
     * @return              the object holding the content, and whether it is the candidate.
     */
    default BlobClaim claim(final String checksum, final String candidateKey) {

        for (int attempt = 0; attempt < CLAIM_ATTEMPTS; attempt++) {

            if (create(checksum, candidateKey)) {

                return new BlobClaim(candidateKey, true);
            }

            if (acquire(checksum)) {

                return new BlobClaim(storageKeyOf(checksum).orElseThrow(), false);
            }
        }
        throw new FileStorageException(
            "Could not settle which object holds the content " + checksum + " after " + CLAIM_ATTEMPTS + " attempts");
    }

    /**
     * Gives back one reference on the content of a file that is going away.
     *
     * @param  checksum the removed file's checksum; {@code null} for a file stored before the attachment
     *                  deduplicated, whose object is its own.
     * @return          {@code true} when the file's object is not used by any other file and must be deleted.
     */
    default boolean release(final @Nullable String checksum) {

        if (checksum == null) {

            return true;
        }
        decrement(checksum);

        return dropIfUnreferenced(checksum);
    }
}

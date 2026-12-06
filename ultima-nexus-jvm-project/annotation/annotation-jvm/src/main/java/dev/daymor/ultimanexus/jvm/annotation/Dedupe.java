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

package dev.daymor.ultimanexus.jvm.annotation;

/**
 * Whether the files of a {@link StoreFile} attachment that carry identical bytes share one stored object.
 *
 * <p>
 * {@link #NONE} stores every upload as an object of its own. {@link #CHECKSUM} identifies an upload by the
 * SHA-256 of its bytes, computed while the upload streams to the object store, so nothing is read a second time:
 * identical content is stored once, every file carrying it references that one object, and the checksum is
 * exposed on the file's metadata. Deleting or replacing a file gives its reference back, and the object is
 * removed only when no file references it any more.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @StoreFile(name = "audio", contentTypes = "audio/*", maxSize = "200MB", dedupe = Dedupe.CHECKSUM)
 * public record Track(@Nullable UUID id, String title) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    StoreFile#dedupe()
 * @since  0.9.0
 */
public enum Dedupe {

    /** Every upload is stored as an object of its own. The default. */
    NONE,

    /**
     * Uploads with identical bytes share one stored object, identified by their SHA-256.
     *
     * <p>
     * The attachment gains a ledger table counting the files that reference each object, and its file table
     * gains a nullable {@code content_hash} column; files stored before the attachment deduplicated keep
     * working, each with an object of its own. Valid on an uploaded attachment, not on a derived one.
     * </p>
     */
    CHECKSUM
}

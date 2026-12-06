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

import java.util.Objects;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * One attachment as a client sees it, listed under the record that owns it.
 *
 * <p>
 * Deliberately not {@link FileRef}: that names the bucket and the storage key,
 * which are the backend's own coordinates. Publishing them would tell a client
 * where the bytes physically live and let it address them directly, so a
 * listing carries the file's identity and its describable properties instead —
 * the {@code id} is what the download and delete endpoints accept.
 * </p>
 *
 * <p>
 * {@code contentType} is what was recorded at upload, and {@code size} the
 * length stored with it. Both describe the attachment well enough for a UI to
 * choose how to present it — an image preview, an audio player, a download
 * link — without fetching a byte of content.
 * </p>
 *
 * {@snippet :
 *
 * List<StoredFile> attachments = client.listFiles(recordId);
 *
 * for (final StoredFile file: attachments) {
 *
 *     if (file.contentType().startsWith("audio/")) {
 *
 *         play(file.id());
 *     }
 * }
 * }
 *
 * @param  id          the attachment's identity, accepted by the download and
 *                     delete endpoints.
 * @param  filename    the name recorded when the file was uploaded.
 * @param  contentType the media type recorded when the file was uploaded.
 * @param  size        the stored length in bytes.
 * @param  checksum    the SHA-256 of the stored bytes as lower-case hexadecimal, when the attachment identifies
 *                     files by their content; {@code null} otherwise, and for a file stored before it did.
 * @param  ownerId     the owner's id as text, when the listing covers several owners at once and must say which
 *                     one a file belongs to; {@code null} in the listing of a single owner.
 * @author             Malcolm Rozé
 * @see                FileStoragePort
 * @since              0.9.0
 */
public record StoredFile(
    UUID id, String filename, String contentType, long size, @Nullable String checksum, @Nullable String ownerId) {

    /**
     * Canonical constructor enforcing a described attachment.
     *
     * @param id          the attachment's identity.
     * @param filename    the recorded name.
     * @param contentType the recorded media type.
     * @param size        the stored length in bytes.
     * @param checksum    the SHA-256 of the stored bytes, or {@code null} when none is recorded.
     * @param ownerId     the owner's id as text, or {@code null} when the listing is of one owner.
     */
    public StoredFile {

        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(filename, "filename");
        Objects.requireNonNull(contentType, "contentType");
    }

    /**
     * Describes a file listed under one owner, with or without a checksum.
     *
     * @param id          the attachment's identity.
     * @param filename    the recorded name.
     * @param contentType the recorded media type.
     * @param size        the stored length in bytes.
     * @param checksum    the SHA-256 of the stored bytes, or {@code null} when none is recorded.
     */
    public StoredFile(
        final UUID id, final String filename, final String contentType, final long size,
        final @Nullable String checksum) {

        this(id, filename, contentType, size, checksum, null);
    }

    /**
     * Describes a file whose content is not identified by a checksum.
     *
     * @param id          the attachment's identity.
     * @param filename    the recorded name.
     * @param contentType the recorded media type.
     * @param size        the stored length in bytes.
     */
    public StoredFile(final UUID id, final String filename, final String contentType, final long size) {

        this(id, filename, contentType, size, null, null);
    }

    /**
     * This file, labelled with the owner it belongs to, for a listing that spans several owners.
     *
     * @param  owner the owner's id as text.
     * @return       a copy carrying that owner.
     */
    public StoredFile ownedBy(final String owner) {

        return new StoredFile(id, filename, contentType, size, checksum, owner);
    }
}

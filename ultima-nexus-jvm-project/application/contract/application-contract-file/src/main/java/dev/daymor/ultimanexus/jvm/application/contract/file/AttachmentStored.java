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

/**
 * Announces that a file was stored for a record and is now part of its attachment.
 *
 * <p>
 * Published by the generated attachment service once the file is recorded — and, for an attachment holding one
 * file, once it is the current one — so a reaction such as extracting a recording's duration, or enqueuing its
 * conversion, starts from a file that is really there. It covers every way a file arrives: an upload through
 * the generated endpoint, a streamed upload, and a server-side {@code attach}. Derived files are announced with
 * their source, not one by one.
 * </p>
 *
 * <p>
 * On Spring it travels as an application event: a {@code @EventListener} method receives it on the thread that
 * stored the file, once its rows are written — each in a transaction of its own, unless the caller wraps the
 * attach in one, in which case a {@code @TransactionalEventListener} waits for that commit.
 * </p>
 *
 * {@snippet :
 *
 * @EventListener(condition = "#stored.entity == 'Track' && #stored.attachment == 'audio'")
 * void probe(final AttachmentStored stored) {
 *
 *     jobs.enqueue(JobRequest.of("track.probe", stored.ownerId().toString(), stored.file().id().toString()));
 * }
 * }
 *
 * @param  entity     the owning entity's simple name, such as {@code Track}.
 * @param  attachment the attachment's path segment, such as {@code audio}; {@code files} for the unnamed one.
 * @param  ownerId    the owning record's identifier.
 * @param  uploadId   the upload the file belongs to; the files derived from it carry the same one.
 * @param  file       the stored file: its identifier, its name as it was received, its media type and length.
 * @author            Malcolm Rozé
 * @since             0.9.0
 */
public record AttachmentStored(String entity, String attachment, Object ownerId, UUID uploadId, StoredFile file) {

    /**
     * Canonical constructor refusing a missing component.
     *
     * @param entity     the owning entity.
     * @param attachment the attachment.
     * @param ownerId    the owning record.
     * @param uploadId   the upload the file belongs to.
     * @param file       the stored file.
     */
    public AttachmentStored {

        Objects.requireNonNull(entity, "entity");
        Objects.requireNonNull(attachment, "attachment");
        Objects.requireNonNull(ownerId, "ownerId");
        Objects.requireNonNull(uploadId, "uploadId");
        Objects.requireNonNull(file, "file");
    }

    /**
     * Whether this announces a file of the named attachment of the named entity.
     *
     * {@snippet :
     *
     * if (stored.isOf("Track", "audio")) {
     *
     *     probes.enqueue(stored.file().id());
     * }
     * }
     *
     * @param  entityName     the entity's simple name.
     * @param  attachmentName the attachment's path segment.
     * @return                {@code true} when both match.
     */
    public boolean isOf(final String entityName, final String attachmentName) {

        return entity.equals(entityName) && attachment.equals(attachmentName);
    }
}

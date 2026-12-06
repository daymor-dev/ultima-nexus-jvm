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
 * Announces that a file was removed from a record's attachment.
 *
 * <p>
 * Published by the generated attachment service's {@code detach} — called by the generated
 * {@code DELETE /{id}/<name>/{fileId}} route or by server code — once the file's row, the rows derived from it and
 * the objects no other file uses are gone, so a reaction such as forgetting a recording's processing state starts
 * from a file that is really gone. A request the security rules refuse never reaches {@code detach}, and a file that
 * is not the owner's, or is already gone, is not found: neither announces anything, nor does a removal that fails
 * part-way.
 * </p>
 *
 * <p>
 * Two removals are not announced one by one, because another announcement already covers them: an upload replaced
 * by a newer one in an attachment holding one file (the newer upload's {@link AttachmentStored} says so), and the
 * files that go with their owner when the owner is deleted or erased (the owner's deletion says so). Derived files
 * go with their source and are not announced either.
 * </p>
 *
 * <p>
 * On Spring it travels as an application event, like {@link AttachmentStored}: a {@code @EventListener} method
 * receives it on the thread that removed the file, once its rows and objects are gone — each in a transaction of
 * its own, unless the caller wraps the detach in one, in which case a {@code @TransactionalEventListener} waits for
 * that commit. On WebFlux it is the thread completing the removal, so a listener hands anything slow to a job
 * queue or a scheduler rather than blocking it.
 * </p>
 *
 * {@snippet :
 *
 * @EventListener(condition = "#removed.isOf('Track', 'audio')")
 * void forget(final AttachmentRemoved removed) {
 *
 *     processings.clear(removed.ownerId());
 * }
 * }
 *
 * @param  entity     the owning entity's simple name, such as {@code Track}.
 * @param  attachment the attachment's path segment, such as {@code audio}; {@code files} for the unnamed one.
 * @param  ownerId    the owning record's identifier.
 * @param  uploadId   the upload the file belonged to; the files derived from it, removed with it, carried the same
 *                    one.
 * @param  file       the removed file as it was recorded: its identifier, name, media type, length and, for a
 *                    deduplicating attachment, checksum.
 * @param  object     where the file's bytes were stored: the attachment's bucket and the storage key the server
 *                    minted. For a deduplicating attachment another file may still use that object, which then
 *                    stays.
 * @author            Malcolm Rozé
 * @since             0.9.0
 */
public record AttachmentRemoved(
    String entity, String attachment, Object ownerId, UUID uploadId, StoredFile file, FileRef object) {

    /**
     * Canonical constructor refusing a missing component.
     *
     * @param entity     the owning entity.
     * @param attachment the attachment.
     * @param ownerId    the owning record.
     * @param uploadId   the upload the file belonged to.
     * @param file       the removed file.
     * @param object     where its bytes were stored.
     */
    public AttachmentRemoved {

        Objects.requireNonNull(entity, "entity");
        Objects.requireNonNull(attachment, "attachment");
        Objects.requireNonNull(ownerId, "ownerId");
        Objects.requireNonNull(uploadId, "uploadId");
        Objects.requireNonNull(file, "file");
        Objects.requireNonNull(object, "object");
    }

    /**
     * Whether this announces a file removed from the named attachment of the named entity.
     *
     * {@snippet :
     *
     * if (removed.isOf("Track", "audio")) {
     *
     *     processings.clear(removed.ownerId());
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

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

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Announces that the files a background derivation produced were stored for a record, with what the derivation
 * reported about them.
 *
 * <p>
 * Published by the generated derivation job once every derived file is recorded and the upload they derive from
 * is still the record's current one — never for files that were taken back. This is where a value computed while
 * deriving reaches the application: the playing time an audio renderer found, the codec it saw. The values are the
 * bounded {@linkplain DerivedFile#metadata() metadata} of the derived files; they are not stored with the files,
 * so a listener that needs one keeps it itself (a column of the record, for example). An event announces what
 * happened once: a job that crashed between recording the files and announcing them is retried, and announces
 * again, so a listener must be idempotent.
 * </p>
 *
 * <p>
 * On Spring it travels as an application event, on the thread that ran the job, after the rows are written.
 * </p>
 *
 * {@snippet :
 *
 * @EventListener(condition = "#derived.isOf('Track', 'stream')")
 * void fillDuration(final DerivedFilesStored derived) {
 *
 *     derived.metadata("durationSeconds").ifPresent(seconds -> tracks.setDuration(derived.ownerId(), seconds));
 * }
 * }
 *
 * @param  entity     the owning entity's simple name, such as {@code Track}.
 * @param  attachment the derived attachment's path segment, such as {@code stream}.
 * @param  ownerId    the owning record's identifier.
 * @param  uploadId   the upload the files were derived from.
 * @param  files      the stored files, in the order the derivation returned them.
 * @author            Malcolm Rozé
 * @see               AttachmentStored
 * @since             0.9.0
 */
public record DerivedFilesStored(String entity, String attachment, Object ownerId, UUID uploadId, List<Stored> files) {

    /**
     * Canonical constructor refusing a missing component and copying the files.
     *
     * @param entity     the owning entity.
     * @param attachment the derived attachment.
     * @param ownerId    the owning record.
     * @param uploadId   the upload the files were derived from.
     * @param files      the stored files.
     */
    public DerivedFilesStored {

        Objects.requireNonNull(entity, "entity");
        Objects.requireNonNull(attachment, "attachment");
        Objects.requireNonNull(ownerId, "ownerId");
        Objects.requireNonNull(uploadId, "uploadId");
        files = List.copyOf(Objects.requireNonNull(files, "files"));
    }

    /**
     * Whether this announces files of the named derived attachment of the named entity.
     *
     * @param  entityName     the entity's simple name.
     * @param  attachmentName the derived attachment's path segment.
     * @return                {@code true} when both match.
     */
    public boolean isOf(final String entityName, final String attachmentName) {

        return entity.equals(entityName) && attachment.equals(attachmentName);
    }

    /**
     * The first value any derived file reported under a metadata key.
     *
     * @param  key the metadata key, such as {@code durationSeconds}.
     * @return     the value, or empty when no file reported it.
     */
    public Optional<String> metadata(final String key) {

        return files.stream().map(file -> file.metadata().get(key)).filter(Objects::nonNull).findFirst();
    }

    /**
     * One stored derived file.
     *
     * @param  id          the stored file's identifier.
     * @param  name        the name it is read by.
     * @param  contentType its media type.
     * @param  size        its length in bytes.
     * @param  metadata    what the derivation reported about it, bounded.
     * @author             Malcolm Rozé
     * @since              0.9.0
     */
    public record Stored(UUID id, String name, String contentType, long size, Map<String, String> metadata) {

        /**
         * Canonical constructor refusing a missing component and copying the metadata.
         *
         * @param id          the stored file's identifier.
         * @param name        the name it is read by.
         * @param contentType its media type.
         * @param size        its length.
         * @param metadata    what the derivation reported.
         */
        public Stored {

            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(contentType, "contentType");
            metadata = Map.copyOf(Objects.requireNonNull(metadata, "metadata"));
        }
    }
}

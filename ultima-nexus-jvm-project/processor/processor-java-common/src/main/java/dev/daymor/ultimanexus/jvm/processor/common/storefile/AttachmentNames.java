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

package dev.daymor.ultimanexus.jvm.processor.common.storefile;

import java.util.Locale;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;

/**
 * The names an attachment's generated tables and types share, computed once.
 *
 * <p>
 * The migration, the entity, the repositories and the services of one attachment must agree on these names;
 * each is derived here from the owning entity's simple name and the attachment, so no generator restates the
 * rule. The unnamed attachment keeps the bare entity name, so an entity declaring one keeps the table names it
 * always had.
 * </p>
 *
 * {@snippet :
 *
 * String table = AttachmentNames.fileTable("Recording", artwork);   // "recording_artwork_file"
 *
 * String current = AttachmentNames.currentTable("Recording", artwork); // "recording_artwork_current"
 *
 * String kind = AttachmentNames.derivationJobKind("Recording", "backdrop"); // "recording.backdrop.derive"
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class AttachmentNames {

    /** The table-name suffix of an attachment's file rows. */
    private static final String FILE_TABLE_SUFFIX = "_file";

    /** The table-name suffix of the row naming an owner's current upload. */
    private static final String CURRENT_TABLE_SUFFIX = "_current";

    /** The suffix of the table counting the files that share each stored object. */
    private static final String BLOB_TABLE_SUFFIX = "_blob";

    /** Separates the parts of a background derivation's job kind. */
    private static final char KIND_SEPARATOR = '.';

    /** The last part of a background derivation's job kind, naming what the job does. */
    private static final String DERIVE_VERB = "derive";

    private AttachmentNames() {

        // Not instantiable
    }

    /**
     * The stem every generated name of the attachment starts with.
     *
     * @param  entitySimpleName the owning entity's simple name.
     * @param  attachment       the attachment.
     * @return                  the stem, for example {@code Recording} or {@code RecordingArtwork}.
     */
    public static String stem(final String entitySimpleName, final StoreFileConfig attachment) {

        return stem(entitySimpleName, attachment.name());
    }

    /**
     * The stem of the attachment with that name — the form a derived attachment names its source by.
     *
     * @param  entitySimpleName the owning entity's simple name.
     * @param  attachmentName   the attachment's name.
     * @return                  the stem, for example {@code Recording} or {@code RecordingArtwork}.
     */
    public static String stem(final String entitySimpleName, final String attachmentName) {

        if (StoreFileConfig.DEFAULT_NAME.equals(attachmentName)) {

            return entitySimpleName;
        }
        return entitySimpleName + Character.toUpperCase(attachmentName.charAt(0)) + attachmentName.substring(1);
    }

    /**
     * The table holding the attachment's file rows.
     *
     * @param  entitySimpleName the owning entity's simple name.
     * @param  attachment       the attachment.
     * @return                  the table name.
     */
    public static String fileTable(final String entitySimpleName, final StoreFileConfig attachment) {

        return fileTableOf(stem(entitySimpleName, attachment));
    }

    /**
     * The file table of the attachment with that stem.
     *
     * @param  stem the attachment's stem, as {@link #stem(String, StoreFileConfig)} returns it.
     * @return      the table name.
     */
    public static String fileTableOf(final String stem) {

        return NamingConventions.toSnakeCase(stem) + FILE_TABLE_SUFFIX;
    }

    /**
     * The table counting, per content checksum, the files sharing one stored object.
     *
     * @param  entitySimpleName the owning entity's simple name.
     * @param  attachment       the deduplicating attachment.
     * @return                  the table name.
     */
    public static String blobTable(final String entitySimpleName, final StoreFileConfig attachment) {

        return fileTable(entitySimpleName, attachment) + BLOB_TABLE_SUFFIX;
    }

    /**
     * The table naming, per owner, the upload whose files are current.
     *
     * @param  entitySimpleName the owning entity's simple name.
     * @param  attachment       the uploaded attachment the table belongs to.
     * @return                  the table name.
     */
    public static String currentTable(final String entitySimpleName, final StoreFileConfig attachment) {

        return currentTable(entitySimpleName, attachment.name());
    }

    /**
     * The current-upload table of the attachment with that name.
     *
     * @param  entitySimpleName the owning entity's simple name.
     * @param  attachmentName   the uploaded attachment's name.
     * @return                  the table name.
     */
    public static String currentTable(final String entitySimpleName, final String attachmentName) {

        return NamingConventions.toSnakeCase(stem(entitySimpleName, attachmentName)) + CURRENT_TABLE_SUFFIX;
    }

    /**
     * The job kind under which an attachment's files are derived in the background.
     *
     * <p>
     * The upload that schedules the derivation, the job handler that runs it and the endpoint that reports on
     * it all name the kind, so it is spelled once, here: the owning entity's name in lower case, the derived
     * attachment's name, and {@code derive}. The entity name is lower-cased so the kind reads like the other job
     * kinds an application declares, such as {@code report.render}; the attachment name keeps its case, being
     * the path segment a client already knows it by.
     * </p>
     *
     * @param  entitySimpleName the owning entity's simple name.
     * @param  attachmentName   the derived attachment's name.
     * @return                  the job kind, for example {@code recording.artworkBackdrop.derive}.
     */
    public static String derivationJobKind(final String entitySimpleName, final String attachmentName) {

        return entitySimpleName.toLowerCase(
            Locale.ROOT) + KIND_SEPARATOR + attachmentName + KIND_SEPARATOR + DERIVE_VERB;
    }
}

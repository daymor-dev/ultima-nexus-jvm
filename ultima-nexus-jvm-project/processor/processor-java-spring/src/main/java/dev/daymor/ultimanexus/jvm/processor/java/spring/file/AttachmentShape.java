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

package dev.daymor.ultimanexus.jvm.processor.java.spring.file;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;

/**
 * What the generated attachment endpoints and service need to know beyond storage: who writes the
 * files, how many the attachment holds, and what is computed from it.
 *
 * <p>
 * Shared by the blocking and the non-blocking generators. A derived attachment gets reads only; an
 * uploaded one gets a generated attachment service carrying its upload pipeline — inspect, derive,
 * store, record — which its controller and any server-side caller go through. An attachment derived in
 * the background is left out of that pipeline: the upload schedules a job instead, and a generated job
 * handler derives it once the upload is answered.
 * </p>
 *
 * {@snippet :
 *
 * AttachmentShape shape = new AttachmentShape(true, Origin.UPLOADED, List.of(pngSignature), List.of(renditions),
 *     ClassName.get("com.example", "TrackArtworkFileAttachments"), "track_artwork_current", List.of());
 * }
 *
 * @param  single          whether the attachment holds one file, replaced by every upload.
 * @param  origin          who writes the attachment's files: clients, or the server — on upload of the source
 *                         or in the background.
 * @param  inspectors      the beans checking an upload's bytes before it is stored, in running order.
 * @param  derivations     the attachments computed from this one, in declaration order.
 * @param  attachmentsType the generated attachment service of an uploaded attachment.
 * @param  tables          the tables the attachment keeps beside its file table: the one naming each
 *                         owner's current upload and the ledger of the objects deduplicated files share.
 * @param  variants        the names of a derived attachment's variants when the declaration fixes them — an
 *                         {@code @ImageRenditions} attachment's — in declaration order; empty when a
 *                         derivation names them at runtime or the attachment is not derived.
 * @author                 Malcolm Rozé
 * @since                  0.9.0
 */
public record AttachmentShape(
    boolean single, Origin origin, List<ClassName> inspectors, List<DerivedAttachment> derivations,
    ClassName attachmentsType, Tables tables, List<String> variants) {

    /**
     * Canonical constructor applying order-preserving defensive copies.
     *
     * @param single          whether the attachment holds one file.
     * @param origin          who writes the attachment's files.
     * @param inspectors      the inspector beans.
     * @param derivations     the attachments computed from this one.
     * @param attachmentsType the generated attachment service.
     * @param tables          the tables the attachment keeps beside its file table.
     * @param variants        the variant names known at compile time, or empty.
     */
    public AttachmentShape {

        inspectors = Collections.unmodifiableList(new ArrayList<>(inspectors));
        derivations = Collections.unmodifiableList(new ArrayList<>(derivations));
        variants = Collections.unmodifiableList(new ArrayList<>(variants));
    }

    /**
     * Creates the shape of an attachment storing every upload as an object of its own.
     *
     * @param single          whether the attachment holds one file.
     * @param origin          who writes the attachment's files.
     * @param inspectors      the inspector beans.
     * @param derivations     the attachments computed from this one.
     * @param attachmentsType the generated attachment service.
     * @param currentTable    the table naming each owner's current upload, or empty.
     * @param variants        the variant names known at compile time, or empty.
     */
    public AttachmentShape(
        final boolean single, final Origin origin, final List<ClassName> inspectors,
        final List<DerivedAttachment> derivations, final ClassName attachmentsType, final String currentTable,
        final List<String> variants) {

        this(single, origin, inspectors, derivations, attachmentsType, new Tables(currentTable, ""), variants);
    }

    /**
     * The table naming each owner's current upload: this attachment's own when it keeps one, its source's when
     * it is derived, empty when neither applies.
     *
     * @return the table name, or empty.
     */
    public String currentTable() {

        return tables.current();
    }

    /**
     * The table counting the files that share each stored object when the attachment declares
     * {@code dedupe = CHECKSUM}; empty when every upload is an object of its own.
     *
     * @return the table name, or empty.
     */
    public String blobTable() {

        return tables.blob();
    }

    /**
     * Returns the shape of a plain uploaded attachment: many files, unchecked, nothing derived.
     *
     * @param  attachmentsType the generated attachment service.
     * @return                 the plain shape.
     */
    public static AttachmentShape plain(final ClassName attachmentsType) {

        return new AttachmentShape(false, Origin.UPLOADED, List.of(), List.of(), attachmentsType, "", List.of());
    }

    /**
     * Whether files with identical bytes share one stored object, counted in {@link #blobTable()}.
     *
     * @return {@code true} when the attachment declares {@code dedupe = CHECKSUM}.
     */
    public boolean deduplicated() {

        return !tables.blob().isEmpty();
    }

    /**
     * How the owning entity's tenants share this attachment.
     *
     * @return the tenancy, {@link Tenancy#NONE} for an entity no tenant owns.
     */
    public Tenancy tenancy() {

        return tables.tenancy();
    }

    /**
     * Whether a tenant owns the attachment, so its objects live under the tenant's key prefix.
     *
     * @return {@code true} for the attachment of a tenant-scoped entity.
     */
    public boolean tenantScoped() {

        return tables.tenancy() != Tenancy.NONE;
    }

    /**
     * Whether the server computes the attachment's files from another attachment.
     *
     * @return {@code true} when the attachment is derived, on upload or in the background.
     */
    public boolean derived() {

        return origin != Origin.UPLOADED;
    }

    /**
     * Whether the server computes the attachment's files after the upload of its source is answered.
     *
     * @return {@code true} when the attachment is derived in the background.
     */
    public boolean derivedInBackground() {

        return origin == Origin.DERIVED_IN_BACKGROUND;
    }

    /**
     * Whether an upload's bytes are read before they are stored.
     *
     * @return {@code true} when an inspector checks them or an attachment is derived from them on upload.
     */
    public boolean examined() {

        return !inspectors.isEmpty() || !onUploadDerivations().isEmpty();
    }

    /**
     * The attachments computed from this one inside its upload, in declaration order.
     *
     * @return the attachments the upload pipeline derives and records.
     */
    public List<DerivedAttachment> onUploadDerivations() {

        return derivations.stream().filter(derivation -> !derivation.inBackground()).toList();
    }

    /**
     * The attachments computed from this one by a background job once its upload is answered, in declaration
     * order.
     *
     * @return the attachments an upload schedules a derivation for.
     */
    public List<DerivedAttachment> backgroundDerivations() {

        return derivations.stream().filter(DerivedAttachment::inBackground).toList();
    }

    /**
     * Whether an upload to this attachment moves the owner's current upload: it holds one file, or files
     * are derived from it.
     *
     * @return {@code true} when this attachment owns a current-upload table.
     */
    public boolean keepsCurrent() {

        return !derived() && !currentTable().isEmpty();
    }

    /**
     * Whether this attachment's files are read through the owner's current upload: it holds one file, or
     * its files are derived from another attachment's.
     *
     * @return {@code true} when a read sees only the files of the current upload.
     */
    public boolean readsCurrent() {

        return !currentTable().isEmpty() && (single || derived());
    }

    /**
     * The repository read listing an owner's files as a reader should see them: those of the current upload
     * when the attachment follows one, every file otherwise.
     *
     * @return the repository method name.
     */
    String listingMethod() {

        if (readsCurrent()) {

            return CurrentUploadQueries.FIND_CURRENT;
        }
        return "findByOwnerIdOrderByFilenameAsc";
    }

    /**
     * An attachment computed from another one, as the source's upload pipeline sees it.
     *
     * @param  name               the derived attachment's name.
     * @param  bucket             the bucket its files are stored in.
     * @param  fileEntityType     its generated metadata entity.
     * @param  fileRepositoryType its generated repository; the metadata entity itself on the reactive
     *                            stack, which writes through the entity template.
     * @param  derivationType     the bean computing its files.
     * @param  jobHandlerType     the generated job handler deriving its files in the background; named for every
     *                            derived attachment, and generated only for one derived in the background.
     * @param  inBackground       whether its files are derived by that job once the upload is answered, rather
     *                            than inside the upload.
     * @author                    Malcolm Rozé
     * @since                     0.9.0
     */
    public record DerivedAttachment(
        String name, String bucket, ClassName fileEntityType, ClassName fileRepositoryType, ClassName derivationType,
        ClassName jobHandlerType, boolean inBackground) {

        /**
         * The name the pipeline's members for this attachment are derived from.
         *
         * @return the attachment name with its first letter upper-cased, for example
         *         {@code ArtworkRendition}.
         */
        public String capitalized() {

            return Character.toUpperCase(name.charAt(0)) + name.substring(1);
        }

        /**
         * The field name the attachment's repository is injected as.
         *
         * @return the field name, for example {@code artworkRenditionRepository}.
         */
        public String repositoryField() {

            return decapitalized() + "Repository";
        }

        /**
         * The field name the attachment's derivation is injected as.
         *
         * @return the field name, for example {@code artworkRenditionDerivation}.
         */
        public String derivationField() {

            return decapitalized() + "Derivation";
        }

        /**
         * The local variable holding the files one upload derived for this attachment.
         *
         * @return the variable name, for example {@code artworkRenditionFiles}.
         */
        public String filesVariable() {

            return decapitalized() + "Files";
        }

        /**
         * The generated method storing and recording one derived file of this attachment.
         *
         * @return the method name, for example {@code recordArtworkRendition}.
         */
        public String recordMethod() {

            return "record" + capitalized();
        }

        /**
         * The name of the constant holding this attachment's bucket.
         *
         * @return the constant name, for example {@code ARTWORK_RENDITION_BUCKET}.
         */
        public String bucketConstant() {

            return name.replaceAll("([a-z0-9])([A-Z])", "$1_$2").toUpperCase(Locale.ROOT) + "_BUCKET";
        }

        private String decapitalized() {

            return Character.toLowerCase(name.charAt(0)) + name.substring(1);
        }
    }

    /**
     * The tables an attachment keeps beside its file table, and whom its rows and objects belong to.
     *
     * @param  current the table naming each owner's current upload, or empty.
     * @param  blob    the ledger of the objects deduplicated files share, or empty.
     * @param  tenancy how the owning entity's tenants share the attachment's tables and objects.
     * @author         Malcolm Rozé
     * @since          0.9.0
     */
    public record Tables(String current, String blob, Tenancy tenancy) {

        /**
         * Creates the tables of an attachment no tenant owns.
         *
         * @param current the table naming each owner's current upload, or empty.
         * @param blob    the ledger of the objects deduplicated files share, or empty.
         */
        public Tables(final String current, final String blob) {

            this(current, blob, Tenancy.NONE);
        }
    }

    /**
     * How the tenants of a {@code @TenantScoped} owning entity share an attachment.
     *
     * <p>
     * Under either strategy every object is stored under its tenant's key prefix, so no two tenants share an object
     * and a reconciliation sweeps one tenant's objects at a time. The strategies differ in the tables: one set
     * shared by every tenant, or one set in each tenant's schema.
     * </p>
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public enum Tenancy {

        /** No tenant owns the attachment. */
        NONE,

        /** The tables are shared; the deduplication ledger carries the tenant. */
        ROW_LEVEL,

        /** Each tenant's schema holds its own tables. */
        SCHEMA;

        /**
         * The tenancy of an entity's attachments.
         *
         * @param  metadata the owning entity.
         * @return          {@link #NONE} for an entity no tenant owns, otherwise the strategy that isolates its
         *                  tenants.
         */
        public static Tenancy of(final EntityMetadata metadata) {

            if (!metadata.tenantScope().enabled()) {

                return NONE;
            }

            if (metadata.tenantScope().emitsDiscriminatorColumn()) {

                return ROW_LEVEL;
            }
            return SCHEMA;
        }
    }

    /**
     * Who writes an attachment's files.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public enum Origin {

        /** Clients upload the files. */
        UPLOADED,

        /** The server derives the files from another attachment, inside that attachment's upload. */
        DERIVED_ON_UPLOAD,

        /** The server derives the files from another attachment, in a background job after its upload. */
        DERIVED_IN_BACKGROUND
    }
}

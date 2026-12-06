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

package dev.daymor.ultimanexus.jvm.processor.common.migration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.RelationalTenantColumn;
import dev.daymor.ultimanexus.jvm.processor.common.schemadoc.SchemaModel;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.AttachmentNames;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.SourceStoreFileConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Drives database-migration generation across an annotation processor's
 * rounds: resolves the build-level provider from a processor option,
 * accumulates the relational entities with their per-entity directives,
 * and flushes the migrations once processing completes.
 *
 * <p>
 * Every processor that maps an entity to a table registers it through
 * {@link #register}, the one entry point: it records the entity's own
 * table and every table the framework generates alongside it — the
 * {@code @StoreFile} attachment tables, the owning many-to-many join
 * tables, and the collection tables the backend keeps simple-value
 * collections in — so no processor can register one and forget the
 * others. Only relational entities (those whose adapter plan persists to
 * a store) are registered; transport-only outputs (messaging, HTTP, AI)
 * have no table and are skipped. The registrar is backend-neutral — it
 * reads only {@link EntityMetadata}, the backend's
 * {@link RelationalMapping}, and the framework's own
 * {@link MigrationDirective} / {@link MigrationProvider}.
 * </p>
 *
 * {@snippet :
 * MigrationRegistrar registrar = MigrationRegistrar.forOptions(processingEnv.getOptions());
 * registrar.register(metadata, typeElement, RelationalMapping.of(specialColumns, List.of()));
 * registrar.writeIfNotEmpty(environment);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class MigrationRegistrar {

    /** The build option naming the database-migration provider. */
    public static final String PROVIDER_OPTION = "ultimanexus.migration.provider";

    /** The entity-name suffix of the generated file-metadata entity. */
    private static final String FILE_ENTITY_SUFFIX = "FileEntity";

    /** The name, in the schema documentation, of an attachment's current-upload table. */
    private static final String CURRENT_ENTITY_SUFFIX = "CurrentUpload";

    /** The entity-name suffix of an attachment's ledger of shared objects. */
    private static final String BLOB_ENTITY_SUFFIX = "Blob";

    /** The column holding a file's storage key. */
    private static final String STORAGE_KEY_COLUMN = "storageKey";

    /** The column holding the checksum of a file's content. */
    private static final String CONTENT_HASH_COLUMN = "contentHash";

    /** The SQL type of a 32-bit integer column. */
    private static final String INTEGER_SQL_TYPE = "integer";

    /** The column naming the owning entity. */
    private static final String OWNER_ID_COLUMN = "ownerId";

    /** The column naming the upload a file row came from: its own id for an uploaded file. */
    private static final String SOURCE_ID_COLUMN = "sourceId";

    /** The prefix of an ordinary index name. */
    private static final String INDEX_PREFIX = "idx_";

    /** The suffix of the index an owner's files are read through. */
    private static final String OWNER_SOURCE_SUFFIX = "_owner_source";

    /** The SQL type of a UUID key column. */
    private static final String UUID_SQL_TYPE = "uuid";

    /** The SQL type of a 64-bit integer column. */
    private static final String BIGINT_SQL_TYPE = "bigint";

    /** The SQL type of a variable-length text column. */
    private static final String TEXT_SQL_TYPE = "varchar";

    /** The entity-name suffix distinguishing a generated join-table model. */
    private static final String JOIN_ENTITY_SUFFIX = "JoinTable";

    /**
     * The registrar of each running compilation, keyed weakly on an object the
     * compiler shares with every processor of that compilation.
     *
     * <p>
     * Two processors register entities into one schema — the stack processor
     * and the application processor — and the migration must be written once,
     * numbered once, and constrained by one foreign-key script. JSR 269 gives
     * processors no channel to each other, but every processor of a javac run
     * receives the same {@code Elements} utility, including behind Gradle's
     * incremental-processing wrapper, which replaces only the filer. The weak
     * key lets a finished compilation's registrar be collected even when the
     * processor classes outlive it in a build daemon.
     * </p>
     */
    private static final Map<Object, MigrationRegistrar> BY_COMPILATION
        = Collections.synchronizedMap(new WeakHashMap<>());

    /** The accumulator the registrar feeds and flushes. */
    private final MigrationWriter writer;

    /** The id sequences the registered entities draw from, checked for conflicting increments. */
    private final SequenceConflicts sequenceConflicts = new SequenceConflicts();

    /**
     * The declaration of every registered entity, by simple name, where a change
     * the migration cannot express is reported.
     */
    private final Map<String, SourceType> origins = new LinkedHashMap<>();

    /** Whether the migration has been written, so a second processor's flush adds nothing. */
    private boolean written;

    private MigrationRegistrar(final MigrationProvider provider) {

        this.writer = new MigrationWriter(provider);
    }

    /**
     * Creates a registrar whose build-level provider is resolved from
     * the {@value #PROVIDER_OPTION} processor option, defaulting to
     * Flyway when the option is absent.
     *
     * @param  options the processor options
     * @return         a registrar bound to the resolved provider
     */
    public static MigrationRegistrar forOptions(final Map<String, String> options) {

        final String option = options.get(PROVIDER_OPTION);

        if (option == null) {

            return new MigrationRegistrar(MigrationProvider.FLYWAY);
        }
        return new MigrationRegistrar(MigrationProvider.fromOption(option));
    }

    /**
     * Returns the registrar every processor of one compilation shares,
     * creating it on first use with the provider the processor options name.
     *
     * <p>
     * Each processor passes the same compilation-wide object — under javac,
     * {@code processingEnv.getElementUtils()} — so an application and the
     * standalone stack entities compiled beside it land in one migration with
     * one contiguous numbering, instead of two writers both starting at
     * {@code V001}.
     * </p>
     *
     * {@snippet :
     *
     * MigrationRegistrar registrar
     *     = MigrationRegistrar.forCompilation(processingEnv.getElementUtils(), processingEnv.getOptions());
     * }
     *
     * @param  compilation an object the compiler hands every processor of the
     *                     compilation, identifying it
     * @param  options     the processor options
     * @return             the compilation's registrar
     */
    public static MigrationRegistrar forCompilation(final Object compilation, final Map<String, String> options) {

        return BY_COMPILATION.computeIfAbsent(Objects.requireNonNull(compilation, "compilation"),
            key -> forOptions(options));
    }

    /**
     * Registers an entity and every table generated alongside it for
     * migration emission when it persists to a relational store, reading
     * its {@code @GenerateMigration} override. A transport-only entity (no
     * store) is skipped.
     *
     * {@snippet :
     * registrar.register(metadata, type, RelationalMapping.of(specialColumns, compositeKey));
     * }
     *
     * @param metadata the entity metadata
     * @param type     the source entity type, possibly carrying
     *                 {@code @GenerateMigration} and {@code @StoreFile}
     * @param mapping  what the persistence backend maps the entity's table
     *                 to beyond its declared columns
     */
    public void register(final EntityMetadata metadata, final SourceType type, final RelationalMapping mapping) {

        if (!metadata.adapterPlan().hasRelationalStore()) {

            return;
        }
        final MigrationDirective directive = MigrationDirectiveReader.resolve(type);
        origins.put(metadata.entitySimpleName(), type);
        writer.addEntity(metadata, directive, mapping);
        sequenceConflicts.register(metadata.entitySimpleName(), type, mapping.sequences());
        registerFileTables(metadata, type, directive);
        registerJoinTables(metadata, directive);
    }

    // One table per declared attachment, named after it. An entity declaring two and getting one
    // table would boot and then fail the first upload of the second attachment, on a table the
    // generated repository names and the migration never created.
    private void registerFileTables(
        final EntityMetadata metadata, final SourceType type, final MigrationDirective directive) {

        final StoreFileConfigs attachments = SourceStoreFileConfigReader.readAll(type);

        for (final StoreFileConfig attachment: attachments) {

            writer.addAuxiliaryTable(metadata.entitySimpleName(), fileTableOf(metadata, attachment), directive);

            if (attachments.keepsCurrent(attachment)) {

                writer.addAuxiliaryTable(metadata.entitySimpleName(), currentTableOf(metadata, attachment), directive);
            }

            if (attachment.role().deduplicates()) {

                writer.addAuxiliaryTable(metadata.entitySimpleName(), blobTableOf(metadata, attachment), directive);
            }
        }
    }

    // Reads find an owner's files, and an owner's current files, by these two columns.
    private static SchemaModel fileTableOf(final EntityMetadata metadata, final StoreFileConfig attachment) {

        final String stem = AttachmentNames.stem(metadata.entitySimpleName(), attachment);
        final String table = AttachmentNames.fileTable(metadata.entitySimpleName(), attachment);
        return new SchemaModel(stem + FILE_ENTITY_SUFFIX, table, fileColumns(metadata, attachment), List.of(),
            List.of(), List.of(), List.of(SchemaModel.Index.of(INDEX_PREFIX + table + OWNER_SOURCE_SUFFIX,
                List.of(OWNER_ID_COLUMN, SOURCE_ID_COLUMN))));
    }

    // One row per owner: which upload is current. Moving it is what decides, in the database, which of two
    // overlapping uploads the attachment ends up holding.
    private static SchemaModel currentTableOf(final EntityMetadata metadata, final StoreFileConfig attachment) {

        return new SchemaModel(AttachmentNames.stem(metadata.entitySimpleName(), attachment) + CURRENT_ENTITY_SUFFIX,
            AttachmentNames.currentTable(metadata.entitySimpleName(), attachment),
            List.of(new SchemaModel.Column(OWNER_ID_COLUMN, ownerIdSqlType(metadata), false, true, true),
                new SchemaModel.Column(SOURCE_ID_COLUMN, UUID_SQL_TYPE, false, false, false)),
            List.of());
    }

    // A many-to-many link lives in its own table that no entity declares; only the owning side
    // registers it, since the inverse side maps the same table.
    private void registerJoinTables(final EntityMetadata metadata, final MigrationDirective directive) {

        for (final PropertyDescriptor property: metadata.properties()) {

            if (ownsJoinTable(property)) {

                writer.addJoinTable(metadata.entitySimpleName(), joinTableOf(metadata, property), directive);
            }
        }
    }

    /**
     * Returns whether the property is the owning side of a
     * many-to-many relationship, and therefore names the join table.
     *
     * @param  property the property to test
     * @return          whether this property owns a join table
     */
    private static boolean ownsJoinTable(final PropertyDescriptor property) {

        return property.isRelationship()
            && property.relationship().type() == RelationshipDescriptor.Type.MANY_TO_MANY
            && property.relationship().mappedBy().isEmpty();
    }

    private static LinkTables.JoinTable joinTableOf(final EntityMetadata metadata, final PropertyDescriptor property) {

        final String owner = metadata.entitySimpleName();
        final String target = property.relationship().targetSourceType().simpleName();
        return new LinkTables.JoinTable(owner + target + JOIN_ENTITY_SUFFIX,
            NamingConventions.joinTableName(owner, target), owner, NamingConventions.joinColumnName(owner), target,
            NamingConventions.joinColumnName(target));
    }

    /**
     * Builds the attachment-metadata table's columns, mirroring the
     * generated file entity's own field set.
     *
     * @param  metadata   the owning entity's metadata
     * @param  attachment the attachment the table holds the files of
     * @return            the ordered columns
     */
    private static
        List<SchemaModel.Column> fileColumns(final EntityMetadata metadata, final StoreFileConfig attachment) {

        final List<SchemaModel.Column> columns
            = new ArrayList<>(List.of(new SchemaModel.Column("id", UUID_SQL_TYPE, false, true, false),
                new SchemaModel.Column(OWNER_ID_COLUMN, ownerIdSqlType(metadata), false, false, true),
                new SchemaModel.Column(SOURCE_ID_COLUMN, UUID_SQL_TYPE, false, false, false),
                new SchemaModel.Column(STORAGE_KEY_COLUMN, TEXT_SQL_TYPE, false, false, false),
                new SchemaModel.Column("filename", TEXT_SQL_TYPE, false, false, false),
                new SchemaModel.Column("contentType", TEXT_SQL_TYPE, false, false, false),
                new SchemaModel.Column("size", BIGINT_SQL_TYPE, false, false, false)));

        if (attachment.role().deduplicates()) {

            columns.add(new SchemaModel.Column(CONTENT_HASH_COLUMN, TEXT_SQL_TYPE, true, false, false));
        }
        return List.copyOf(columns);
    }

    // One row per distinct content: the unique key on the checksum is what lets the database decide which of two
    // uploads of the same bytes keeps its object. Files stored before the attachment deduplicated have no row.
    // Under the row-level tenant strategy the ledger is one per tenant: its key is the tenant and the checksum, so two
    // tenants uploading the same bytes never share a row, an object or the answer that the content exists. Under the
    // schema strategy each tenant's schema holds a ledger of its own and the key stays the checksum.
    private static SchemaModel blobTableOf(final EntityMetadata metadata, final StoreFileConfig attachment) {

        final List<SchemaModel.Column> columns = new ArrayList<>();

        if (metadata.tenantScope().emitsDiscriminatorColumn()) {

            columns.add(new SchemaModel.Column(RelationalTenantColumn.COLUMN_NAME, RelationalTenantColumn.SQL_TYPE,
                false, true, false));
        }
        columns.add(new SchemaModel.Column(CONTENT_HASH_COLUMN, TEXT_SQL_TYPE, false, true, false));
        columns.add(new SchemaModel.Column(STORAGE_KEY_COLUMN, TEXT_SQL_TYPE, false, false, false));
        columns.add(new SchemaModel.Column("refs", INTEGER_SQL_TYPE, false, false, false));
        return new SchemaModel(AttachmentNames.stem(metadata.entitySimpleName(), attachment) + BLOB_ENTITY_SUFFIX,
            AttachmentNames.blobTable(metadata.entitySimpleName(), attachment), List.copyOf(columns), List.of());
    }

    /**
     * Returns the SQL type of the owning entity's id, so the foreign-key
     * column matches the key it references.
     *
     * @param  metadata the owning entity's metadata
     * @return          the SQL type name
     */
    private static String ownerIdSqlType(final EntityMetadata metadata) {

        final String idType = metadata.boxedIdType().toString();

        if (idType.endsWith(".UUID")) {

            return UUID_SQL_TYPE;
        }

        if (idType.endsWith(".Long")) {

            return BIGINT_SQL_TYPE;
        }
        return TEXT_SQL_TYPE;
    }

    /**
     * Returns every migration script the registrar has written, keyed by
     * resource path.
     *
     * <p>
     * Every processor of the compilation shares the registrar, so whichever
     * flushed first, each sees the same scripts afterwards.
     * </p>
     *
     * {@snippet :
     *
     * registrar.writeIfNotEmpty(environment);
     * Collection<String> scripts = registrar.writtenScripts().values();
     * }
     *
     * @return the written scripts, empty before the flush.
     */
    public Map<String, String> writtenScripts() {

        return writer.writtenScripts();
    }

    /**
     * Flushes the accumulated migrations to the filer when at least one
     * relational entity has been registered.
     *
     * <p>
     * Only the first call writes. Every processor sharing the registrar flushes
     * in the last round, after all of them have registered — no declaration is
     * processed in that round — so the first flush already sees the complete
     * schema, and a later one would only try to write the same files again.
     * The same flush reports, as a compilation error, every id sequence two
     * entities share with different allocation sizes.
     * </p>
     *
     * @param environment the host compiler services
     */
    public void writeIfNotEmpty(final SourceEnvironment environment) {

        if (written) {

            return;
        }
        written = true;
        sequenceConflicts.report(environment);
        writer.writeIfNotEmpty(environment);

        for (final MigrationRefusal refusal: writer.refusals()) {

            final String message = refusal.message();
            final SourceType origin = originOf(refusal);
            environment.error(message, origin);
        }
    }

    // A refusal about the lock as a whole belongs to no entity, so it goes on the first declaration registered.
    private SourceType originOf(final MigrationRefusal refusal) {

        if (MigrationRefusal.LOCK.equals(refusal.entity())) {

            return origins.values().iterator().next();
        }
        return Objects.requireNonNull(origins.get(refusal.entity()), "every table belongs to a registered entity");
    }
}

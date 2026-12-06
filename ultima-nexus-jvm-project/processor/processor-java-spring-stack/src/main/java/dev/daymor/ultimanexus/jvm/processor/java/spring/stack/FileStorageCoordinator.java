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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.identity.AbstractIdentityMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.AttachmentNames;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.DataSizeLiteral;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.FileEntityClassGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.FileEntityGeneratorConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape.DerivedAttachment;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.CurrentUploadQueries;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.DerivationJobGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.FileAttachmentsGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.FileControllerGeneratorConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.FileLookupControllerGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.FileSubResourceControllerGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.ImageRenditionsGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.RowScope;

/**
 * Emits the full file-attachment stack — metadata entity, repository, and
 * multipart / streaming sub-resource controller — for an entity carrying
 * {@code @StoreFile}.
 *
 * <p>
 * The coordinator produces these files when {@link StoreFileConfig#enabled()}:
 * </p>
 * <ul>
 * <li>{@code {Entity}FileEntity} — the metadata table: a JPA {@code @Entity}
 * for the servlet stack (via {@link FileEntityClassGenerator}), or a Spring
 * Data R2DBC {@code @Table} POJO for the reactive stack (via
 * {@link ReactiveFileMetadataEntityGenerator}).</li>
 * <li>{@code {Entity}FileRepository} — a Spring Data repository with the
 * derived queries the endpoints need (servlet stack only; the reactive
 * controller persists the metadata row through {@code R2dbcEntityTemplate}).</li>
 * <li>{@code {Entity}FileLookupController} — lists the files of many owners in one request, by delegating to
 * the sub-resource controller's listing.</li>
 * <li>{@code {Entity}FileSubResourceController} — the
 * {@code /{id}/<name>} endpoints: a blocking MVC controller (via
 * {@link FileSubResourceControllerGenerator}) for the servlet stack, or a
 * non-blocking WebFlux controller (via
 * {@link ReactiveFileSubResourceControllerGenerator}) for the reactive
 * stack.</li>
 * <li>{@code {Entity}FileAttachments} — for an attachment clients upload to,
 * the service holding its write pipeline (inspect, derive, store, record),
 * which the controller and any server-side caller go through. A derived
 * attachment has none: its files are written by the pipeline of the
 * attachment it is derived from, which is why that one is given the
 * attachments derived from it.</li>
 * <li>{@code {Entity}FileTables} — the bean publishing the bucket and the tables the attachment's storage keys
 * are recorded in, which the {@code files reconcile} command reads to find files no row refers to.</li>
 * <li>{@code {Entity}<Name>ImageRenditions} — for a derived attachment
 * declaring {@code image = @ImageRenditions(…)}, the generated derivation
 * rendering its files through the deployment's image renderer, wired into the
 * source's pipeline exactly like a hand-written one.</li>
 * <li>{@code {Entity}<Name>Derivation} — for an attachment derived in the
 * background, the job handler deriving its files once the upload of its source
 * is answered; emitted by the source's coordinator, which knows both sides.</li>
 * </ul>
 *
 * <p>
 * The servlet-versus-reactive branch is chosen from the entity's adapter plan:
 * an entity carrying the reactive REST input adapter
 * ({@code @ExposeReactiveRest}) gets the WebFlux file stack, everything else
 * the blocking MVC one.
 * </p>
 *
 * {@snippet :
 *
 * final List<JavaFile> files
 *     = new FileStorageCoordinator(metadata, processorName, storeFileConfig, identityMethodBuilder, tablesPackage)
 *         .generate();
 * }
 *
 * @param  metadata              the entity metadata carrying {@code @StoreFile}
 * @param  processorName         the processor name forwarded to each generator
 * @param  config                the resolved {@code @StoreFile} configuration
 * @param  identityMethodBuilder the identity-method builder applied to the
 *                               generated file entity's identity methods
 * @param  jooqTablesPackage     the package holding the jOOQ code
 *                               generator's {@code Tables} class
 * @param  derived               the attachments declared as derived from this
 *                               one, in declaration order; empty when none is
 * @author                       Malcolm Rozé
 * @since                        0.9.0
 */
record FileStorageCoordinator(
    EntityMetadata metadata, String processorName, StoreFileConfig config,
    AbstractIdentityMethodBuilder identityMethodBuilder, String jooqTablesPackage, List<StoreFileConfig> derived) {

    /** The repository suffix. */
    private static final String REPO_SUFFIX = "FileRepository";

    /** The repository's save method name. */
    private static final String SAVE_METHOD = "save";

    /** The repository's owner-scoped lookup method name. */
    private static final String FIND_METHOD = "findByOwnerIdAndId";

    /**
     * The repository's owner-scoped listing method name.
     *
     * <p>
     * The ordering is part of the method name because Spring Data derives the
     * {@code ORDER BY} from it: without one the query emits none, and an
     * unordered select may answer in any order — which would reshuffle an
     * attachment list between refreshes. The jOOQ and reactive listings sort on
     * the same column, so the three backends agree.
     * </p>
     */
    private static final String LIST_METHOD = "findByOwnerIdOrderByFilenameAsc";

    /** The owner-id parameter name on the lookup method. */
    private static final String OWNER_ID_PARAM = "ownerId";

    /** The simple name of the Spring Data {@code Repository} / {@code @Repository} types. */
    private static final String REPOSITORY = "Repository";

    /** The entity parameter name shared by the generated repository methods. */
    private static final String ENTITY_PARAM = "entity";

    /** The annotation member {@code "value"}. */
    private static final String VALUE_MEMBER = "value";

    /** The indent string for generated code. */
    private static final String INDENT = "    ";

    /** The suffix of an uploaded attachment's generated write service. */
    private static final String ATTACHMENTS_SUFFIX = "FileAttachments";

    /** The suffix of an attachment's generated metadata entity. */
    private static final String ENTITY_SUFFIX = "FileEntity";

    /**
     * Canonical constructor applying an order-preserving defensive copy of the derived attachments.
     *
     * @param metadata              the owning entity.
     * @param processorName         the processor name forwarded to each generator.
     * @param config                the attachment.
     * @param identityMethodBuilder the identity-method builder of the file entity.
     * @param jooqTablesPackage     the package of the jOOQ {@code Tables} class.
     * @param derived               the attachments derived from this one.
     */
    FileStorageCoordinator {

        derived = List.copyOf(derived);
    }

    /**
     * Creates the coordinator of an attachment nothing is derived from.
     *
     * @param metadata              the owning entity.
     * @param processorName         the processor name forwarded to each generator.
     * @param config                the attachment.
     * @param identityMethodBuilder the identity-method builder of the file entity.
     * @param jooqTablesPackage     the package of the jOOQ {@code Tables} class.
     */
    FileStorageCoordinator(
        final EntityMetadata metadata, final String processorName, final StoreFileConfig config,
        final AbstractIdentityMethodBuilder identityMethodBuilder, final String jooqTablesPackage) {

        this(metadata, processorName, config, identityMethodBuilder, jooqTablesPackage, List.of());
    }

    /**
     * Generates the file-attachment stack, or an empty list when
     * {@code @StoreFile} is absent.
     *
     * @return the generated file-attachment Java files.
     */
    List<JavaFile> generate() {

        if (!config.enabled()) {

            return List.of();
        }

        final List<JavaFile> files = new ArrayList<>(generateForBackend());

        files.add(AttachmentFileTablesFile.of(metadata, qualifiedEntityName(), bucketOf(metadata, config), tableName(),
            blobTable(), processorName));

        if (config.role().isImageRenditions()) {

            files.add(new ImageRenditionsGenerator(imageRenditionsType(metadata, config), config.role().image(),
                processorName, metadata.entitySimpleName(), config.name()).generate());
        }
        return List.copyOf(files);
    }

    /**
     * Returns the derivation generated for an attachment declaring image renditions.
     *
     * <p>
     * Named from the attachment's type-name stem, like every other class generated for it: the
     * {@code coverRendition} attachment of {@code Album} is rendered by
     * {@code AlbumCoverRenditionImageRenditions}, whose {@code VARIANT_<size>} constants name the stored
     * renditions.
     * </p>
     *
     * @param  metadata   the owning entity.
     * @param  attachment an attachment declaring {@code image = @ImageRenditions(…)}.
     * @return            the generated derivation's type.
     */
    static ClassName imageRenditionsType(final EntityMetadata metadata, final StoreFileConfig attachment) {

        return ClassName.get(metadata.packageName(),
            qualifiedEntityName(metadata, attachment) + ImageRenditionsGenerator.SUFFIX);
    }

    /**
     * Generates the variant matching the entity's transport and store:
     * reactive over R2DBC, servlet over jOOQ, servlet over Spring Data JDBC, or servlet over JPA.
     *
     * @return the generated file-attachment Java files.
     */
    private List<JavaFile> generateForBackend() {

        if (metadata.adapterPlan().hasReactiveRestInput()) {

            return generateReactive();
        }
        return generateServletStore();
    }

    private List<JavaFile> generateServletStore() {

        if (metadata.adapterPlan().hasJooqOutput()) {

            return generateJooq();
        }

        if (metadata.adapterPlan().hasJdbcOutput()) {

            return generateJdbc();
        }
        return generateServlet();
    }

    /**
     * Generates the jOOQ variant of the attachment stack: the same
     * controller and repository interface as the servlet path, but over
     * an unannotated metadata POJO and a jOOQ-backed implementation.
     *
     * <p>
     * The JPA-annotated entity the servlet path emits cannot be used
     * here — since jOOQ 3.20 its record mapper refuses a POJO carrying
     * Jakarta Persistence annotations unless an explicit provider SPI is
     * configured, and a stack chosen precisely to avoid JPA should not
     * have to pull one in to read its own rows.
     * </p>
     *
     * @return the generated jOOQ file-attachment Java files.
     */
    private List<JavaFile> generateJooq() {

        final ReactiveFileMetadataEntityGenerator entityGen
            = new ReactiveFileMetadataEntityGenerator(metadata.packageName(), qualifiedEntityName(),
                metadata.boxedIdType(), tableName(), processorName, false, config.role().deduplicates());

        final ClassName fileEntityType = entityGen.fileEntityClassName();
        final ClassName fileRepositoryType = ClassName.get(metadata.packageName(), qualifiedEntityName() + REPO_SUFFIX);
        final FileControllerGeneratorConfig.FileTypes fileTypes
            = new FileControllerGeneratorConfig.FileTypes(fileEntityType, fileRepositoryType);
        final FileControllerGeneratorConfig controllerConfig = controllerConfig(fileTypes);
        final AttachmentShape shape = shape(true);
        final List<JavaFile> files
            = new ArrayList<>(List.of(entityGen.generate(), generatePlainRepository(fileRepositoryType, fileEntityType),
                new FileSubResourceControllerGenerator(controllerConfig, shape).generate(),
                new FileLookupControllerGenerator(controllerConfig, false).generate(),
                new JooqFileRepositoryGenerator(qualifiedEntityName(), fileRepositoryType, fileEntityType,
                    metadata.boxedIdType(), jooqTablesPackage, processorName, shape).generate()));

        if (config.isUploadable()) {

            files.add(new FileAttachmentsGenerator(controllerConfig, shape).generate());
            files.addAll(blockingDerivationJobs(controllerConfig, shape));
        }
        return List.copyOf(files);
    }

    /**
     * Generates the Spring Data JDBC variant of the attachment stack: the same controller and repository interface
     * as the servlet path, over an unannotated metadata class and a {@code JdbcClient}-backed implementation, so an
     * application whose entities are all kept by Spring Data JDBC compiles and runs with no JPA type.
     *
     * @return the generated Spring Data JDBC file-attachment Java files.
     */
    private List<JavaFile> generateJdbc() {

        final ReactiveFileMetadataEntityGenerator entityGen
            = new ReactiveFileMetadataEntityGenerator(metadata.packageName(), qualifiedEntityName(),
                metadata.boxedIdType(), tableName(), processorName, false, config.role().deduplicates());

        final ClassName fileEntityType = entityGen.fileEntityClassName();
        final ClassName fileRepositoryType = ClassName.get(metadata.packageName(), qualifiedEntityName() + REPO_SUFFIX);
        final FileControllerGeneratorConfig.FileTypes fileTypes
            = new FileControllerGeneratorConfig.FileTypes(fileEntityType, fileRepositoryType);
        final FileControllerGeneratorConfig controllerConfig = controllerConfig(fileTypes);
        final AttachmentShape shape = shape(true);
        final List<JavaFile> files
            = new ArrayList<>(List.of(entityGen.generate(), generatePlainRepository(fileRepositoryType, fileEntityType),
                new FileSubResourceControllerGenerator(controllerConfig, shape).generate(),
                new FileLookupControllerGenerator(controllerConfig, false).generate(),
                new JdbcFileRepositoryGenerator(
                    new JdbcFileRepositoryGenerator.Tables(tableName(), shape.currentTable()), fileRepositoryType,
                    fileEntityType, metadata.boxedIdType(), processorName, shape).generate()));

        if (config.isUploadable()) {

            files.add(new FileAttachmentsGenerator(controllerConfig, shape).generate());
            files.addAll(blockingDerivationJobs(controllerConfig, shape));
        }
        return List.copyOf(files);
    }

    private static List<JavaFile> blockingDerivationJobs(
        final FileControllerGeneratorConfig controllerConfig, final AttachmentShape shape) {

        return shape.backgroundDerivations()
            .stream()
            .map(derivation -> new DerivationJobGenerator(controllerConfig, derivation, shape.tenancy()).generate())
            .toList();
    }

    private List<JavaFile> generateServlet() {

        final FileEntityClassGenerator entityGen = new FileEntityClassGenerator(
            new FileEntityGeneratorConfig(metadata.packageName(), qualifiedEntityName(), metadata.boxedIdType(),
                tableName(), processorName, identityMethodBuilder, config.role().deduplicates()));

        final ClassName fileEntityType = entityGen.fileEntityClassName();
        final ClassName fileRepositoryType = ClassName.get(metadata.packageName(), qualifiedEntityName() + REPO_SUFFIX);

        final FileControllerGeneratorConfig.FileTypes fileTypes
            = new FileControllerGeneratorConfig.FileTypes(fileEntityType, fileRepositoryType);
        final FileControllerGeneratorConfig controllerConfig = controllerConfig(fileTypes);
        final AttachmentShape shape = shape(true);
        final List<JavaFile> files
            = new ArrayList<>(List.of(entityGen.generate(), generateRepository(fileRepositoryType, fileEntityType),
                new FileSubResourceControllerGenerator(controllerConfig, shape).generate(),
                new FileLookupControllerGenerator(controllerConfig, false).generate()));

        if (config.isUploadable()) {

            files.add(new FileAttachmentsGenerator(controllerConfig, shape).generate());
            files.addAll(blockingDerivationJobs(controllerConfig, shape));
        }

        files.addAll(AttachmentTableEntities.of(metadata, qualifiedEntityName(), shape, processorName));
        return List.copyOf(files);
    }

    private List<JavaFile> generateReactive() {

        final ReactiveFileMetadataEntityGenerator entityGen
            = new ReactiveFileMetadataEntityGenerator(metadata.packageName(), qualifiedEntityName(),
                metadata.boxedIdType(), tableName(), processorName, true, config.role().deduplicates());

        final ClassName fileEntityType = entityGen.fileEntityClassName();
        final FileControllerGeneratorConfig.FileTypes fileTypes
            = new FileControllerGeneratorConfig.FileTypes(fileEntityType, fileEntityType);
        final FileControllerGeneratorConfig controllerConfig = controllerConfig(fileTypes);
        final AttachmentShape shape = shape(false);
        final List<JavaFile> files = new ArrayList<>(List.of(entityGen.generate(),
            new ReactiveFileSubResourceControllerGenerator(controllerConfig, shape).generate(),
            new FileLookupControllerGenerator(controllerConfig, true).generate()));

        if (config.isUploadable()) {

            files.add(new ReactiveFileAttachmentsGenerator(controllerConfig, shape).generate());

            for (final DerivedAttachment derivation: shape.backgroundDerivations()) {

                files.add(new ReactiveDerivationJobGenerator(controllerConfig, shape, derivation).generate());
            }
        }
        return List.copyOf(files);
    }

    /**
     * Generates the file-metadata repository as a plain interface,
     * without extending Spring Data's {@code Repository}.
     *
     * <p>
     * The jOOQ and Spring Data JDBC stacks supply their own implementation of this interface.
     * Leaving it extending Spring Data's marker would have Spring Data
     * proxy it as a second bean whenever the JPA starter is also on the
     * classpath — as it is in a test runtime — and the controller would
     * then face two candidates for one interface.
     * </p>
     *
     * @param  repoType       the repository interface type.
     * @param  fileEntityType the file-metadata entity type.
     * @return                the generated repository interface.
     */
    private JavaFile generatePlainRepository(final ClassName repoType, final ClassName fileEntityType) {

        return writeRepository(repositoryBuilder(repoType, fileEntityType, false));
    }

    private JavaFile generateRepository(final ClassName repoType, final ClassName fileEntityType) {

        final ClassName repository = ClassName.get("org.springframework.data.repository", REPOSITORY);
        final TypeSpec.Builder builder = repositoryBuilder(repoType, fileEntityType, true)
            .addAnnotation(AnnotationSpec.builder(ClassName.get("org.springframework.stereotype", REPOSITORY)).build())
            .addSuperinterface(ParameterizedTypeName.get(repository, fileEntityType, ClassName.get(UUID.class)));

        return writeRepository(builder);
    }

    /**
     * Builds the file-metadata repository's four abstract methods,
     * shared by the Spring Data and plain variants.
     *
     * @param  repoType       the repository interface type.
     * @param  fileEntityType the file-metadata entity type.
     * @return                the interface builder.
     */
    private TypeSpec.Builder repositoryBuilder(
        final ClassName repoType, final ClassName fileEntityType, final boolean withQueries) {

        final ClassName idType = ClassName.get(UUID.class);
        final ParameterizedTypeName optionalEntity
            = ParameterizedTypeName.get(ClassName.get(Optional.class), fileEntityType);
        final ParameterizedTypeName listedEntity = ParameterizedTypeName.get(ClassName.get(List.class), fileEntityType);

        return TypeSpec.interfaceBuilder(repoType.simpleName())
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(AnnotationSpec.builder(ProcessorClassNames.GENERATED)
                .addMember(VALUE_MEMBER, "$S", processorName)
                .build())
            .addMethod(MethodSpec.methodBuilder(SAVE_METHOD)
                .addModifiers(Modifier.PUBLIC, Modifier.ABSTRACT)
                .returns(fileEntityType)
                .addParameter(fileEntityType, ENTITY_PARAM)
                .build())
            .addMethod(MethodSpec.methodBuilder(FIND_METHOD)
                .addModifiers(Modifier.PUBLIC, Modifier.ABSTRACT)
                .returns(optionalEntity)
                .addParameter(metadata.boxedIdType(), OWNER_ID_PARAM)
                .addParameter(idType, "id")
                .build())
            .addMethod(MethodSpec.methodBuilder(LIST_METHOD)
                .addModifiers(Modifier.PUBLIC, Modifier.ABSTRACT)
                .returns(listedEntity)
                .addParameter(metadata.boxedIdType(), OWNER_ID_PARAM)
                .build())
            .addMethods(CurrentUploadQueries.rowRemoval(fileEntityType, tableName(), withQueries))
            .addMethods(currentUploadMethods(fileEntityType, withQueries));
    }

    private List<MethodSpec> currentUploadMethods(final ClassName fileEntityType, final boolean withQueries) {

        final AttachmentShape shape = shape(true);

        if (shape.currentTable().isEmpty()) {

            return List.of();
        }
        final CurrentUploadQueries queries
            = new CurrentUploadQueries(metadata.boxedIdType(), fileEntityType, tableName(), shape.currentTable());
        final List<MethodSpec> methods = new ArrayList<>(queries.readMethods(withQueries, shape.readsCurrent()));

        if (shape.keepsCurrent()) {

            methods.addAll(queries.ownerMethods(withQueries));
        }
        return methods;
    }

    private JavaFile writeRepository(final TypeSpec.Builder builder) {

        return JavaFile.builder(metadata.packageName(), builder.build())
            .indent(INDENT)
            .skipJavaLangImports(true)
            .build();
    }

    /**
     * Returns the stem every class generated for one attachment is named from.
     *
     * <p>
     * The entity name alone for the single unnamed attachment, so an entity declaring one {@code @StoreFile}
     * emits exactly the artefacts it always did — same type names, same table, same path. A named one adds
     * its name, because two attachments on one entity would otherwise generate two types with one name and
     * the second would not compile. The SpotBugs filter registration names the same classes, so it reads
     * this stem rather than rebuilding it.
     * </p>
     *
     * @param  metadata the owning entity.
     * @param  config   the attachment.
     * @return          the stem, for example {@code Recording} or {@code RecordingArtwork}.
     */
    static String qualifiedEntityName(final EntityMetadata metadata, final StoreFileConfig config) {

        return AttachmentNames.stem(metadata.entitySimpleName(), config);
    }

    private String qualifiedEntityName() {

        return qualifiedEntityName(metadata, config);
    }

    private FileControllerGeneratorConfig controllerConfig(final FileControllerGeneratorConfig.FileTypes fileTypes) {

        return new FileControllerGeneratorConfig(metadata.packageName(), qualifiedEntityName(),
            new FileControllerGeneratorConfig.AttachmentPath(metadata.entitySimpleName(), metadata.restPath(),
                pathSegment()),
            RowScope.of(metadata), storagePolicy(), fileTypes, processorName);
    }

    /**
     * Returns the attachment's shape as the generators need it.
     *
     * <p>
     * A derived attachment's repository is its own generated repository on a servlet stack, and its
     * metadata entity on the reactive one, which writes every row through the entity template.
     * </p>
     *
     * @param  repositories whether the stack writes derived rows through generated repositories.
     * @return              the shape.
     */
    private AttachmentShape shape(final boolean repositories) {

        final List<DerivedAttachment> derivations = new ArrayList<>();

        for (final StoreFileConfig attachment: derived) {

            final String stem = qualifiedEntityName(metadata, attachment);
            final ClassName entityType = ClassName.get(metadata.packageName(), stem + ENTITY_SUFFIX);
            final ClassName repositoryType;

            if (repositories) {

                repositoryType = ClassName.get(metadata.packageName(), stem + REPO_SUFFIX);
            } else {

                repositoryType = entityType;
            }
            derivations.add(
                new DerivedAttachment(attachment.name(), bucketOf(metadata, attachment), entityType, repositoryType,
                    derivationTypeOf(attachment), DerivationJobGenerator.handlerType(metadata.packageName(), stem),
                    attachment.role().isDerivedInBackground()));
        }

        return new AttachmentShape(config.role().single(), origin(),
            config.role().inspectors().stream().map(ClassName::bestGuess).toList(), derivations,
            ClassName.get(metadata.packageName(), qualifiedEntityName() + ATTACHMENTS_SUFFIX),
            new AttachmentShape.Tables(currentTable(), blobTable(), AttachmentShape.Tenancy.of(metadata)),
            config.role().image().variants());
    }

    // The ledger of shared objects exists only for an attachment storing identical content once.
    private String blobTable() {

        if (config.role().deduplicates()) {

            return AttachmentNames.blobTable(metadata.entitySimpleName(), config);
        }
        return "";
    }

    private AttachmentShape.Origin origin() {

        if (config.role().isDerivedInBackground()) {

            return AttachmentShape.Origin.DERIVED_IN_BACKGROUND;
        }

        if (config.role().isDerived()) {

            return AttachmentShape.Origin.DERIVED_ON_UPLOAD;
        }
        return AttachmentShape.Origin.UPLOADED;
    }

    private ClassName derivationTypeOf(final StoreFileConfig attachment) {

        if (attachment.role().isImageRenditions()) {

            return imageRenditionsType(metadata, attachment);
        }

        return ClassName.bestGuess(attachment.role().derivation());
    }

    private FileControllerGeneratorConfig.StoragePolicy storagePolicy() {

        return new FileControllerGeneratorConfig.StoragePolicy(bucketOf(metadata, config), config.disposition(),
            config.contentTypes(), DataSizeLiteral.toBytes(config.maxSize()));
    }

    private static String bucketOf(final EntityMetadata owner, final StoreFileConfig attachment) {

        if (attachment.bucket().isEmpty()) {

            return toSnakeCase(qualifiedEntityName(owner, attachment));
        }
        return attachment.bucket();
    }

    private String tableName() {

        return AttachmentNames.fileTable(metadata.entitySimpleName(), config);
    }

    // A derived attachment follows its source's current upload; an uploaded one keeps its own when it holds
    // one file or files are derived from it; any other attachment keeps every upload.
    private String currentTable() {

        if (config.role().isDerived()) {

            return AttachmentNames.currentTable(metadata.entitySimpleName(), config.role().derivedFrom());
        }

        if (config.role().single() || !derived.isEmpty()) {

            return AttachmentNames.currentTable(metadata.entitySimpleName(), config);
        }
        return "";
    }

    /**
     * The path segment the attachment's endpoints sit under.
     *
     * <p>
     * The attachment's own name, so {@code @StoreFile(name = "artwork")} is served at
     * {@code …/{id}/artwork}. The default name is {@code files}, which is the segment a single
     * attachment has always used.
     * </p>
     *
     * @return the path segment.
     */
    private String pathSegment() {

        return config.name();
    }

    private static String toSnakeCase(final String camelCase) {

        final StringBuilder result = new StringBuilder();

        for (int i = 0; i < camelCase.length(); i++) {

            final char ch = camelCase.charAt(i);

            if (Character.isUpperCase(ch) && i > 0) {

                result.append('_');
            }
            result.append(Character.toLowerCase(ch));
        }
        return result.toString();
    }
}

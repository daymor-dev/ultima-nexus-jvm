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
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.QuerySurfaces;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.JooqTablesPackage;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.ListFacets;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.PersistPhase;
import dev.daymor.ultimanexus.jvm.processor.common.async.AsyncConfig;
import dev.daymor.ultimanexus.jvm.processor.common.batch.BatchConfig;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.identity.AbstractIdentityMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.BackendFilterShapes;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.RelatedResponseTypes;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;
import dev.daymor.ultimanexus.jvm.processor.java.grpc.GrpcWireShapes;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.ElementCollectionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.EmbeddedElementCollections;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.EntityJpaDetections;
import dev.daymor.ultimanexus.jvm.processor.java.spring.CompositeIdConverterGenerator;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Orchestrates the generation of a complete CRUD stack from
 * {@link EntityMetadata}.
 *
 * <p>
 * This class is the composition point for all Tier 1 generators.
 * {@link #generateAll(EntityMetadata)} emits the six-file core
 * stack (entity, repository, output port, service, input adapter,
 * controller) plus any sub-resource controllers, many-to-many
 * artefacts, and embeddable companions declared on the entity.
 * Both the {@code StackProcessor} (Tier 2) and the
 * {@code ApplicationProcessor} (Tier 3) delegate here.
 * </p>
 *
 * <p>
 * The composition is fanned out to four collaborators that live
 * next to this class: {@link StackGenerators} (per-entity
 * stack), {@link SubResourceCoordinator},
 * {@link ManyToManyCoordinator}, and
 * {@link EmbeddableCoordinator}. Entity emission itself stays on
 * the orchestrator because it owns the
 * {@link AbstractIdentityMethodBuilder} and the SPI extension
 * registry wiring.
 * </p>
 *
 * {@snippet :
 *
 * StackGenerationOrchestrator orchestrator = new StackGenerationOrchestrator(identityMethodBuilder, "proc.Name");
 *
 * List<JavaFile> files = orchestrator.generateAll(metadata);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings({
    "PMD.CouplingBetweenObjects", "PMD.ExcessiveImports", "PMD.TooManyMethods"
})
@SuppressFBWarnings(
    value = "EI_EXPOSE_REP2",
    justification = "The theme collector is deliberately shared: the processor owns one per round and "
        + "hands it to every orchestrator it creates, so the theme is scaffolded once per application "
        + "rather than once per entity.")
public final class StackGenerationOrchestrator {

    /** The annotation package used for exclusion filtering. */
    private static final String ANNOTATION_PACKAGE = "dev.daymor.ultimanexus.jvm.annotation";

    /** Package prefixes to exclude from annotation propagation. */
    private static final Set<String> EXCLUDED_PACKAGES = Set.of("lombok", ANNOTATION_PACKAGE);

    /**
     * The identity method builder for the entity generator.
     */
    private final AbstractIdentityMethodBuilder identityMethodBuilder;

    /**
     * The canonical name of the invoking processor.
     */
    private final String processorName;

    /**
     * The SPI extension registry — vendor extensions decorate the
     * generated entity via
     * {@link dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtension}
     * hooks.
     */
    private final EntityGenerationExtensions extensions;

    /** Where every entity's Compose frontend is noted, so the theme is scaffolded once. */
    private final ComposeThemeEmitter themes;

    /** Emits the strongly-typed-id embeddable wrapper and domain record. */
    private final StronglyTypedCompanionEmitter stronglyTypedCompanions;

    /** Writes the record sources an entity implies. */
    private final RecordSourceWriter recordSources;

    /**
     * Creates a new CRUD generation orchestrator bound to an empty
     * extension registry (no vendor SPI contributions).
     *
     * {@snippet :
     *
     * StackGenerationOrchestrator orchestrator
     *     = new StackGenerationOrchestrator(new DefaultIdentityMethodBuilder(), "proc.Name");
     * }
     *
     * @param identityMethodBuilder the identity method builder for
     *                              the entity generator
     * @param processorName         the canonical processor name
     *                              for {@code @Generated}
     */
    public StackGenerationOrchestrator(
        final AbstractIdentityMethodBuilder identityMethodBuilder, final String processorName) {

        this(identityMethodBuilder, processorName, EntityGenerationExtensions.empty(), new ComposeThemeEmitter());
    }

    /**
     * Creates a new CRUD generation orchestrator with an SPI extension
     * registry and a theme collector of its own.
     *
     * <p>
     * For a processor that scaffolds one application per round and therefore
     * has no collector to share: the orchestrator makes its own, so the caller
     * does not have to construct one it never reads.
     * </p>
     *
     * {@snippet :
     *
     * StackGenerationOrchestrator orchestrator
     *     = new StackGenerationOrchestrator(new DefaultIdentityMethodBuilder(), "proc.Name", extensions);
     * }
     *
     * @param identityMethodBuilder the identity method builder for
     *                              the entity generator
     * @param processorName         the canonical processor name
     *                              for {@code @Generated}
     * @param extensions            the SPI extension registry
     */
    public StackGenerationOrchestrator(
        final AbstractIdentityMethodBuilder identityMethodBuilder, final String processorName,
        final EntityGenerationExtensions extensions) {

        this(identityMethodBuilder, processorName, extensions, new ComposeThemeEmitter());
    }

    /**
     * Creates a new CRUD generation orchestrator threading the
     * given SPI extension registry into the entity generator so
     * Hibernate / Spring / other vendor extensions can decorate the
     * generated entity.
     *
     * {@snippet :
     *
     * StackGenerationOrchestrator orchestrator
     *     = new StackGenerationOrchestrator(new DefaultIdentityMethodBuilder(), "proc.Name", extensions, themes);
     * }
     *
     * @param identityMethodBuilder the identity method builder for
     *                              the entity generator
     * @param processorName         the canonical processor name
     *                              for {@code @Generated}
     * @param extensions            the SPI extension registry
     * @param themes                the collector every entity's Compose frontend is
     *                              noted on; a processor creates one orchestrator
     *                              per entity but scaffolds one theme per
     *                              application, so the collector outlives the
     *                              orchestrator and is flushed when the round ends.
     */
    public StackGenerationOrchestrator(
        final AbstractIdentityMethodBuilder identityMethodBuilder, final String processorName,
        final EntityGenerationExtensions extensions, final ComposeThemeEmitter themes) {

        this.identityMethodBuilder = identityMethodBuilder;
        this.processorName = processorName;
        this.extensions = extensions;
        this.themes = themes;
        this.stronglyTypedCompanions = new StronglyTypedCompanionEmitter(processorName);
        this.recordSources = new RecordSourceWriter(processorName);
    }

    /**
     * Generates the full CRUD stack from the given entity
     * metadata using neutral (empty) JPA detections — equivalent
     * to {@code generateAll(metadata, EntityJpaDetections.empty())}.
     *
     * <p>
     * Convenience overload for test harnesses that build
     * {@link EntityMetadata} without a source declaration
     * in hand. Production callers should use
     * {@link #generateAll(EntityMetadata, EntityJpaDetections)}
     * so the entity-shape annotations
     * ({@code @Id(strategy)}, {@code @Schema},
     * {@code @BusinessKey}, {@code @CompositeKey},
     * field-level {@code @Indexed} / {@code @Unique} /
     * {@code @Check}) flow through to the generated entity.
     * </p>
     *
     * @param  metadata the entity metadata
     * @return          the list of generated Java files
     */
    public List<JavaFile> generateAll(final EntityMetadata metadata) {

        return generateAll(metadata, EntityJpaDetections.empty(), QueryConfig.disabled());
    }

    /**
     * Generates the full CRUD stack from the given entity
     * metadata, applying the pre-resolved JPA detections to
     * shape the generated entity.
     *
     * <p>
     * The returned list contains, in order: the composite-key
     * class (only when {@code detections.compositeKeyFile()} is
     * non-null), the entity, the five core stack files
     * (repository, output port, service, input adapter,
     * controller), any sub-resource controllers for
     * {@code @ManyToOne} sub-resources, the many-to-many artefacts
     * (join entity, join repository, link stack, link controller)
     * for every link-mode relationship, and the embeddable
     * companion classes.
     * </p>
     *
     * {@snippet :
     * EntityJpaDetections detections = EntityJpaDetections.resolve(typeElement, processingEnv, name, extensions);
     *
     * List<JavaFile> files = orchestrator.generateAll(metadata, detections);
     *
     * for (JavaFile file: files) {
     *
     *     file.writeTo(filer);
     * }
     * }
     *
     * @param  metadata   the entity metadata
     * @param  detections the pre-resolved JPA detections
     * @return            the list of generated Java files
     */
    public List<JavaFile> generateAll(final EntityMetadata metadata, final EntityJpaDetections detections) {

        return generateAll(metadata, detections, QueryConfig.disabled(), null);
    }

    /**
     * Three-arg overload — equivalent to
     * {@link #generateAll(EntityMetadata, EntityJpaDetections, QueryConfig, SourceEnvironment)}
     * with a {@code null} processing environment, which disables
     * nested {@code @ElementCollection} resolution on embeddables.
     *
     * @param  metadata     the entity metadata
     * @param  detections   the pre-resolved JPA detections
     * @param  filterConfig the resolved filter configuration
     * @return              the list of generated Java files
     */
    public List<JavaFile> generateAll(
        final EntityMetadata metadata, final EntityJpaDetections detections, final QueryConfig filterConfig) {

        return generateAll(metadata, detections, filterConfig, null);
    }

    /**
     * Four-arg overload — equivalent to
     * {@link #generateAll(EntityMetadata, EntityJpaDetections, QueryConfig, BulkConfig, SourceEnvironment)}
     * with a {@link BulkConfig#disabled()} bulk configuration (no
     * bulk or filtered-write surface generated).
     *
     * @param  metadata     the entity metadata
     * @param  detections   the pre-resolved JPA detections
     * @param  filterConfig the resolved filter configuration
     * @param  environment  the host compiler services, or
     *                      {@code null} to skip nested
     *                      element-collection resolution
     * @return              the list of generated Java files
     */
    public List<JavaFile> generateAll(
        final EntityMetadata metadata, final EntityJpaDetections detections, final QueryConfig filterConfig,
        final @Nullable SourceEnvironment environment) {

        return generateAll(metadata, detections, filterConfig, BulkConfig.disabled(), environment);
    }

    /**
     * Generates the full CRUD stack from the given entity
     * metadata, applying the pre-resolved JPA detections, filter
     * configuration, and bulk configuration to shape the generated
     * entity, the typed filter-request surface, and the bulk /
     * filtered-write surface.
     *
     * <p>
     * The returned list contains, in order: the composite-key
     * class (only when {@code detections.compositeKeyFile()} is
     * non-null), the entity, the five core stack files
     * (repository, output port, service, input adapter,
     * controller), the typed filter-request record + the
     * specifications utility + the custom-spec resolver bean
     * (only when {@code filterConfig.enabled()}), any sub-resource
     * controllers, the many-to-many artefacts, and the embeddable
     * companion classes.
     * </p>
     *
     * <p>
     * When {@code processingEnv} is non-null, each auto-embeddable's
     * source declaration is re-resolved and scanned by
     * {@link EmbeddedElementCollections} so nested
     * {@code @ElementCollection} components on the source record
     * (e.g. {@code List<String> phoneNumbers} inside
     * {@code @Embeddable Address}) flow through to the generated
     * embeddable's field via the JPA-spec join behaviour (the
     * collection-table joins back to the owner entity's identity
     * column). Pass {@code null} from test harnesses that build
     * metadata without a source declaration — nested
     * {@code @ElementCollection} resolution is skipped and the
     * generated embeddable carries no JPA collection annotations.
     * </p>
     *
     * {@snippet :
     *
     * EntityJpaDetections detections = EntityJpaDetections.resolve(typeElement, processingEnv, name, extensions);
     *
     * QueryConfig filter = QueryConfigResolver.resolve(typeElement, packageName, entitySimpleName);
     *
     * BulkConfig bulk = SourceBulkConfigResolver.resolve(typeElement, environment);
     *
     * List<JavaFile> files = orchestrator.generateAll(metadata, detections, filter, bulk, environment);
     * }
     *
     * @param  metadata     the entity metadata
     * @param  detections   the pre-resolved JPA detections
     * @param  filterConfig the resolved filter configuration
     * @param  bulkConfig   the resolved bulk configuration
     * @param  environment  the host compiler services used to
     *                      re-resolve each auto-embeddable's source
     *                      source declaration, or {@code null} to
     *                      skip nested element-collection resolution
     * @return              the list of generated Java files
     */
    public List<JavaFile> generateAll(
        final EntityMetadata metadata, final EntityJpaDetections detections, final QueryConfig filterConfig,
        final BulkConfig bulkConfig, final @Nullable SourceEnvironment environment) {

        return generateAll(metadata, detections, filterConfig, bulkConfig, ProjectionConfig.disabled(), environment);
    }

    /**
     * Generates the full CRUD stack and, when the source entity
     * declares {@code @Queryable(projections = {...})}, the
     * per-projection four-file stack (repository, service, input
     * adapter, controller) for every listed
     * {@code dev.daymor.ultimanexus.jvm.application.contract.projection.Projection}
     * record.
     *
     * <p>
     * Equivalent to
     * {@link #generateAll(EntityMetadata, EntityJpaDetections, QueryConfig, BulkConfig, SourceEnvironment)}
     * with the projection stacks appended after the core stack and
     * before the sub-resource / many-to-many / embeddable
     * artefacts.
     * </p>
     *
     * @param  metadata         the entity metadata
     * @param  detections       the pre-resolved JPA detections
     * @param  filterConfig     the resolved filter configuration
     * @param  bulkConfig       the resolved bulk configuration
     * @param  projectionConfig the resolved projection configuration;
     *                          {@link ProjectionConfig#disabled()}
     *                          when no projections are declared.
     * @param  environment      the host compiler services used to
     *                          re-resolve each auto-embeddable's
     *                          source declaration, or
     *                          {@code null} to skip nested
     *                          element-collection resolution
     * @return                  the list of generated Java files
     */
    public List<JavaFile> generateAll(
        final EntityMetadata metadata, final EntityJpaDetections detections, final QueryConfig filterConfig,
        final BulkConfig bulkConfig, final ProjectionConfig projectionConfig,
        final @Nullable SourceEnvironment environment) {

        return generateAll(metadata, detections, filterConfig, bulkConfig, projectionConfig, environment,
            EmissionOptions.disabled());
    }

    /**
     * Generates the full CRUD stack and, when the source entity
     * declares a split DTO topology, narrows the generated
     * {@code {Entity}PatchApplier} {@code MERGE_DTO} path to the
     * fields present in the {@code *PatchRequest} record.
     *
     * <p>
     * Equivalent to
     * {@link #generateAll(EntityMetadata, EntityJpaDetections, QueryConfig, BulkConfig, ProjectionConfig, SourceEnvironment)}
     * with the patch-request member set threaded into the applier
     * generator. A read-only or server-allocated field excluded from
     * the {@code *PatchRequest} record has no accessor for the
     * applier to read, so the applier must skip it.
     * </p>
     *
     * @param  metadata            the entity metadata
     * @param  detections          the pre-resolved JPA detections
     * @param  filterConfig        the resolved filter configuration
     * @param  bulkConfig          the resolved bulk configuration
     * @param  projectionConfig    the resolved projection configuration
     * @param  environment         the host compiler services, or
     *                             {@code null} to skip nested
     *                             element-collection resolution
     * @param  patchRequestMembers the field names present in the
     *                             {@code *PatchRequest} record, or
     *                             {@code null} for SAME / SINGLE mode
     * @return                     the list of generated Java files
     */
    public List<JavaFile> generateAll(
        final EntityMetadata metadata, final EntityJpaDetections detections, final QueryConfig filterConfig,
        final BulkConfig bulkConfig, final ProjectionConfig projectionConfig,
        final @Nullable SourceEnvironment environment, final @Nullable Set<String> patchRequestMembers) {

        return generateAll(metadata, detections, filterConfig, bulkConfig, projectionConfig, environment,
            EmissionOptions.standalone(patchRequestMembers, AsyncConfig.disabled(), StoreFileConfigs.none(),
                BatchConfig.disabled(), PolicyOptions.none(), OperationOptions.none()));
    }

    /**
     * Bundled-options overload of
     * {@link #generateAll(EntityMetadata, EntityJpaDetections, QueryConfig, BulkConfig, ProjectionConfig, SourceEnvironment, Set)}
     * that bundles the optional patch-request members and the
     * resolved application-wide OpenAPI security declaration into
     * a single {@link EmissionOptions} carrier — pushes the
     * trailing parameter pair down into a record so the call site
     * stays under the framework's parameter-count ceiling.
     *
     * @param  metadata         the entity metadata
     * @param  detections       the pre-resolved JPA detections
     * @param  filterConfig     the resolved filter configuration
     * @param  bulkConfig       the resolved bulk configuration
     * @param  projectionConfig the resolved projection configuration
     * @param  environment      the host compiler services, or
     *                          {@code null} to skip nested
     *                          element-collection resolution
     * @param  options          the bundled emission options
     * @return                  the list of generated Java files
     */
    public List<JavaFile> generateAll(
        final EntityMetadata metadata, final EntityJpaDetections detections, final QueryConfig filterConfig,
        final BulkConfig bulkConfig, final ProjectionConfig projectionConfig,
        final @Nullable SourceEnvironment environment, final EmissionOptions options) {

        final List<JavaFile> files = new ArrayList<>();

        if (detections.compositeKey().companionFile() != null) {

            files.add(detections.compositeKey().companionFile());
            files.add(compositeIdConverter(metadata, detections));
        } else if (detections.compositeKey().isStronglyTyped()) {

            files.add(compositeIdConverter(metadata, detections));
        }
        files.add(entityClassEmitter().generateEntity(metadata, detections, environment));
        warnIfCqrsInapplicable(metadata, filterConfig, environment);
        final PersistPhase persistPhase = resolvePersistPhase(environment);
        final Set<String> readOnlyFieldNames = FrontendReadOnlyResolver.resolve(metadata, environment);
        new StackGenerators(metadata, processorName, filterConfig, bulkConfig, options, projectionConfig, persistPhase,
            readOnlyFieldNames, resolveJooqTablesPackage(environment, metadata.packageName()),
            GrpcWireShapes.required(metadata, environment), environment).appendTo(files);
        final ClientCapabilities capabilities = KmpBulkSave.capabilitiesFor(metadata, bulkConfig,
            new ClientCapabilities(options.storeFileConfigs(), options.exportConfig(),
                options.operations().historyConfig(), options.operations().privacyConfig(),
                options.operations().webhookConfig()));
        KmpClientEmitter.emit(metadata, metadata.adapterPlan().clientDirective(), filterConfig, projectionConfig,
            capabilities, environment);

        if (metadata.adapterPlan().clientDirective() != null) {

            themes.shellEmitter().noteClient(metadata.packageName(), metadata.entitySimpleName());
        }
        final QueryConfig servable = BackendFilterShapes.servableOn(filterConfig, metadata);
        final FrontendViewModel frontendView = FrontendViewModel.of(metadata, readOnlyFieldNames);
        FrontendViewShapeValidator.validate(metadata, frontendView, servable, environment);
        ComposeFrontendEmitter.emit(metadata, withFacets(frontendView, servable), options.storeFileConfigs(),
            environment, themes, capabilities);
        new ProjectionCoordinator(metadata, processorName, projectionConfig, filterConfig.filterEnabled())
            .appendTo(files);
        final QuerySurfaces surfaces = QuerySurfaces.of(metadata, filterConfig);
        final Consumer<String> notes = message -> noteOn(metadata, message, environment);
        new SubResourceCoordinator(metadata, processorName, surfaces, notes).appendTo(files);
        new ChildrenCreationCoordinator(metadata, processorName, notes).appendTo(files);
        new ChildrenEditorCoordinator(metadata, processorName, notes).appendTo(files);
        new ManyToManyCoordinator(metadata, processorName, identityMethodBuilder,
            resolveJooqTablesPackage(environment, metadata.packageName()), surfaces, notes).appendTo(files);

        // One coordinator per declared attachment: each emits its own metadata table, repository and
        // endpoints, so a track's audio and its cover art keep their own content types and size limits
        // rather than sharing the looser of the two. A source is handed the attachments derived from it,
        // because its write pipeline is what stores and records them.
        for (final StoreFileConfig attachment: options.storeFileConfigs()) {

            files.addAll(new FileStorageCoordinator(metadata, processorName, attachment, identityMethodBuilder,
                resolveJooqTablesPackage(environment, metadata.packageName()),
                options.storeFileConfigs().derivedFrom(attachment.name())).generate());
        }
        files.addAll(new BatchCoordinator(metadata, processorName, options.batchConfig()).generate());
        new EmbeddableCoordinator(metadata, processorName, resolveEmbeddableElementCollections(metadata, environment))
            .appendTo(files);

        return List.copyOf(files);
    }

    /**
     * Resolves the {@link PersistPhase} from the processor options,
     * defaulting to {@link PersistPhase#FULL} when generating outside a
     * round (the standalone test path supplies no processing environment).
     *
     * @param  environment the host compiler services, or
     *                     {@code null} when generating outside a round.
     * @return             the resolved phase, never {@code null}.
     */
    private static PersistPhase resolvePersistPhase(final @Nullable SourceEnvironment environment) {

        if (environment == null) {

            return PersistPhase.FULL;
        }
        return PersistPhase.from(environment.options());
    }

    /**
     * Resolves the package holding the jOOQ code generator's
     * {@code Tables} class, falling back to the conventional
     * {@code <entity package>.jooq} when the build names none.
     *
     * @param  environment   the host compiler services, or {@code null}
     *                       when generating outside a round.
     * @param  entityPackage the package of the entity being generated.
     * @return               the resolved package, never {@code null}.
     */
    private static
        String resolveJooqTablesPackage(final @Nullable SourceEnvironment environment, final String entityPackage) {

        if (environment == null) {

            return JooqTablesPackage.resolve(Map.of(), entityPackage);
        }
        return JooqTablesPackage.resolve(environment.options(), entityPackage);
    }

    /**
     * Reports a note on the entity's own declaration.
     *
     * <p>
     * A note rather than a warning: what it reports is legal where it was
     * declared and merely unservable here, and a consumer building with
     * {@code -Werror} must not fail on it.
     * </p>
     *
     * @param metadata    the entity the note is about.
     * @param message     the note.
     * @param environment the host compiler services, or {@code null} when
     *                    generating outside a round.
     */
    private static void noteOn(
        final EntityMetadata metadata, final String message, final @Nullable SourceEnvironment environment) {

        if (environment == null) {

            return;
        }
        environment.findType(metadata.sourceTypeName().canonicalName())
            .ifPresent(source -> environment.note(message, source));
    }

    // The view model alone cannot know which filters the backend serves, so the list's filters are resolved here,
    // against the same servable surface the query request and the typed client are built from.
    private static @Nullable
        FrontendViewModel withFacets(final @Nullable FrontendViewModel view, final QueryConfig servable) {

        if (view == null) {

            return null;
        }
        return view.withFacets(ListFacets.resolve(view, servable).facets());
    }

    /**
     * Emits a build warning when {@code @Queryable(cqrs = true)} is set
     * but the entity's shape cannot support the read/write split, so the
     * generator silently falls back to the unified persistence stack.
     *
     * <p>
     * The split requires a JPA output adapter and a collapsed (NONE-mode)
     * DTO topology — the boundary type must be the entity itself. With a
     * unified or split {@code {Entity}Dto} the mapping persistence adapter
     * owns the boundary translation and is not split.
     * </p>
     *
     * @param metadata     the entity metadata.
     * @param filterConfig the resolved query configuration.
     * @param environment  the host compiler services, or
     *                     {@code null} when generating outside a round.
     */
    private void warnIfCqrsInapplicable(
        final EntityMetadata metadata, final QueryConfig filterConfig, final @Nullable SourceEnvironment environment) {

        if (environment == null || !filterConfig.cqrsEnabled()) {

            return;
        }
        final boolean applicable = metadata.adapterPlan().hasJpaOutput() && metadata.naming().dtoTypology().isSame();

        if (applicable) {

            return;
        }
        final String message = "@Queryable(cqrs = true) on "
            + metadata.entitySimpleName()
            + " requires a JPA-backed entity with no separate DTO type; "
            + "the read/write split was skipped and the unified persistence stack generated instead.";
        environment.findType(metadata.sourceTypeName().canonicalName())
            .ifPresent(source -> environment.note(message, source));
    }

    private Map<ClassName, Map<String, ElementCollectionDescriptor>> resolveEmbeddableElementCollections(
        final EntityMetadata metadata, final @Nullable SourceEnvironment environment) {

        if (environment == null) {

            return Map.of();
        }
        return EmbeddedElementCollections.resolve(metadata, environment, extensions);
    }

    /**
     * Writes the SINGLE-mode DTO record and the Domain↔Dto and
     * Domain↔Entity MapStruct mapper interfaces for the given
     * metadata.
     *
     * <p>
     * No-op when {@code metadata.naming().dtoTypology().isSame()}
     * (NONE mode — no DTO artefacts).
     * </p>
     *
     * @param environment          the environment the artefacts are written
     *                             through, and topology-level validation
     *                             errors are reported through. It also reads
     *                             the per-component Javadoc backing the
     *                             OpenAPI {@code @Schema(description, example)}
     *                             enrichment on every generated DTO record.
     * @param metadata             the entity metadata carrying the resolved
     *                             per-layer typology.
     * @param dtoConfig            the resolved {@code @GenerateDto}
     *                             configuration; used to honour the
     *                             auto-default membership for the SINGLE DTO.
     * @param sourceType           the user-annotated source type; passed to
     *                             the membership resolver for compile-time
     *                             error reporting.
     * @param bulkConfig           the resolved bulk configuration; with the
     *                             entity's PATCH-by-id operation it tells the
     *                             writer whether a {@code {Entity}PatchApplier}
     *                             is generated, gating the {@code MERGE_DTO}
     *                             builder check.
     * @param relatedResponseTypes the response record each related
     *                             entity declares, so a to-one response
     *                             component publishes that entity's response
     *                             shape rather than its source record.
     */
    public void writeDtoArtefacts(
        final SourceEnvironment environment, final EntityMetadata metadata, final DtoConfig dtoConfig,
        final SourceType sourceType, final BulkConfig bulkConfig, final RelatedResponseTypes relatedResponseTypes) {

        new DtoArtefactWriter(processorName, relatedResponseTypes).write(environment, metadata, dtoConfig, sourceType,
            bulkConfig);
    }

    /**
     * Writes every record source the entity implies.
     *
     * @param environment the environment the records are written through.
     * @param origin      the declaration the records were generated from.
     * @param queryConfig the resolved query configuration.
     * @param metadata    the entity metadata.
     */
    public void writeRecordSources(
        final SourceEnvironment environment, final SourceElement origin, final QueryConfig queryConfig,
        final EntityMetadata metadata) {

        recordSources.writeRecordSources(environment, origin, queryConfig, metadata);
    }

    /**
     * Renders the typed query request records as source text, keyed by qualified
     * name, without writing them.
     *
     * @param  queryConfig the resolved query block.
     * @param  metadata    the entity metadata.
     * @return             the rendered sources, keyed by qualified name.
     */
    public Map<String, String> renderQueryRecordSources(final QueryConfig queryConfig, final EntityMetadata metadata) {

        return recordSources.renderQueryRecordSources(queryConfig, metadata);
    }

    /**
     * Writes the {@code {Entity}EntitySecurityContribution} bean for a
     * {@code @Secured} entity.
     *
     * <p>
     * This carries the entity's HTTP base path + role matrix to the
     * framework's security filter chain, which installs one
     * {@code requestMatchers(verb, basePath/**)} authorisation rule
     * per HTTP verb. It is independent of DTO generation — a
     * {@code @Secured} entity must contribute its authorisation rules
     * regardless of its request-DTO topology (SAME, SINGLE or SPLIT),
     * so it is written here rather than alongside the DTO artefacts.
     * A no-op when the entity is not {@code @Secured}.
     * </p>
     *
     * @param environment the environment the bean is written through
     * @param metadata    the entity metadata
     * @param origin      the declaration the bean was generated from
     */
    public void writeSecurityContribution(
        final SourceEnvironment environment, final EntityMetadata metadata, final SourceElement origin) {

        new SecurityContributionWriter(processorName).write(environment, metadata, origin);
    }

    /**
     * Generates only the entity class for a child entity in an
     * inheritance hierarchy, using neutral JPA detections.
     *
     * @param  metadata the entity metadata
     * @return          the generated entity Java file
     */
    public JavaFile generateEntityOnly(final EntityMetadata metadata) {

        return entityClassEmitter().generateEntity(metadata, EntityJpaDetections.empty(), null);
    }

    /**
     * Generates only the entity class for a child entity in an
     * inheritance hierarchy, applying the pre-resolved JPA
     * detections.
     *
     * @param  metadata    the entity metadata
     * @param  detections  the pre-resolved JPA detections
     * @param  environment the environment used to probe the compile
     *                     classpath, or {@code null} when unavailable
     * @return             the generated entity Java file
     */
    public JavaFile generateEntityOnly(
        final EntityMetadata metadata, final EntityJpaDetections detections,
        final @Nullable SourceEnvironment environment) {

        return entityClassEmitter().generateEntity(metadata, detections, environment);
    }

    private JavaFile compositeIdConverter(final EntityMetadata metadata, final EntityJpaDetections detections) {

        final ClassName idType = detections.compositeKey().type();
        final List<CompositeIdConverterGenerator.ComponentSpec> specs = detections.compositeKey()
            .components()
            .stream()
            .map(component -> new CompositeIdConverterGenerator.ComponentSpec(component.fieldName(), component.type()))
            .toList();
        return new CompositeIdConverterGenerator(idType.packageName(), idType, metadata.entityTypeName(), specs,
            detections.compositeKey().isStronglyTyped(), processorName).generate();
    }

    /**
     * Writes the strongly-typed-identifier companion records as raw
     * source — the {@code {Entity}IdEmbeddable} wrapper and, in
     * explicit {@code @Id(stronglyTyped = true)} mode, the plain
     * {@code {Entity}Id} domain record — when the entity uses a
     * strongly-typed identifier. No-op otherwise.
     *
     * @param environment the environment the companions are written through
     * @param origin      the declaration the companions were generated from
     * @param metadata    the entity metadata
     * @param detections  the pre-resolved JPA detections
     */
    public void writeStronglyTypedCompanions(
        final SourceEnvironment environment, final SourceElement origin, final EntityMetadata metadata,
        final EntityJpaDetections detections) {

        stronglyTypedCompanions.writeCompanions(environment, origin, metadata, detections);
    }

    private EntityClassEmitter entityClassEmitter() {

        return new EntityClassEmitter(processorName, identityMethodBuilder, extensions, EXCLUDED_PACKAGES);
    }
}

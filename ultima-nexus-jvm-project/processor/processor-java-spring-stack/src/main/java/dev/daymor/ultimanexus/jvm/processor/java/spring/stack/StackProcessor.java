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
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.ProcessingEnvironment;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedSourceVersion;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;

import com.squareup.javapoet.JavaFile;

import dev.daymor.ultimanexus.jvm.processor.common.EmbeddableTypeInfo;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.DefaultPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.JooqTablesPackage;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.PersistPhase;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.SourceAdapterPlanReader;
import dev.daymor.ultimanexus.jvm.processor.common.async.AsyncConfig;
import dev.daymor.ultimanexus.jvm.processor.common.async.AsyncConfigResolver;
import dev.daymor.ultimanexus.jvm.processor.common.batch.SourceBatchConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.SourceBulkConfigResolver;
import dev.daymor.ultimanexus.jvm.processor.common.element.ElementInspector;
import dev.daymor.ultimanexus.jvm.processor.common.expiry.ChildlessConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.expiry.ExpiryConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.export.ExportConfig;
import dev.daymor.ultimanexus.jvm.processor.common.export.ExportConfigResolver;
import dev.daymor.ultimanexus.jvm.processor.common.featureflag.DeclaredFlags;
import dev.daymor.ultimanexus.jvm.processor.common.filter.PmdFilterWriter;
import dev.daymor.ultimanexus.jvm.processor.common.filter.SpotBugsFilterWriter;
import dev.daymor.ultimanexus.jvm.processor.common.history.HistoryConfigResolver;
import dev.daymor.ultimanexus.jvm.processor.common.identity.AbstractIdentityMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.identity.DefaultIdentityMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.kmp.KmpOutput;
import dev.daymor.ultimanexus.jvm.processor.common.migration.FrameworkTables;
import dev.daymor.ultimanexus.jvm.processor.common.migration.MigrationLock;
import dev.daymor.ultimanexus.jvm.processor.common.migration.MigrationRegistrar;
import dev.daymor.ultimanexus.jvm.processor.common.persistence.PersistencePolicyReader;
import dev.daymor.ultimanexus.jvm.processor.common.privacy.SourcePersonalDataConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionConfig;
import dev.daymor.ultimanexus.jvm.processor.common.projection.SourceProjectionConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.querying.InverseConflictMessage;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.SourceInverseRelationshipResolver;
import dev.daymor.ultimanexus.jvm.processor.common.querying.SourceQueryConfigResolver;
import dev.daymor.ultimanexus.jvm.processor.common.resilience.ResilienceReader;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.BundleRetention;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.RelatedResponseTypes;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceAnnotations;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceTriggerBundles;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.TriggeredTypes;
import dev.daymor.ultimanexus.jvm.processor.common.schedule.ScheduleDirectiveReader;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.SourceStoreFileConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.webhook.WebhookSubscribableConfigReader;
import dev.daymor.ultimanexus.jvm.processor.java.graphql.GraphQlSchemaWriter;
import dev.daymor.ultimanexus.jvm.processor.java.grpc.GrpcProtoWriter;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.EntityJpaDetections;
import dev.daymor.ultimanexus.jvm.processor.java.spring.EntityMetadataReader;
import dev.daymor.ultimanexus.jvm.processor.java.spring.EntityMetadataReport;
import dev.daymor.ultimanexus.jvm.processor.java.spring.schedule.SchedulableActions;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;
import dev.daymor.ultimanexus.jvm.processor.source.javac.JavacSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.javac.JavacSourceType;

/**
 * Tier 2 annotation processor for {@code @GenerateStack}.
 *
 * <p>
 * Generates the hexagonal CRUD use-case core (entity, output ports,
 * service, input adapter) for each type annotated with
 * {@code @GenerateStack}, plus the transport and persistence adapters
 * named by its {@code AdapterPlan} — REST and JPA by default. The
 * processor reads the annotation attributes ({@code operations},
 * {@code path}, {@code entity}) and delegates to the
 * {@link StackGenerationOrchestrator}.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * public record Company(@Nullable UUID id, @Nullable String name) {}
 *
 * // Generates the entity, repository, output port, service, input adapter and controller
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SupportedSourceVersion(SourceVersion.RELEASE_25)
// The annotation-processing entry point: one dispatch arm per supported annotation, each a short
// delegation to a generator. The class-level totals below count those arms, not tangled logic —
// the highest single method is 7. Splitting the dispatch would move the same arms behind another
// indirection without simplifying any of them.
@SuppressWarnings({
    "PMD.CouplingBetweenObjects", "PMD.ExcessiveImports", "checkstyle:MethodCount"
})
public class StackProcessor extends AbstractProcessor {

    /** The annotation package. */
    private static final String ANNOTATION_PACKAGE = "dev.daymor.ultimanexus.jvm.annotation";

    /** The fully qualified annotation type. */
    private static final String ANNOTATION_TYPE = ANNOTATION_PACKAGE + ".GenerateStack";

    /** The GenerateApplication annotation FQN. */
    private static final String APPLICATION_ANNOTATION = ANNOTATION_PACKAGE + ".GenerateApplication";

    /** The GeneratePage annotation FQN. */
    private static final String PAGE_ANNOTATION = ANNOTATION_PACKAGE + ".GeneratePage";

    /** The GenerateClient annotation FQN — a frontend-only generation trigger. */
    private static final String CLIENT_ANNOTATION = ANNOTATION_PACKAGE + ".GenerateClient";

    /** The GenerateFrontend annotation FQN — a frontend-only generation trigger. */
    private static final String FRONTEND_ANNOTATION = ANNOTATION_PACKAGE + ".GenerateFrontend";

    /** The Identifiable interface qualified name. */
    private static final String IDENTIFIABLE_FQN = "dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable";

    /** The id field name. */
    private static final String ID_FIELD = "id";

    /** The entity class suffix. */
    private static final String ENTITY_SUFFIX = "Entity";

    /** The no-inheritance strategy constant. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The nested EntityConfig attribute name. */
    private static final String ENTITY_CONFIG_ATTR = "entity";

    /** The {@code @GenerateStack#operations} attribute name. */
    private static final String OPERATIONS_ATTR = "operations";

    /** The Patch annotation FQN. */
    private static final String PATCH_ANNOTATION = ANNOTATION_PACKAGE + ".Patch";

    /** PMD rule for non-instantiable utility classes. */
    private static final String PMD_MISSING_STATIC
        = "category/java/errorprone.xml/MissingStaticMethodInNonInstantiatableClass";

    /** The filter base name for this processor. */
    private static final String FILTER_BASE_NAME = "generate-crud";

    /** The base name of the combined schema documentation, unique to this processor. */
    private static final String SCHEMA_DOC_BASE_NAME = "schema-" + FILTER_BASE_NAME;

    /** Package prefixes to exclude. */
    private static final Set<String> EXCLUDED_PACKAGES = Set.of("lombok", ANNOTATION_PACKAGE);

    /** The annotations this processor runs for, and the subset it may claim. */
    private static final StackTriggers TRIGGERS
        = new StackTriggers(Set.of(ANNOTATION_TYPE, PAGE_ANNOTATION, CLIENT_ANNOTATION, FRONTEND_ANNOTATION));

    /**
     * Accumulator of source-level input classes exempted from
     * SpotBugs {@code EI_EXPOSE_REP} / {@code EI_EXPOSE_REP2}
     * findings. Shared across processing rounds and flushed once
     * processing completes.
     */
    private final SpotBugsFilterWriter filterWriter = new SpotBugsFilterWriter(FILTER_BASE_NAME);

    /** Scaffolds the application's Compose theme once, when the round ends. */
    private final ComposeThemeEmitter themeEmitter = new ComposeThemeEmitter();

    /** PMD accumulator for enclosing container classes. */
    private final PmdFilterWriter pmdFilterWriter = new PmdFilterWriter(FILTER_BASE_NAME);

    /**
     * The schema documentation, migration tables, and schema check every
     * generated entity contributes to. The migration is shared with every
     * other processor of the compilation once {@link #init} binds it; the
     * combined schema-documentation file name is processor-unique so it never
     * collides with the application processor's.
     */
    private EntitySchemaArtefacts schemaArtefacts = new EntitySchemaArtefacts(SCHEMA_DOC_BASE_NAME,
        MigrationRegistrar.forOptions(Map.of()), EntityGenerationExtensions.empty());

    /**
     * Drives the once-per-app default landing-index emission: records which
     * rendering backends each generated frontend entity produced and flushes a
     * single root index artefact per backend once processing completes.
     */
    private final FrontendIndexWriter frontendIndexWriter = new FrontendIndexWriter(getClass().getCanonicalName());

    /** Refuses a declaration no backend on the entity's plan can honour. */
    private DeclarationPreconditions declarations = DeclarationPreconditions.NONE;

    /** This round's response records, resolved before any record is written. */
    private RelatedResponseTypes relatedResponseTypes = RelatedResponseTypes.empty();

    /**
     * Registry of SPI extensions loaded via {@link java.util.ServiceLoader}
     * during {@link #init}. Threaded through
     * {@link StackGenerationOrchestrator} so vendor extensions
     * (Hibernate, Spring auditing, etc.) can decorate generated
     * entities.
     */
    private EntityGenerationExtensions extensionRegistry = EntityGenerationExtensions.empty();

    @SuppressWarnings("PMD.UseProperClassLoader")
    @Override
    public void init(final ProcessingEnvironment processingEnvironment) {

        super.init(processingEnvironment);
        extensionRegistry = EntityGenerationExtensions.load(StackProcessor.class.getClassLoader());
        schemaArtefacts = new EntitySchemaArtefacts(SCHEMA_DOC_BASE_NAME,
            MigrationRegistrar.forCompilation(processingEnv.getElementUtils(), processingEnv.getOptions()),
            extensionRegistry);
        declarations = DeclarationPreconditions.reporting(processingEnv.getMessager());
    }

    @Override
    public Set<String> getSupportedAnnotationTypes() {

        return TRIGGERS.supported();
    }

    @Override
    public Set<String> getSupportedOptions() {

        final Set<String> options = new HashSet<>(FrameworkTables.options());
        options.addAll(Set.of(MigrationRegistrar.PROVIDER_OPTION, MigrationLock.OPTION, MigrationLock.RETIRED_OPTION,
            PersistPhase.OPTION, DefaultPersistence.OPTION, JooqTablesPackage.OPTION, DeclaredFlags.OPTION,
            KmpOutput.OPTION, KmpOutput.SCAFFOLD_OPTION, EntityMetadataReport.OPTION));
        options.addAll(ComposeShellEmitter.options());
        return Set.copyOf(options);
    }

    // A neutral wrapper is per-declaration by nature, so the round loops must allocate one each turn.
    @SuppressWarnings("PMD.AvoidInstantiatingObjectsInLoops")
    @Override
    public boolean process(final Set<? extends TypeElement> annotations, final RoundEnvironment roundEnv) {

        final TypeElement annotationType = processingEnv.getElementUtils().getTypeElement(ANNOTATION_TYPE);

        if (annotationType == null) {

            return TRIGGERS.claims(annotations);
        }
        final JavacSourceEnvironment roundEnvironment = new JavacSourceEnvironment(processingEnv);
        BundleRetention.report(JavacSourceType.wrapAll(TriggeredTypes.annotationDeclarations(roundEnv)),
            roundEnvironment);
        final List<TypeElement> roundEntities = collectRoundEntities(roundEnv, annotationType);
        final List<SourceType> wrapped = JavacSourceType.wrapAll(roundEntities);
        final SourceInverseRelationshipResolver inverseResolver
            = SourceInverseRelationshipResolver.scan(wrapped, extensionRegistry);
        reportInverseConflicts(inverseResolver);
        relatedResponseTypes = RelatedResponseTypes.scan(wrapped);
        SourceType indexOrigin = null;
        final List<SourceType> roundSources = new ArrayList<>(roundEntities.size());

        for (final TypeElement typeElement: roundEntities) {

            final SourceType source = new JavacSourceType(typeElement);
            roundSources.add(source);
            indexOrigin = source;
            filterWriter.addClass(source);
            registerEnclosingContainer(typeElement);
            processType(typeElement, inverseResolver);
        }

        registerEntityOnlyTables(roundEnv);
        final SourceEnvironment roundArtefactEnvironment = new JavacSourceEnvironment(processingEnv);
        new PrivacyRoundEmitter(roundArtefactEnvironment, getClass().getCanonicalName()).emit(roundSources);
        new WebhookRoundEmitter(roundArtefactEnvironment, getClass().getCanonicalName()).emit(roundSources);

        // The frontend and page tiers contribute no schema, so a migrations-phase compile skips
        // them: emitting there would write views and controllers against a stack that phase never
        // produces, and javac would report resolution errors for code nothing in it consumes.
        if (PersistPhase.from(processingEnv.getOptions()) != PersistPhase.MIGRATIONS) {

            for (final TypeElement typeElement: FrontendOnlyCandidates.collect(roundEnv,
                processingEnv.getElementUtils())) {

                final SourceType source = new JavacSourceType(typeElement);
                indexOrigin = source;
                filterWriter.addClass(source);
                registerEnclosingContainer(typeElement);
                generateFrontendOnlyForType(typeElement);
            }
            processPages(roundEnv);

            if (indexOrigin != null) {

                frontendIndexWriter.writeOnceIfReady(roundEnvironment, indexOrigin);
            }
        }

        if (roundEnv.processingOver()) {

            themeEmitter.writeIfNotEmpty(roundEnvironment);
            filterWriter.writeIfNotEmpty(roundEnvironment);
            pmdFilterWriter.writeIfNotEmpty(roundEnvironment);
            schemaArtefacts.flush(roundEnvironment);
        }
        return TRIGGERS.claims(annotations);
    }

    // A neutral wrapper is per-declaration by nature, so the round loop must allocate one each turn.
    @SuppressWarnings("PMD.AvoidInstantiatingObjectsInLoops")
    private List<TypeElement> collectRoundEntities(final RoundEnvironment roundEnv, final TypeElement annotationType) {

        final List<TypeElement> result = new ArrayList<>();

        for (final TypeElement typeElement: TriggeredTypes.annotatedWith(roundEnv, processingEnv.getElementUtils(),
            annotationType)) {

            if (ElementInspector.isGenerated(new JavacSourceType(typeElement))) {

                continue;
            }

            if (isEnclosedInApplication(typeElement)) {

                continue;
            }

            result.add(typeElement);
        }
        return result;
    }

    @SuppressWarnings("PMD.GuardLogStatement")
    private void reportInverseConflicts(final SourceInverseRelationshipResolver inverseResolver) {

        final JavacSourceEnvironment environment = new JavacSourceEnvironment(processingEnv);

        for (final SourceInverseRelationshipResolver.Conflict conflict: inverseResolver.conflicts()) {

            environment.error(InverseConflictMessage.of(conflict), conflict.ownerSource());
        }
    }

    /**
     * Returns the identity method builder used for entity
     * generation. The first registered
     * {@link dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtension}
     * that returns a non-{@code null} value from
     * {@code identityMethodBuilder()} wins (for example, the
     * Hibernate extension contributes a proxy-aware builder).
     * Subclasses can still override for full custom control.
     *
     * @return the identity method builder
     */
    protected AbstractIdentityMethodBuilder identityMethodBuilder() {

        final AbstractIdentityMethodBuilder contributed = extensionRegistry.resolveIdentityMethodBuilder();

        if (contributed != null) {

            return contributed;
        }
        return new DefaultIdentityMethodBuilder();
    }

    private static boolean isEnclosedInApplication(final TypeElement typeElement) {

        final Element enclosing = typeElement.getEnclosingElement();

        // Routed through the bundle walker so an application class declared through a bundle encloses its
        // entities exactly as one annotated @GenerateApplication directly does.
        return enclosing instanceof final TypeElement enclosingType
            && SourceTriggerBundles.carries(new JavacSourceType(enclosingType), APPLICATION_ANNOTATION);
    }

    private void registerEnclosingContainer(final TypeElement typeElement) {

        final Element enclosing = typeElement.getEnclosingElement();

        if (enclosing instanceof final TypeElement enclosingType) {

            pmdFilterWriter.addClassForRule(PMD_MISSING_STATIC, new JavacSourceType(enclosingType), null);
        }
    }

    private void processType(final TypeElement typeElement, final SourceInverseRelationshipResolver inverseResolver) {

        if (!declarations.validateIdentity(typeElement)) {

            return;
        }
        generateStackForType(typeElement, inverseResolver);
    }

    private void generateStackForType(
        final TypeElement typeElement, final SourceInverseRelationshipResolver inverseResolver) {

        final JavacSourceType source = new JavacSourceType(typeElement);
        final JavacSourceEnvironment environment = new JavacSourceEnvironment(processingEnv);
        final EntityJpaDetections detections
            = EntityJpaDetections.resolve(source, environment, getClass().getCanonicalName(), extensionRegistry);

        final EntityMetadataReader.Entity resolved = new EntityMetadataReader(environment, extensionRegistry)
            .read(source, detections, EntityMetadataReader.stackDeclaration(source, environment));

        if (resolved == null) {

            return;
        }
        final EntityMetadata metadata = resolved.metadata();
        // Resolved before the checks: the .proto below and the stack read the same bulk configuration.
        final BulkConfig bulkConfig = SourceBulkConfigResolver.resolve(source, environment);
        final QueryConfig queryConfig = SourceQueryConfigResolver.resolve(source, metadata.packageName(),
            metadata.entitySimpleName(), extensionRegistry, inverseResolver);
        final boolean schemaOnly = PersistPhase.from(processingEnv.getOptions()) == PersistPhase.MIGRATIONS;
        final StackFrontEnd frontEnd;

        if (schemaOnly) {

            frontEnd = StackFrontEnd.STACK_SCHEMA_PASS;
        } else {

            frontEnd = StackFrontEnd.JAVA_STACK;
        }

        if (!EntityChecks.passed(
            new CheckedEntity(frontEnd, source, metadata, resolved.declaredProperties(), detections.businessKeyConfig(),
                new StackPreconditions.Surfaces(queryConfig, bulkConfig, HistoryConfigResolver.resolve(source))),
            environment)) {

            return;
        }
        schemaArtefacts.registerTables(metadata, source, detections, environment);
        frontendIndexWriter.record(metadata, SourceStoreFileConfigReader.readAll(source));
        // Written before the schema-pass return: the .proto is a build-time input to the protobuf compiler
        // whose output the service is later compiled against.
        GrpcProtoWriter.writeIfExposed(environment, metadata, source, bulkConfig);

        if (schemaOnly) {

            return;
        }

        for (final EmbeddableTypeInfo info: metadata.embeddableTypes()) {

            if (!info.flatFields()) {

                filterWriter.addClass(info.sourceTypeName().canonicalName());
            }
        }

        final AsyncConfig asyncConfig = AsyncConfigResolver.resolve(source);
        final ExportConfig exportConfig = ExportConfigResolver.resolve(source);
        final ProjectionConfig projectionConfig
            = SourceProjectionConfigReader.read(source, metadata, queryConfig, environment);

        final StackGenerationOrchestrator orchestrator = new StackGenerationOrchestrator(identityMethodBuilder(),
            getClass().getCanonicalName(), extensionRegistry, themeEmitter);
        final EmissionOptions emissionOptions
            = EmissionOptions.standalone(PatchRequestMembers.resolve(source, metadata), asyncConfig,
                SourceStoreFileConfigReader.readAll(source), SourceBatchConfigReader.read(source),
                new PolicyOptions(PersistencePolicyReader.resolve(source), ResilienceReader.resolve(source)),
                new OperationOptions(exportConfig,
                    SchedulableActions.resolve(metadata.actions().actions(), ScheduleDirectiveReader.read(source),
                        source, environment),
                    HistoryConfigResolver.resolve(source), SourcePersonalDataConfigReader.read(source, environment),
                    WebhookSubscribableConfigReader.resolve(source, environment),
                    ExpiryConfigReader
                        .read(source, metadata.entitySimpleName(), metadata.tableName(), metadata.adapterPlan(),
                            environment)
                        .orElse(null),
                    ChildlessConfigReader.read(source, metadata, environment).orElse(null)));

        final List<JavaFile> files = orchestrator.generateAll(metadata, detections, queryConfig, bulkConfig,
            projectionConfig, environment, emissionOptions);
        schemaArtefacts.registerMapping(metadata, detections, source, files);

        for (final JavaFile file: files) {

            writeJavaFile(file, typeElement);
        }
        orchestrator.writeRecordSources(environment, source, queryConfig, metadata);
        orchestrator.writeStronglyTypedCompanions(environment, source, metadata, detections);
        DeleteEventWarning.warnIfUnsupported(environment, metadata, source);
        orchestrator.writeDtoArtefacts(environment, metadata, metadata.dtoContext().dtoConfig(), source, bulkConfig,
            relatedResponseTypes);
        orchestrator.writeSecurityContribution(environment, metadata, source);
        GraphQlSchemaWriter.writeIfExposed(environment, metadata, queryConfig, source);
        new GeneratedFilterRegistrar(filterWriter).register(queryConfig, projectionConfig, metadata, emissionOptions);
    }

    /**
     * Generates the frontend-only artefacts for an entity carrying
     * {@code @GenerateClient} / {@code @GenerateFrontend} but no
     * {@code @GenerateStack}: the wire DTO records, the typed client, and the
     * frontend views — with no backend stack. This is the standalone frontend
     * deployable of the multi-repo topology.
     *
     * @param typeElement the frontend-only source entity.
     */
    private void generateFrontendOnlyForType(final TypeElement typeElement) {

        final JavacSourceType source = new JavacSourceType(typeElement);
        final JavacSourceEnvironment environment = new JavacSourceEnvironment(processingEnv);
        final EntityMetadataReader.Entity resolved = new EntityMetadataReader(environment, extensionRegistry)
            .read(source, EntityJpaDetections.empty(), EntityMetadataReader.stackDeclaration(source, environment)
                .withAdapters(SourceAdapterPlanReader::resolvePresentOnly));

        if (resolved == null
            || !EntityChecks.passed(CheckedEntity.withoutStack(StackFrontEnd.FRONTEND_ONLY, source, resolved.metadata(),
                resolved.declaredProperties(), EntityJpaDetections.empty().businessKeyConfig()), environment)) {

            return;
        }
        final EntityMetadata metadata = resolved.metadata();
        final QueryConfig queryConfig = SourceQueryConfigResolver.resolve(source, metadata.packageName(),
            metadata.entitySimpleName(), extensionRegistry, SourceInverseRelationshipResolver.empty());
        final ProjectionConfig projectionConfig
            = SourceProjectionConfigReader.read(source, metadata, queryConfig, environment);
        frontendIndexWriter.record(metadata, SourceStoreFileConfigReader.readAll(source));
        new FrontendOnlyEmitter(environment, getClass().getCanonicalName()).emit(source, metadata, queryConfig,
            projectionConfig, HistoryConfigResolver.resolve(source));
        new GeneratedFilterRegistrar(filterWriter).registerFrontendOnly(queryConfig, metadata);
    }

    // A @GenerateEntity-only type reaches no stack path, yet its table must be migrated like any other.
    // A neutral wrapper is per-declaration by nature, so the loop must allocate one each turn.
    @SuppressWarnings("PMD.AvoidInstantiatingObjectsInLoops")
    private void registerEntityOnlyTables(final RoundEnvironment roundEnv) {

        final JavacSourceEnvironment environment = new JavacSourceEnvironment(processingEnv);

        for (final TypeElement typeElement: EntityOnlyCandidates.collect(roundEnv, processingEnv.getElementUtils())) {

            final JavacSourceType source = new JavacSourceType(typeElement);
            final EntityJpaDetections detections
                = EntityJpaDetections.resolve(source, environment, getClass().getCanonicalName(), extensionRegistry);

            // The entity processor reports a type without an id; resolving it here would only
            // repeat that error under the wrong annotation's name.
            if (!detections.compositeKey().isPresent()
                && SourceAnnotations.resolveIdType(source, IDENTIFIABLE_FQN, ID_FIELD) == null) {

                continue;
            }
            final EntityMetadataReader.Entity resolved = new EntityMetadataReader(environment, extensionRegistry)
                .read(source, detections, EntityOnlyCandidates.declarationOf(source, environment));

            if (resolved != null
                && EntityChecks.passed(CheckedEntity.withoutStack(StackFrontEnd.ENTITY_SCHEMA, source,
                    resolved.metadata(), resolved.declaredProperties(), detections.businessKeyConfig()), environment)) {

                schemaArtefacts.registerTables(resolved.metadata(), source, detections, environment);
            }
        }
    }

    private void writeJavaFile(final JavaFile javaFile, final TypeElement typeElement) {

        new JavacSourceEnvironment(processingEnv).output().write(javaFile, new JavacSourceType(typeElement));
    }

    private void processPages(final RoundEnvironment roundEnv) {

        new PageProcessingStep(processingEnv, getClass().getName(), extensionRegistry, filterWriter).process(roundEnv);
    }
}

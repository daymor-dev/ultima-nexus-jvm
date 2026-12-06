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

package dev.daymor.ultimanexus.jvm.processor.java.spring.application;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.squareup.javapoet.JavaFile;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EmbeddableTypeInfo;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.QuerySurfaces;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.DefaultPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.SourceAdapterPlanReader;
import dev.daymor.ultimanexus.jvm.processor.common.async.AsyncConfig;
import dev.daymor.ultimanexus.jvm.processor.common.async.AsyncConfigResolver;
import dev.daymor.ultimanexus.jvm.processor.common.batch.SourceBatchConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.SourceBulkConfigResolver;
import dev.daymor.ultimanexus.jvm.processor.common.expiry.ChildlessConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.expiry.ExpiryConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.export.ExportConfigResolver;
import dev.daymor.ultimanexus.jvm.processor.common.filter.PmdFilterWriter;
import dev.daymor.ultimanexus.jvm.processor.common.filter.SpotBugsFilterWriter;
import dev.daymor.ultimanexus.jvm.processor.common.history.HistoryConfigResolver;
import dev.daymor.ultimanexus.jvm.processor.common.identity.AbstractIdentityMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.identity.DefaultIdentityMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.migration.MigrationRegistrar;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiInfoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiInfoResolver;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiSecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiSecurityResolver;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiSecurityValidator;
import dev.daymor.ultimanexus.jvm.processor.common.persistence.PersistencePolicyReader;
import dev.daymor.ultimanexus.jvm.processor.common.privacy.SourcePersonalDataConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionConfig;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.projection.SourceProjectionConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.querying.InverseConflictMessage;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.SourceInverseRelationshipResolver;
import dev.daymor.ultimanexus.jvm.processor.common.querying.SourceQueryConfigResolver;
import dev.daymor.ultimanexus.jvm.processor.common.resilience.ResilienceReader;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.ResolvedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceAttributeReader;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceEntityConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.schedule.ScheduleDirectiveReader;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.SourceStoreFileConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.webhook.WebhookSubscribableConfigReader;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.EntityJpaDetections;
import dev.daymor.ultimanexus.jvm.processor.java.spring.EntityMetadataReader;
import dev.daymor.ultimanexus.jvm.processor.java.spring.schedule.SchedulableActions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.stack.CheckedEntity;
import dev.daymor.ultimanexus.jvm.processor.java.spring.stack.EmissionOptions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.stack.EntityChecks;
import dev.daymor.ultimanexus.jvm.processor.java.spring.stack.EntitySchemaArtefacts;
import dev.daymor.ultimanexus.jvm.processor.java.spring.stack.OpenApiOptions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.stack.OperationOptions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.stack.PolicyOptions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.stack.StackFrontEnd;
import dev.daymor.ultimanexus.jvm.processor.java.spring.stack.StackGenerationOrchestrator;
import dev.daymor.ultimanexus.jvm.processor.java.spring.stack.StackPreconditions;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Generates a full application from one annotated declaration, independently of
 * the input language.
 *
 * <p>
 * Both compiler front ends drive this: each discovers the annotated declaration
 * its own way and hands it here together with its own view of the compiler, so
 * an application written in either language yields the same generated stack and
 * the same diagnostics. The per-compilation artefacts an application
 * contributes to — the static-analysis filters, the schema documentation, the
 * database migrations — accumulate on the instance and are flushed once the
 * compilation finishes.
 * </p>
 *
 * {@snippet :
 *
 * ApplicationEmitter emitter = new ApplicationEmitter(processorName, extensions, migrations);
 * emitter.emit(applicationType, environment);
 * emitter.flush(environment);
 * }
 *
 * @author Malcolm Rozé
 * @see    GatewayEmitter
 * @since  0.9.0
 */
@SuppressWarnings({
    "PMD.GodClass", "PMD.TooManyMethods", "PMD.CouplingBetweenObjects", "PMD.ExcessiveImports"
})
public final class ApplicationEmitter {

    /** The annotation package. */
    private static final String ANNOTATION_PACKAGE = "dev.daymor.ultimanexus.jvm.annotation";

    /** The fully qualified annotation type. */
    private static final String ANNOTATION_TYPE = ANNOTATION_PACKAGE + ".GenerateApplication";

    /** The GenerateStack annotation FQN. */
    private static final String CRUD_ANNOTATION_TYPE = ANNOTATION_PACKAGE + ".GenerateStack";

    /** The entity class suffix. */
    private static final String ENTITY_SUFFIX = "Entity";

    /** The application class suffix. */
    private static final String APPLICATION_SUFFIX = "Application";

    /** The no-inheritance strategy constant. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The nested EntityConfig attribute name for defaults. */
    private static final String DEFAULTS_ATTR = "value";

    /** The nested EntityConfig attribute name on @GenerateStack. */
    private static final String ENTITY_CONFIG_ATTR = "entity";

    /** Kinds that represent processable inner types. */
    private static final Set<SourceShape> INNER_TYPE_SHAPES
        = Set.of(SourceShape.RECORD, SourceShape.INTERFACE, SourceShape.CONCRETE_CLASS, SourceShape.ABSTRACT_CLASS);

    /** PMD rule for non-instantiatable classes without static methods. */
    private static final String PMD_MISSING_STATIC
        = "category/java/errorprone.xml/MissingStaticMethodInNonInstantiatableClass";

    /** The filter base name for this processor. */
    private static final String FILTER_BASE_NAME = "generate-application";

    /** Exempts the generated application from the false positives its shape provokes. */
    private final SpotBugsFilterWriter filterWriter = new SpotBugsFilterWriter(FILTER_BASE_NAME);

    /** Exempts the generated application from the PMD rules its shape provokes. */
    private final PmdFilterWriter pmdFilterWriter = new PmdFilterWriter(FILTER_BASE_NAME);

    /** Accumulates each entity's schema documentation, migration tables, and schema check. */
    private final EntitySchemaArtefacts schemaArtefacts;

    /** The persistence-backend extensions decorating the generated entities. */
    private final EntityGenerationExtensions extensionRegistry;

    /** The processor name stamped on generated code. */
    private final String processorName;

    /**
     * Creates an emitter for one compilation.
     *
     * @param generatorName the processor name stamped on generated code
     * @param extensions    the SPI extensions decorating generated entities
     * @param migrations    the migration registrar of the compilation, shared
     *                      with every processor registering entities into
     *                      the same schema
     */
    public ApplicationEmitter(
        final String generatorName, final EntityGenerationExtensions extensions, final MigrationRegistrar migrations) {

        this.processorName = generatorName;
        this.extensionRegistry = extensions;
        this.schemaArtefacts = new EntitySchemaArtefacts("schema-" + FILTER_BASE_NAME, migrations, extensions);
    }

    /**
     * Registers the annotated declaration with the per-compilation artefacts and
     * generates its application.
     *
     * @param appSource   the annotated application declaration
     * @param environment the host compiler services
     */
    public void emit(final SourceType appSource, final SourceEnvironment environment) {

        filterWriter.addClass(appSource);
        pmdFilterWriter.addClassForRule(PMD_MISSING_STATIC, appSource, null);
        processApplication(appSource, environment);
    }

    /**
     * Writes every artefact accumulated across the compilation.
     *
     * @param environment the host compiler services
     */
    public void flush(final SourceEnvironment environment) {

        filterWriter.writeIfNotEmpty(environment);
        pmdFilterWriter.writeIfNotEmpty(environment);
        schemaArtefacts.flush(environment);
    }

    /**
     * Returns the identity-method builder generated entities use.
     *
     * <p>
     * The first registered extension contributing one wins; otherwise the
     * framework default applies.
     * </p>
     *
     * @return the identity method builder
     */
    AbstractIdentityMethodBuilder identityMethodBuilder() {

        final AbstractIdentityMethodBuilder contributed = extensionRegistry.resolveIdentityMethodBuilder();

        if (contributed != null) {

            return contributed;
        }
        return new DefaultIdentityMethodBuilder();
    }

    private void processApplication(final SourceType appSource, final SourceEnvironment environment) {

        final ApplicationDefaults defaults = resolveDefaults(appSource);
        final ApiSecurityConfig apiSecurity = resolveAndValidateApiSecurity(appSource, environment);
        final ApiInfoConfig apiInfo = ApiInfoResolver.resolve(appSource);
        final StackGenerationOrchestrator orchestrator
            = new StackGenerationOrchestrator(identityMethodBuilder(), processorName, extensionRegistry);
        final List<SourceType> innerEntities = collectInnerEntities(appSource);
        final SourceInverseRelationshipResolver inverseResolver
            = SourceInverseRelationshipResolver.scan(innerEntities, extensionRegistry);
        reportInverseConflicts(inverseResolver, environment);
        final EmissionContext context
            = new EmissionContext(orchestrator, inverseResolver, apiSecurity, apiInfo, environment);
        final InnerTypeAggregates aggregates = new InnerTypeAggregates();

        for (final SourceType innerElement: innerEntities) {

            processInnerType(innerElement, defaults, context, aggregates);
        }
        warnIfSecuredWithoutApiSecurity(appSource, aggregates.anySecured(), apiSecurity, environment);

        final String appName = readApplicationName(appSource);
        final String resolvedAppName;

        if (appName.isEmpty()) {

            resolvedAppName = appSource.simpleName() + APPLICATION_SUFFIX;
        } else {

            resolvedAppName = appName;
        }
        writeJavaFile(
            new ApplicationClassGenerator(defaults.packageName(), resolvedAppName, processorName, apiInfo, apiSecurity)
                .generate(),
            appSource, environment);
        final JavaFile groupedConfig
            = GroupedOpenApiEmitter.emit(defaults.packageName(), processorName, aggregates.versions());

        if (groupedConfig != null) {

            writeJavaFile(groupedConfig, appSource, environment);
        }
        final JavaFile versioningConfig
            = VersioningConfigEmitter.emit(defaults.packageName(), processorName, apiInfo, aggregates.versions());

        if (versioningConfig != null) {

            writeJavaFile(versioningConfig, appSource, environment);
        }
    }

    private ApiSecurityConfig resolveAndValidateApiSecurity(
        final SourceType appElement, final SourceEnvironment environment) {

        final ApiSecurityConfig apiSecurity = ApiSecurityResolver.resolve(appElement);
        ApiSecurityValidator.validate(apiSecurity, appElement, environment);
        return apiSecurity;
    }

    private void warnIfSecuredWithoutApiSecurity(
        final SourceType appElement, final boolean anyInnerEntitySecured, final ApiSecurityConfig apiSecurity,
        final SourceEnvironment environment) {

        if (anyInnerEntitySecured && !apiSecurity.enabled()) {

            environment
                .note("@Secured is present on at least one entity but no @ApiSecurity is declared on the application."
                    + " The generated OpenAPI spec will reference no security scheme — Swagger UI and OpenAPI"
                    + " clients will not see how to authenticate. Add"
                    + " @ApiSecurity(schemes = { Scheme.BEARER_JWT }) (or the appropriate scheme) on the"
                    + " application class.", appElement);
        }
    }

    private static List<SourceType> collectInnerEntities(final SourceType appElement) {

        final List<SourceType> result = new ArrayList<>();

        for (final SourceType nested: appElement.nestedTypes()) {

            if (INNER_TYPE_SHAPES.contains(nested.shape())) {

                result.add(nested);
            }
        }
        return result;
    }

    @SuppressWarnings("PMD.GuardLogStatement")
    private void reportInverseConflicts(
        final SourceInverseRelationshipResolver inverseResolver, final SourceEnvironment environment) {

        for (final SourceInverseRelationshipResolver.Conflict conflict: inverseResolver.conflicts()) {

            environment.error(InverseConflictMessage.of(conflict), conflict.ownerSource());
        }
    }

    private void processInnerType(
        final SourceType innerType, final ApplicationDefaults defaults, final EmissionContext context,
        final InnerTypeAggregates aggregates) {

        final SourceEnvironment environment = context.environment();

        final EntityJpaDetections detections
            = EntityJpaDetections.resolve(innerType, environment, processorName, extensionRegistry);

        final EntityMetadataReader.Entity resolved = readInnerEntity(innerType, defaults, detections, environment);

        if (resolved == null) {

            return;
        }
        final EntityMetadata metadata = resolved.metadata();
        final InnerSurfaces surfaces = new InnerSurfaces(
            SourceQueryConfigResolver.resolve(innerType, metadata.packageName(), metadata.entitySimpleName(),
                extensionRegistry, context.inverseResolver()),
            SourceBulkConfigResolver.resolve(innerType, environment));

        if (!EntityChecks
            .passed(new CheckedEntity(StackFrontEnd.APPLICATION, innerType, metadata, resolved.declaredProperties(),
                detections.businessKeyConfig(), new StackPreconditions.Surfaces(surfaces.query(), surfaces.bulk(),
                    HistoryConfigResolver.resolve(innerType))),
                environment)) {

            return;
        }
        filterWriter.addClass(innerType);
        schemaArtefacts.registerTables(metadata, innerType, detections, environment);
        registerAutoEmbeddableSources(metadata);
        emitInnerTypeFiles(innerType, metadata, detections, surfaces, context);
        aggregates.record(metadata);
    }

    private void registerAutoEmbeddableSources(final EntityMetadata metadata) {

        for (final EmbeddableTypeInfo info: metadata.embeddableTypes()) {

            if (info.flatFields()) {

                continue;
            }
            filterWriter.addClass(info.sourceTypeName().canonicalName());
        }
    }

    private void emitInnerTypeFiles(
        final SourceType innerType, final EntityMetadata metadata, final EntityJpaDetections detections,
        final InnerSurfaces surfaces, final EmissionContext context) {

        final StackGenerationOrchestrator orchestrator = context.orchestrator();
        final ApiSecurityConfig apiSecurity = context.apiSecurity();
        final ApiInfoConfig apiInfo = context.apiInfo();
        final SourceEnvironment environment = context.environment();

        if (metadata.hasParentEntity()) {

            final JavaFile entity = orchestrator.generateEntityOnly(metadata, detections, environment);
            schemaArtefacts.registerMapping(metadata, detections, innerType, List.of(entity));
            writeJavaFile(entity, innerType, environment);
            return;
        }

        final SourceType source = innerType;
        final QueryConfig queryConfig = surfaces.query();
        final BulkConfig bulkConfig = surfaces.bulk();
        final AsyncConfig asyncConfig = AsyncConfigResolver.resolve(source);
        final ProjectionConfig projectionConfig
            = SourceProjectionConfigReader.read(source, metadata, queryConfig, environment);
        final EmissionOptions emissionOptions = new EmissionOptions(null, new OpenApiOptions(apiSecurity, apiInfo),
            asyncConfig, SourceStoreFileConfigReader.readAll(source), SourceBatchConfigReader.read(source),
            new PolicyOptions(PersistencePolicyReader.resolve(source), ResilienceReader.resolve(source)),
            new OperationOptions(ExportConfigResolver.resolve(source),
                SchedulableActions.resolve(metadata.actions().actions(), ScheduleDirectiveReader.read(source),
                    innerType, environment),
                HistoryConfigResolver.resolve(source), SourcePersonalDataConfigReader.read(source, environment),
                WebhookSubscribableConfigReader.resolve(source, environment),
                ExpiryConfigReader
                    .read(source, metadata.entitySimpleName(), metadata.tableName(), metadata.adapterPlan(),
                        environment)
                    .orElse(null),
                ChildlessConfigReader.read(source, metadata, environment).orElse(null)));

        final List<JavaFile> files = orchestrator.generateAll(metadata, detections, queryConfig, bulkConfig,
            projectionConfig, environment, emissionOptions);
        schemaArtefacts.registerMapping(metadata, detections, innerType, files);

        for (final JavaFile file: files) {

            writeJavaFile(file, innerType, environment);
        }
        orchestrator.writeRecordSources(environment, source, queryConfig, metadata);
        orchestrator.writeStronglyTypedCompanions(environment, source, metadata, detections);
        orchestrator.writeSecurityContribution(environment, metadata, source);
        registerGeneratedFilterClasses(queryConfig, projectionConfig, metadata);
    }

    private void registerGeneratedFilterClasses(
        final QueryConfig queryConfig, final ProjectionConfig projectionConfig, final EntityMetadata metadata) {

        if (projectionConfig.enabled()) {

            for (final ProjectionDescriptor descriptor: projectionConfig.projections()) {

                filterWriter
                    .addClass(metadata.packageName() + '.' + descriptor.projectionSimpleName() + "RepositoryImpl");
            }
        }

        if (queryConfig.hateoasEnabled()) {

            filterWriter.addClassWithBugPattern(
                metadata.packageName() + '.' + metadata.entitySimpleName() + "Controller",
                "BC_UNCONFIRMED_CAST_OF_RETURN_VALUE");
        }
        final QueryConfig effective = QuerySurfaces.effectiveConfig(metadata, queryConfig);

        if (!effective.enabled()) {

            return;
        }
        filterWriter.addClass(effective.packageName() + '.' + effective.filterRequestSimpleName());
        filterWriter.addClassWithBugPattern(effective.packageName() + '.' + effective.customSpecResolverSimpleName(),
            "ST_WRITE_TO_STATIC_FROM_INSTANCE_METHOD");

        if (effective.aggregateEnabled() || metadata.operations().hasAggregate()) {

            filterWriter.addClass(effective.packageName() + '.' + effective.aggregateRequestSimpleName());
        }
    }

    private ApplicationDefaults resolveDefaults(final SourceType appElement) {

        final CrudOperationSet defaultOps = readDefaultOperations(appElement);
        final String defaultPath
            = SourceAttributeReader.readStringAttribute(appElement, ANNOTATION_TYPE, "defaultPath");
        final String defaultTablePrefix
            = SourceAttributeReader.readStringAttribute(appElement, ANNOTATION_TYPE, "defaultTablePrefix");

        final ResolvedConfig entityDefaults = SourceEntityConfigReader.read(appElement, ANNOTATION_TYPE, DEFAULTS_ATTR);

        final String defaultPackage = appElement.packageName();
        final String resolvedPackage;

        if (entityDefaults.packageName().isEmpty()) {

            resolvedPackage = defaultPackage;
        } else {

            resolvedPackage = entityDefaults.packageName();
        }

        final String resolvedSuffix;

        if (entityDefaults.entitySuffix().isEmpty()) {

            resolvedSuffix = ENTITY_SUFFIX;
        } else {

            resolvedSuffix = entityDefaults.entitySuffix();
        }

        final String resolvedInheritance;

        if (entityDefaults.inheritanceStrategy().isEmpty()) {

            resolvedInheritance = INHERITANCE_NONE;
        } else {

            resolvedInheritance = entityDefaults.inheritanceStrategy();
        }

        return new ApplicationDefaults(resolvedPackage, defaultOps, defaultPath, defaultTablePrefix, resolvedSuffix,
            PersistenceFlags.of(entityDefaults.versioned(), entityDefaults.auditable(), entityDefaults.softDelete()),
            resolvedInheritance);
    }

    private EntityMetadataReader.@Nullable Entity readInnerEntity(
        final SourceType innerType, final ApplicationDefaults defaults, final EntityJpaDetections detections,
        final SourceEnvironment environment) {

        final InnerTypeOverrides overrides = resolveInnerTypeOverrides(innerType, defaults);
        final String parentFqn;

        if (hasCrudAnnotation(innerType)) {

            parentFqn = SourceEntityConfigReader.read(innerType, CRUD_ANNOTATION_TYPE, ENTITY_CONFIG_ATTR).parentFqn();
        } else {

            parentFqn = "";
        }
        final EntityMetadataReader.Declaration declaration = new EntityMetadataReader.Declaration(
            new EntityMetadataReader.Naming("@GenerateApplication", overrides.innerPackage(), overrides.entitySuffix(),
                ApplicationNaming.tableName(overrides.tableName(), innerType.simpleName(), defaults.tablePrefix()),
                ApplicationNaming.restPath(innerType, defaults.path())),
            overrides.flags(), overrides.inheritance(),
            new EntityMetadataReader.Parent(parentFqn, overrides.innerPackage(), defaults.inheritance()),
            overrides.operations(),
            property -> ApplicationNaming.withSiblingTargetPath(property, innerType, defaults.path(), environment),
            planned -> SourceAdapterPlanReader.resolve(planned, DefaultPersistence.from(environment.options())));
        return new EntityMetadataReader(environment, extensionRegistry).read(innerType, detections, declaration);
    }

    private
        InnerTypeOverrides resolveInnerTypeOverrides(final SourceType innerType, final ApplicationDefaults defaults) {

        if (hasCrudAnnotation(innerType)) {

            final ResolvedConfig crudConfig
                = SourceEntityConfigReader.read(innerType, CRUD_ANNOTATION_TYPE, ENTITY_CONFIG_ATTR);

            final String resolvedSuffix;

            if (crudConfig.entitySuffix().isEmpty()) {

                resolvedSuffix = defaults.entitySuffix();
            } else {

                resolvedSuffix = crudConfig.entitySuffix();
            }

            final String resolvedPackage;

            if (crudConfig.packageName().isEmpty()) {

                resolvedPackage = defaults.packageName();
            } else {

                resolvedPackage = crudConfig.packageName();
            }

            final String resolvedInheritance;

            if (crudConfig.inheritanceStrategy().isEmpty()) {

                resolvedInheritance = defaults.inheritance();
            } else {

                resolvedInheritance = crudConfig.inheritanceStrategy();
            }

            return new InnerTypeOverrides(readCrudOperations(innerType), crudConfig.tableName(), resolvedSuffix,
                resolvedPackage,
                PersistenceFlags.of(crudConfig.versioned(), crudConfig.auditable(), crudConfig.softDelete()),
                new InheritanceInfo(resolvedInheritance, crudConfig.discriminatorColumn(),
                    crudConfig.discriminatorValue()));
        }
        return new InnerTypeOverrides(defaults.operations(), "", defaults.entitySuffix(), defaults.packageName(),
            PersistenceFlags.of(defaults.versioned(), defaults.auditable(), defaults.softDelete()),
            new InheritanceInfo(defaults.inheritance(), "dtype", ""));
    }

    private boolean hasCrudAnnotation(final SourceType typeElement) {

        return typeElement.annotation(CRUD_ANNOTATION_TYPE).isPresent();
    }

    private CrudOperationSet readDefaultOperations(final SourceType appElement) {

        return SourceAttributeReader.readOperations(appElement, ANNOTATION_TYPE, "defaultOperations");
    }

    private CrudOperationSet readCrudOperations(final SourceType typeElement) {

        return SourceAttributeReader.readOperations(typeElement, CRUD_ANNOTATION_TYPE, "operations");
    }

    private String readApplicationName(final SourceType appElement) {

        return SourceAttributeReader.readStringAttribute(appElement, ANNOTATION_TYPE, "applicationName");
    }

    private static
        void writeJavaFile(final JavaFile javaFile, final SourceType typeElement, final SourceEnvironment environment) {

        environment.output().write(javaFile, typeElement);
    }

    /**
     * Bundled defaults resolved from {@code @GenerateApplication}.
     *
     * @param packageName  the resolved package name
     * @param operations   the default CRUD operations
     * @param path         the default REST path prefix
     * @param tablePrefix  the default table name prefix
     * @param entitySuffix the default entity class suffix
     * @param flags        the default persistence flags
     * @param inheritance  the default inheritance strategy
     */
    private record ApplicationDefaults(
        String packageName, CrudOperationSet operations, String path, String tablePrefix, String entitySuffix,
        PersistenceFlags flags, String inheritance) {

        boolean versioned() {

            return flags.versioned();
        }

        boolean auditable() {

            return flags.auditable();
        }

        boolean softDelete() {

            return flags.softDelete();
        }
    }

    /**
     * Per-inner-type overrides resolved from {@code @GenerateStack}
     * or application defaults.
     *
     * @param operations   the CRUD operations
     * @param tableName    the table name
     * @param entitySuffix the entity class suffix
     * @param innerPackage the target package
     * @param flags        the persistence flags
     * @param inheritance  the inheritance info (strategy +
     *                     discriminator column / value)
     */
    private record InnerTypeOverrides(
        CrudOperationSet operations, String tableName, String entitySuffix, String innerPackage, PersistenceFlags flags,
        InheritanceInfo inheritance) {

        boolean versioned() {

            return flags.versioned();
        }

        boolean auditable() {

            return flags.auditable();
        }

        boolean softDelete() {

            return flags.softDelete();
        }

        String inheritanceStrategy() {

            return inheritance.strategy();
        }

        String discriminatorColumn() {

            return inheritance.discriminatorColumn();
        }

        String discriminatorValue() {

            return inheritance.discriminatorValue();
        }
    }

    /**
     * The values every inner entity's emission needs, resolved once per
     * application.
     *
     * <p>
     * Grouped rather than passed individually because each is fixed for the
     * whole application while the entity varies, and threading five unchanging
     * arguments through every step obscured which one actually differs.
     * </p>
     *
     * @param orchestrator    emits the generated stack
     * @param inverseResolver resolves the inverse side of relationships
     * @param apiSecurity     the application's OpenAPI security declaration
     * @param apiInfo         the application's OpenAPI document declaration
     * @param environment     the host compiler services
     */
    private record EmissionContext(
        StackGenerationOrchestrator orchestrator, SourceInverseRelationshipResolver inverseResolver,
        ApiSecurityConfig apiSecurity, ApiInfoConfig apiInfo, SourceEnvironment environment) {}

    /**
     * The query and bulk surfaces of an inner entity, resolved once for the checks and the emission alike.
     *
     * @param query the resolved query configuration.
     * @param bulk  the resolved bulk configuration.
     */
    private record InnerSurfaces(QueryConfig query, BulkConfig bulk) {}
}

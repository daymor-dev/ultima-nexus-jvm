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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import java.util.Objects;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import com.squareup.javapoet.WildcardTypeName;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.async.AsyncConfig;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.controller.ControllerCollaborator;
import dev.daymor.ultimanexus.jvm.processor.common.controller.ControllerCollaboratorResolver;
import dev.daymor.ultimanexus.jvm.processor.common.export.ExportConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiInfoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiSecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.action.ActionControllerWeave;
import dev.daymor.ultimanexus.jvm.processor.java.spring.action.ActionNaming;
import dev.daymor.ultimanexus.jvm.processor.java.spring.export.ExportControllerSupport;
import dev.daymor.ultimanexus.jvm.processor.java.spring.openapi.ControllerOpenApiWeave;
import dev.daymor.ultimanexus.jvm.processor.java.spring.openapi.VersioningEmitter;

/**
 * Generates a Spring {@code @RestController} class from entity
 * metadata.
 *
 * <p>
 * The generated class implements the appropriate Ultima Nexus MVC
 * controller interfaces and delegates to the generated input
 * adapter via {@code getInputAdapter*()} accessor methods. When
 * the entity hosts {@code @ManyToOne} relationships with a
 * {@code FIND} feature, the controller also emits parent-id query
 * endpoints that compose a {@code FilterCriterion} on the
 * auto-registered {@code <relationship>.id} path and delegate to
 * the entity's filtered {@code findAll} chain.
 * </p>
 *
 * {@snippet :
 *
 * ControllerClassGenerator gen = new ControllerClassGenerator(metadata, "proc.Name");
 *
 * JavaFile file = gen.generate();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings({
    "PMD.TooManyMethods", "PMD.CyclomaticComplexity", "PMD.CouplingBetweenObjects", "PMD.ExcessiveImports"
})
public final class ControllerClassGenerator {

    /**
     * The suffix for the generated controller class name.
     */
    private static final String SUFFIX = "Controller";

    /** The suffix for custom base type implementations. */
    private static final String IMPL_SUFFIX = "Impl";

    /** The suffix for the input adapter class name. */
    private static final String INPUT_ADAPTER_SUFFIX = "InputAdapter";

    /** The annotation member name for "value". */
    private static final String VALUE = "value";

    /** Field / constructor-param name for the bulk-PATCH content-type negotiator. */
    private static final String NEGOTIATOR_FIELD = "patchContentTypeNegotiator";

    /** Field / constructor-param name for the bulk-PATCH body deserializer. */
    private static final String DESERIALIZER_FIELD = "bodyDeserializer";

    /** Field / constructor-param name for the bulk-PATCH envelope parser. */
    private static final String BULK_REQUEST_PARSER_FIELD = "bulkRequestParser";

    /** Field / constructor-param name for the conversion service. */
    private static final String CONVERSION_SERVICE_FIELD = "conversionService";

    /** Constructor-body assignment template. */
    private static final String ASSIGN_TEMPLATE = "this.$N = $N";

    /** Field-getter return template. */
    private static final String RETURN_FIELD = "return $N";

    /** The entity metadata. */
    private final EntityMetadata metadata;

    /** The canonical name of the invoking processor. */
    private final String processorName;

    /** The wildcard ResponseEntity type. */
    private final ParameterizedTypeName responseEntityWildcard;

    /**
     * Whether filtering is enabled for the entity (so the controller
     * implements {@code MvcControllerFindAllFiltered} instead of
     * {@code MvcControllerFindAll}).
     */
    private final boolean filterEnabled;

    /**
     * Whether the count surface is enabled. When {@code true}, the
     * controller implements {@code MvcControllerCountFiltered} and exposes
     * the {@code getInputAdapterCountFiltered()} accessor. The chain is
     * uniformly filter-aware: count-enabled entities with no
     * {@code @Queryable(filterable = true)} bind an empty typed filter.
     */
    private final boolean countEnabled;

    /**
     * Whether the aggregate surface is enabled. When {@code true}, the
     * controller implements {@code MvcControllerAggregateFiltered} and
     * exposes the {@code getInputAdapterAggregateFiltered()} accessor.
     */
    private final boolean aggregateEnabled;

    /**
     * The resolved bulk configuration. Drives the predicate-driven
     * filtered-write controller contracts ({@code MvcControllerUpdateFiltered},
     * {@code MvcControllerPatchFiltered}, {@code MvcControllerDeleteFiltered})
     * and their {@code getInputAdapter*Filtered()} accessors.
     */
    private final BulkConfig bulkConfig;

    /** Whether {@code @Queryable} is present; drives the on-the-fly {@code ?fields=} controller weave. */
    private final boolean queryEnabled;

    /** Whether {@code @Queryable(filterable = true)} is explicitly set; selects the filtered on-the-fly variant. */
    private final boolean queryFilterEnabled;

    /** Whether {@code @Queryable(hateoas = true)} is set; emits HATEOAS-aware overrides wrapping responses. */
    private final boolean hateoasEnabled;

    /** Application-wide OpenAPI security; threaded into the weave for per-method {@code @SecurityRequirement}. */
    private final ApiSecurityConfig apiSecurity;

    /** Application-wide {@code @ApiInfo}; supplies the vendor token for {@code MEDIA_TYPE} versioning. */
    private final ApiInfoConfig apiInfo;

    /** The resolved {@code @Async} configuration; drives the {@code 202 Accepted} write-operation overrides. */
    private final AsyncConfig asyncConfig;

    /** The resolved {@code @Export} configuration; drives the {@code GET /export.<format>} endpoints. */
    private final ExportConfig exportConfig;

    /**
     * Creates a new controller class generator with filtering and
     * count disabled — convenience for tests that exercise the
     * baseline CRUD surface.
     *
     * {@snippet :
     *
     * ControllerClassGenerator gen = new ControllerClassGenerator(metadata, "proc.Name");
     * }
     *
     * @param metadata      the entity metadata
     * @param processorName the canonical processor name for {@code @Generated}
     */
    public ControllerClassGenerator(final EntityMetadata metadata, final String processorName) {

        this(metadata, processorName, false, false, false, WeaveOptions.DISABLED);
    }

    /**
     * Creates a new controller class generator with filter-mode selection but
     * no count, no bulk, no on-the-fly, and no HATEOAS — convenience for tests
     * that exercise only the filtered find surface.
     *
     * @param metadata      the entity metadata
     * @param processorName the canonical processor name for {@code @Generated}
     * @param filterEnabled whether the entity supports filtering
     */
    public ControllerClassGenerator(
        final EntityMetadata metadata, final String processorName, final boolean filterEnabled) {

        this(metadata, processorName, filterEnabled, false, false, WeaveOptions.DISABLED);
    }

    /**
     * Creates a new controller class generator.
     *
     * @param metadata         the entity metadata
     * @param processorName    the canonical processor name for
     *                         {@code @Generated}
     * @param filterEnabled    whether the broader filter chain is
     *                         enabled (count, aggregate, or explicit
     *                         {@code @Queryable(filterable = true)}
     *                         all flip this on)
     * @param countEnabled     whether the count surface is enabled
     * @param aggregateEnabled whether the aggregate surface is
     *                         enabled
     * @param weaveOptions     the resolved weave-options bundle
     *                         (bulk configuration, on-the-fly
     *                         {@code ?fields=} mode, HATEOAS opt-in)
     */
    public ControllerClassGenerator(
        final EntityMetadata metadata, final String processorName, final boolean filterEnabled,
        final boolean countEnabled, final boolean aggregateEnabled, final WeaveOptions weaveOptions) {

        this.metadata = metadata;
        this.processorName = processorName;
        this.filterEnabled = filterEnabled;
        this.countEnabled = countEnabled;
        this.aggregateEnabled = aggregateEnabled;
        this.bulkConfig = weaveOptions.bulkConfig();
        // On-the-fly projection assembles JPA Criteria queries over an injected EntityManager, so on
        // another store the controller would ask for a bean the application has no runtime to provide.
        this.queryEnabled
            = weaveOptions.onTheFlyMode() != OnTheFlyMode.DISABLED && metadata.adapterPlan().hasJpaOutput();
        this.queryFilterEnabled = weaveOptions.onTheFlyMode() == OnTheFlyMode.FILTERED;
        this.hateoasEnabled = weaveOptions.hateoasEnabled();
        this.apiSecurity = weaveOptions.apiSecurity();
        this.apiInfo = weaveOptions.apiInfo();
        this.asyncConfig = weaveOptions.asyncConfig();
        this.exportConfig = weaveOptions.exportConfig();
        this.responseEntityWildcard
            = ParameterizedTypeName.get(SpringClassNames.RESPONSE_ENTITY, WildcardTypeName.subtypeOf(Object.class));
    }

    /**
     * Generates the controller class as a {@link JavaFile}.
     *
     * {@snippet :
     * JavaFile file = gen.generate();
     * file.writeTo(filer);
     * }
     *
     * @return the generated Java file
     */
    public JavaFile generate() {

        final CrudOperationSet ops = metadata.operations();
        final String adapterField = NamingConventions.decapitalize(metadata.entitySimpleName()) + INPUT_ADAPTER_SUFFIX;

        final String generatedName;

        if (metadata.hasBaseType()) {

            generatedName = metadata.entitySimpleName() + SUFFIX + IMPL_SUFFIX;
        } else {

            generatedName = metadata.entitySimpleName() + SUFFIX;
        }

        final TypeSpec.Builder builder = TypeSpec.classBuilder(generatedName)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.REST_CONTROLLER)
            .addAnnotation(VersioningEmitter.controllerMapping(metadata.restPath(), metadata.apiMeta()))
            .addAnnotation(
                AnnotationSpec.builder(ProcessorClassNames.GENERATED).addMember(VALUE, "$S", processorName).build());

        ValidationGroupsControllerSupport.addClassLevelValidated(builder, metadata);
        final SecurityConfig securityConfig = metadata.dtoContext().securityConfig();
        SecurityCorsControllerSupport.addCrossOriginIfNeeded(builder, securityConfig);
        RateLimitControllerSupport.addRateLimitIfNeeded(builder, metadata.rateLimit());
        FeatureFlagControllerSupport.addFeatureFlagIfNeeded(builder, metadata.featureFlag());

        if (metadata.hasBaseType()) {

            if (metadata.baseTypeIsInterface()) {

                builder.addSuperinterface(metadata.baseType());
            } else {

                builder.superclass(metadata.baseType());
            }
        }

        addSuperInterfaces(builder, ops);

        final MethodSpec.Builder constructorBuilder = MethodSpec.constructorBuilder().addModifiers(Modifier.PUBLIC);

        final WriteOverrideClaims asyncClaims = WriteOverrideClaims.resolve(asyncConfig, ops);
        final BulkOverrideClaims asyncBulkClaims = BulkOverrideClaims.resolve(asyncConfig, bulkConfig);

        final SpringControllerCollaboratorTypes.ControllerSurfaceFlags shapeFlags
            = new SpringControllerCollaboratorTypes.ControllerSurfaceFlags(ops.hasPatchById() || patchFilteredEnabled(),
                hasBulkSurface(), patchAllEnabled(), queryEnabled, queryFilterEnabled, hateoasEnabled,
                asyncConfig.enabled(), exportConfig.isEnabled());

        for (final ControllerCollaborator collaborator: ControllerCollaboratorResolver
            .resolve(SpringControllerCollaboratorTypes.shapeInputs(metadata, shapeFlags))) {

            addCollaboratorField(builder, constructorBuilder, collaborator);
        }
        final ActionControllerWeave actionWeave = new ActionControllerWeave(metadata, new ActionNaming(metadata));
        CustomDependencySupport.addCustomDependencies(builder, constructorBuilder, metadata, adapterField);
        ExportControllerSupport.addExportEndpoints(builder, metadata, exportConfig);
        builder.addMethod(constructorBuilder.build());

        addAccessorMethods(builder, ops, adapterField);
        actionWeave.addEndpoints(builder);
        AsyncControllerWeave.addAsyncOverrides(builder, metadata, asyncConfig, asyncClaims);
        AsyncBulkControllerWeave.addAsyncOverrides(builder, metadata, asyncConfig, asyncBulkClaims);
        HateoasControllerSupport.addHandlerOverridesIfEnabled(builder, metadata, ops, filterEnabled, hateoasEnabled,
            asyncClaims);
        SecurityNonHateoasWeave.addPerMethodOverridesIfNeeded(builder, metadata, ops, filterEnabled, hateoasEnabled,
            asyncClaims);
        ValidationGroupsControllerSupport.addGroupedWriteOverrides(builder, metadata, ops, bulkConfig);
        ControllerOpenApiWeave.addOpenApiAnnotationsIfNeeded(builder, metadata,
            new ControllerOpenApiWeave.ReadSurfaceFlags(filterEnabled, countEnabled, aggregateEnabled), apiSecurity,
            bulkConfig, apiInfo);

        return JavaFile.builder(metadata.packageName(), builder.build())
            .indent("    ")
            .skipJavaLangImports(true)
            .build();
    }

    private static void addCollaboratorField(
        final TypeSpec.Builder builder, final MethodSpec.Builder constructorBuilder,
        final ControllerCollaborator collaborator) {

        builder.addField(
            FieldSpec.builder(collaborator.type(), collaborator.fieldName(), Modifier.PRIVATE, Modifier.FINAL).build());
        final ParameterSpec.Builder parameter
            = ParameterSpec.builder(collaborator.type(), collaborator.fieldName()).addModifiers(Modifier.FINAL);

        if (collaborator.qualifierBean() != null) {

            parameter.addAnnotation(AnnotationSpec.builder(SpringClassNames.QUALIFIER)
                .addMember(VALUE, "$S", collaborator.qualifierBean())
                .build());
        }
        constructorBuilder.addParameter(parameter.build())
            .addStatement(ASSIGN_TEMPLATE, collaborator.fieldName(), collaborator.fieldName());
    }

    private void addSuperInterfaces(final TypeSpec.Builder builder, final CrudOperationSet ops) {

        addReadByIdSuperInterfaces(builder, ops);
        addWriteSuperInterfaces(builder, ops);

        if (ops.hasFindAll()) {

            addFindAllSuperInterface(builder);
        }

        if (countEnabled) {

            addCountSuperInterface(builder);
        }

        if (aggregateEnabled) {

            addAggregateSuperInterface(builder);
        }
        addEnvelopeBulkSuperInterfaces(builder);
        addFilteredWriteSuperInterfaces(builder);

        if (queryEnabled) {

            OnTheFlyControllerSupport.addSuperInterfaces(builder, metadata, queryFilterEnabled);
        }
    }

    private boolean patchFilteredEnabled() {

        return bulkConfig.operations().contains(BulkOperation.PATCH_FILTERED);
    }

    private boolean patchAllEnabled() {

        return bulkConfig.operations().contains(BulkOperation.PATCH_ALL);
    }

    private void addEnvelopeBulkSuperInterfaces(final TypeSpec.Builder builder) {

        final ClassName domainType = DomainTypes.domainOf(metadata);
        final ClassName requestType = DomainTypes.requestOf(metadata);
        final TypeName boxedId = metadata.boxedIdType();

        if (bulkConfig.operations().contains(BulkOperation.SAVE_ALL)) {

            builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.MVC_CONTROLLER_SAVE_ALL, boxedId,
                boxedId, requestType, domainType));
        }

        if (bulkConfig.operations().contains(BulkOperation.UPDATE_ALL)) {

            builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.MVC_CONTROLLER_UPDATE_ALL, boxedId,
                boxedId, requestType, domainType));
        }

        if (patchAllEnabled()) {

            builder.addSuperinterface(
                ParameterizedTypeName.get(SpringClassNames.MVC_CONTROLLER_PATCH_ALL, boxedId, boxedId, domainType));
        }

        if (bulkConfig.operations().contains(BulkOperation.DELETE_ALL_BY_ID)) {

            builder.addSuperinterface(
                ParameterizedTypeName.get(SpringClassNames.MVC_CONTROLLER_DELETE_ALL_BY_ID, boxedId, boxedId));
        }
    }

    private void addFilteredWriteSuperInterfaces(final TypeSpec.Builder builder) {

        if (bulkConfig.operations().contains(BulkOperation.UPDATE_FILTERED)) {

            builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.MVC_CONTROLLER_UPDATE_FILTERED,
                DomainTypes.filterRequestOf(metadata), metadata.boxedIdType(), metadata.boxedIdType(),
                DomainTypes.requestOf(metadata), DomainTypes.domainOf(metadata)));
        }

        if (patchFilteredEnabled()) {

            builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.MVC_CONTROLLER_PATCH_FILTERED,
                DomainTypes.filterRequestOf(metadata), metadata.boxedIdType(), metadata.boxedIdType(),
                DomainTypes.domainOf(metadata)));
        }

        if (bulkConfig.operations().contains(BulkOperation.DELETE_FILTERED)) {

            builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.MVC_CONTROLLER_DELETE_FILTERED,
                DomainTypes.filterRequestOf(metadata), metadata.boxedIdType(), metadata.boxedIdType()));
        }
    }

    private void addReadByIdSuperInterfaces(final TypeSpec.Builder builder, final CrudOperationSet ops) {

        if (ops.hasFindById()) {

            builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.MVC_CONTROLLER_FIND_BY_ID,
                metadata.boxedIdType(), metadata.boxedIdType(), DomainTypes.domainOf(metadata)));
        }

        if (metadata.hasBusinessKey() && !metadata.businessKey().isCompound()) {

            builder
                .addSuperinterface(ParameterizedTypeName.get(BusinessKeyClassNames.MVC_CONTROLLER_FIND_BY_BUSINESS_KEY,
                    metadata.businessKey().keyType(), DomainTypes.domainOf(metadata)));
        }

        if (ops.hasExistsById()) {

            builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.MVC_CONTROLLER_EXISTS_BY_ID,
                metadata.boxedIdType(), metadata.boxedIdType(), DomainTypes.domainOf(metadata)));
        }
    }

    private void addWriteSuperInterfaces(final TypeSpec.Builder builder, final CrudOperationSet ops) {

        if (ops.exposesSave()) {

            builder.addSuperinterface(
                ParameterizedTypeName.get(SpringClassNames.MVC_CONTROLLER_SAVE, metadata.boxedIdType(),
                    metadata.boxedIdType(), DomainTypes.requestOf(metadata), DomainTypes.domainOf(metadata)));
        }

        if (ops.hasUpdateById()) {

            builder.addSuperinterface(
                ParameterizedTypeName.get(SpringClassNames.MVC_CONTROLLER_UPDATE_BY_ID, metadata.boxedIdType(),
                    metadata.boxedIdType(), DomainTypes.requestOf(metadata), DomainTypes.domainOf(metadata)));
        }

        if (ops.hasPatchById()) {

            builder
                .addSuperinterface(ParameterizedTypeName.get(SpringClassNames.MVC_CONTROLLER_PATCH_BY_ID_MULTI_STRATEGY,
                    metadata.boxedIdType(), metadata.boxedIdType(), DomainTypes.domainOf(metadata)));
        }

        if (ops.hasDeleteById()) {

            builder.addSuperinterface(
                ParameterizedTypeName.get(SpringClassNames.MVC_CONTROLLER_DELETE_BY_ID, metadata.boxedIdType(),
                    metadata.boxedIdType(), DomainTypes.domainOf(metadata), DomainTypes.domainOf(metadata)));
        }

        if (ops.hasDeleteById() && metadata.restorable()) {

            builder.addSuperinterface(
                ParameterizedTypeName.get(SpringClassNames.MVC_CONTROLLER_RESTORE_BY_ID, metadata.boxedIdType(),
                    metadata.boxedIdType(), DomainTypes.domainOf(metadata), DomainTypes.domainOf(metadata)));
            builder
                .addSuperinterface(ParameterizedTypeName.get(SpringSoftDeleteClassNames.MVC_CONTROLLER_FIND_ALL_DELETED,
                    metadata.boxedIdType(), DomainTypes.domainOf(metadata)));
        }
    }

    private void addFindAllSuperInterface(final TypeSpec.Builder builder) {

        if (filterEnabled) {

            builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.MVC_CONTROLLER_FIND_ALL_FILTERED,
                DomainTypes.filterRequestOf(metadata), metadata.boxedIdType(), DomainTypes.domainOf(metadata)));
        } else {

            builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.MVC_CONTROLLER_FIND_ALL,
                metadata.boxedIdType(), DomainTypes.domainOf(metadata)));
        }
    }

    private void addCountSuperInterface(final TypeSpec.Builder builder) {

        builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.MVC_CONTROLLER_COUNT_FILTERED,
            DomainTypes.filterRequestOf(metadata), metadata.boxedIdType()));
    }

    private void addAggregateSuperInterface(final TypeSpec.Builder builder) {

        builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.MVC_CONTROLLER_AGGREGATE_FILTERED,
            DomainTypes.filterRequestOf(metadata), DomainTypes.aggregateRequestOf(metadata), metadata.boxedIdType()));
    }

    private
        void addAccessorMethods(final TypeSpec.Builder builder, final CrudOperationSet ops, final String adapterField) {

        addReadByIdAccessors(builder, ops, adapterField);
        addWriteAccessors(builder, ops, adapterField);

        if (ops.hasFindAll()) {

            addFindAllAccessor(builder, adapterField);
        }

        if (countEnabled) {

            addCountAccessor(builder, adapterField);
        }

        if (aggregateEnabled) {

            addAggregateAccessor(builder, adapterField);
        }
        addEnvelopeBulkAccessors(builder, ops, adapterField);
        addFilteredWriteAccessors(builder, ops, adapterField);

        if (hasBulkSurface()) {

            BulkSupportAccessors.addTo(builder, bulkConfig);
        }

        if (queryEnabled) {

            OnTheFlyControllerSupport.addAccessors(builder, metadata, queryFilterEnabled);
        }
    }

    private boolean hasBulkSurface() {

        return !bulkConfig.operations().isEmpty();
    }

    private void addEnvelopeBulkAccessors(
        final TypeSpec.Builder builder, final CrudOperationSet ops, final String adapterField) {

        final ClassName domainType = DomainTypes.domainOf(metadata);
        final ClassName requestType = DomainTypes.requestOf(metadata);
        final TypeName boxedId = metadata.boxedIdType();

        if (bulkConfig.operations().contains(BulkOperation.SAVE_ALL)) {

            builder
                .addMethod(
                    adapterGetter(
                        "getInputAdapterSaveAll", ParameterizedTypeName.get(SpringClassNames.INPUT_ADAPTER_SAVE_ALL,
                            boxedId, boxedId, requestType, domainType, SpringClassNames.BULK_RESPONSE_BODY),
                        adapterField));
        }

        if (bulkConfig.operations().contains(BulkOperation.UPDATE_ALL)) {

            builder
                .addMethod(
                    adapterGetter(
                        "getInputAdapterUpdateAll", ParameterizedTypeName.get(SpringClassNames.INPUT_ADAPTER_UPDATE_ALL,
                            boxedId, boxedId, requestType, domainType, SpringClassNames.BULK_RESPONSE_BODY),
                        adapterField));
        }

        if (patchAllEnabled()) {

            addPatchAllAccessors(builder, ops, adapterField);
        }

        if (bulkConfig.operations().contains(BulkOperation.DELETE_ALL_BY_ID)) {

            builder.addMethod(adapterGetter("getInputAdapterDeleteAllById",
                ParameterizedTypeName.get(SpringClassNames.INPUT_ADAPTER_DELETE_ALL_BY_ID, boxedId, boxedId,
                    SpringClassNames.BULK_RESPONSE_BODY),
                adapterField));
        }
    }

    private void addPatchAllAccessors(
        final TypeSpec.Builder builder, final CrudOperationSet ops, final String adapterField) {

        final TypeName boxedId = metadata.boxedIdType();
        builder.addMethod(
            adapterGetter("getInputAdapterPatchAll", ParameterizedTypeName.get(SpringClassNames.INPUT_ADAPTER_PATCH_ALL,
                boxedId, boxedId, DomainTypes.domainOf(metadata), SpringClassNames.BULK_RESPONSE_BODY), adapterField));
        builder.addMethod(BulkSupportAccessors.fieldGetter("getPatchContentTypeNegotiator",
            SpringClassNames.PATCH_CONTENT_TYPE_NEGOTIATOR, NEGOTIATOR_FIELD));
        builder.addMethod(BulkSupportAccessors.fieldGetter("getBodyDeserializer", SpringClassNames.BODY_DESERIALIZER,
            DESERIALIZER_FIELD));
        builder.addMethod(BulkSupportAccessors.fieldGetter("getBulkRequestParser", SpringClassNames.BULK_REQUEST_PARSER,
            BULK_REQUEST_PARSER_FIELD));
        builder.addMethod(BulkSupportAccessors.fieldGetter("getConversionService", SpringClassNames.CONVERSION_SERVICE,
            CONVERSION_SERVICE_FIELD));
        builder.addMethod(MethodSpec.methodBuilder("getIdAdaptedType")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(ClassName.get(Class.class), boxedId))
            .addStatement("return $T.class", boxedId)
            .build());

        if (!ops.hasPatchById() && !patchFilteredEnabled()) {

            MultiStrategyPatchControllerSupport.addAllowedStrategiesAccessor(builder, metadata.patch().allowed());
        }
    }

    private void addFilteredWriteAccessors(
        final TypeSpec.Builder builder, final CrudOperationSet ops, final String adapterField) {

        if (bulkConfig.operations().contains(BulkOperation.UPDATE_FILTERED)) {

            builder.addMethod(adapterGetter("getInputAdapterUpdateFiltered",
                ParameterizedTypeName.get(SpringClassNames.INPUT_ADAPTER_UPDATE_FILTERED,
                    DomainTypes.filterRequestOf(metadata), metadata.boxedIdType(), metadata.boxedIdType(),
                    DomainTypes.requestOf(metadata), DomainTypes.domainOf(metadata),
                    SpringClassNames.BULK_RESPONSE_BODY),
                adapterField));
        }

        if (patchFilteredEnabled()) {

            builder.addMethod(adapterGetter("getInputAdapterPatchFiltered",
                ParameterizedTypeName.get(SpringClassNames.INPUT_ADAPTER_PATCH_FILTERED,
                    DomainTypes.filterRequestOf(metadata), metadata.boxedIdType(), metadata.boxedIdType(),
                    DomainTypes.domainOf(metadata), SpringClassNames.BULK_RESPONSE_BODY),
                adapterField));

            if (!ops.hasPatchById()) {

                MultiStrategyPatchControllerSupport.addPayloadParsingAccessors(builder, metadata.patch().allowed());
            }
        }

        if (bulkConfig.operations().contains(BulkOperation.DELETE_FILTERED)) {

            builder.addMethod(adapterGetter("getInputAdapterDeleteFiltered",
                ParameterizedTypeName.get(SpringClassNames.INPUT_ADAPTER_DELETE_FILTERED,
                    DomainTypes.filterRequestOf(metadata), metadata.boxedIdType(), metadata.boxedIdType(),
                    SpringClassNames.BULK_RESPONSE_BODY),
                adapterField));

            if (bulkConfig.operations().contains(BulkOperation.DELETE_ALL)) {

                builder.addMethod(MethodSpec.methodBuilder("unfilteredDeleteOperation")
                    .addAnnotation(Override.class)
                    .addModifiers(Modifier.PUBLIC)
                    .returns(BulkOperation.class)
                    .addStatement("return $T.$L", BulkOperation.class, BulkOperation.DELETE_ALL.name())
                    .build());
            }
        }
    }

    private void addAggregateAccessor(final TypeSpec.Builder builder, final String adapterField) {

        builder.addMethod(adapterGetter("getInputAdapterAggregateFiltered",
            ParameterizedTypeName.get(SpringClassNames.INPUT_ADAPTER_AGGREGATE_FILTERED,
                DomainTypes.filterRequestOf(metadata), DomainTypes.aggregateRequestOf(metadata), metadata.boxedIdType(),
                responseEntityWildcard),
            adapterField));
    }

    private void addReadByIdAccessors(
        final TypeSpec.Builder builder, final CrudOperationSet ops, final String adapterField) {

        if (ops.hasFindById()) {

            builder
                .addMethod(
                    adapterGetter("getInputAdapterFindById",
                        ParameterizedTypeName.get(SpringClassNames.INPUT_ADAPTER_FIND_BY_ID, metadata.boxedIdType(),
                            metadata.boxedIdType(), DomainTypes.domainOf(metadata), responseEntityWildcard),
                        adapterField));

            if (ConditionalControllerSupport.hasValidators(metadata)) {

                ConditionalControllerSupport.addReadConditionalOverrides(builder, metadata);
            }
        }

        if (metadata.hasBusinessKey()) {

            final ParameterizedTypeName adapterType
                = ParameterizedTypeName.get(BusinessKeyClassNames.INPUT_ADAPTER_FIND_BY_BUSINESS_KEY,
                    metadata.businessKey().keyType(), DomainTypes.domainOf(metadata), responseEntityWildcard);

            if (metadata.businessKey().isCompound()) {

                BusinessKeyControllerSupport.addCompoundLookup(builder, metadata, adapterType, adapterField,
                    responseEntityWildcard);
            } else {

                builder.addMethod(adapterGetter("getInputAdapterFindByBusinessKey", adapterType, adapterField));
            }
        }

        if (ops.hasExistsById()) {

            builder.addMethod(adapterGetter("getInputAdapterExistsById",
                ParameterizedTypeName.get(SpringClassNames.INPUT_ADAPTER_EXISTS_BY_ID, metadata.boxedIdType(),
                    metadata.boxedIdType(), responseEntityWildcard),
                adapterField));
        }
    }

    @SuppressWarnings("PMD.NPathComplexity")
    private
        void addWriteAccessors(final TypeSpec.Builder builder, final CrudOperationSet ops, final String adapterField) {

        if (ops.exposesSave()) {

            builder.addMethod(adapterGetter("getInputAdapterSave",
                ParameterizedTypeName.get(SpringClassNames.INPUT_ADAPTER_SAVE, metadata.boxedIdType(),
                    metadata.boxedIdType(), DomainTypes.requestOf(metadata), DomainTypes.domainOf(metadata),
                    responseEntityWildcard),
                adapterField));
        }

        if (ops.hasUpdateById()) {

            builder.addMethod(adapterGetter("getInputAdapterUpdateById",
                ParameterizedTypeName.get(SpringClassNames.INPUT_ADAPTER_UPDATE_BY_ID, metadata.boxedIdType(),
                    metadata.boxedIdType(), DomainTypes.requestOf(metadata), DomainTypes.domainOf(metadata),
                    responseEntityWildcard),
                adapterField));
        }

        if (ops.hasPatchById()) {

            builder
                .addMethod(
                    adapterGetter("getInputAdapterPatchById",
                        ParameterizedTypeName.get(SpringClassNames.INPUT_ADAPTER_PATCH_BY_ID, metadata.boxedIdType(),
                            metadata.boxedIdType(), DomainTypes.domainOf(metadata), responseEntityWildcard),
                        adapterField));
            MultiStrategyPatchControllerSupport.addPayloadParsingAccessors(builder, metadata.patch().allowed());
        }

        if (ops.hasDeleteById()) {

            builder
                .addMethod(
                    adapterGetter("getInputAdapterDeleteById",
                        ParameterizedTypeName.get(SpringClassNames.INPUT_ADAPTER_DELETE_BY_ID, metadata.boxedIdType(),
                            metadata.boxedIdType(), DomainTypes.domainOf(metadata), responseEntityWildcard),
                        adapterField));
        }

        if (ops.hasDeleteById() && metadata.restorable()) {

            builder
                .addMethod(
                    adapterGetter("getInputAdapterRestoreById",
                        ParameterizedTypeName.get(SpringClassNames.INPUT_ADAPTER_RESTORE_BY_ID, metadata.boxedIdType(),
                            metadata.boxedIdType(), DomainTypes.domainOf(metadata), responseEntityWildcard),
                        adapterField));

            if (ConditionalControllerSupport.hasValidators(metadata)) {

                ConditionalControllerSupport.addRestorePreconditionOverride(builder, metadata);
            }
            builder
                .addMethod(
                    adapterGetter("getInputAdapterFindAllDeleted",
                        ParameterizedTypeName.get(SpringSoftDeleteClassNames.INPUT_ADAPTER_FIND_ALL_DELETED,
                            metadata.boxedIdType(), DomainTypes.domainOf(metadata), responseEntityWildcard),
                        adapterField));
        }

        int writeSurfaces = 0;

        if (ops.hasPatchById()) {

            writeSurfaces++;
        }

        if (ops.hasUpdateById()) {

            writeSurfaces++;
        }

        if (ops.hasDeleteById()) {

            writeSurfaces++;
        }

        if (writeSurfaces > 0 && (ConditionalControllerSupport.hasValidators(metadata) || writeSurfaces > 1)) {

            ConditionalControllerSupport.addWritePreconditionOverride(builder, metadata);
        }
    }

    private void addFindAllAccessor(final TypeSpec.Builder builder, final String adapterField) {

        if (filterEnabled) {

            builder.addMethod(adapterGetter("getInputAdapterFindAllFiltered",
                ParameterizedTypeName.get(SpringClassNames.INPUT_ADAPTER_FIND_ALL_FILTERED,
                    DomainTypes.filterRequestOf(metadata), metadata.boxedIdType(), DomainTypes.domainOf(metadata),
                    responseEntityWildcard),
                adapterField));
        } else {

            final ParameterizedTypeName findAllQueryOfModel
                = ParameterizedTypeName.get(SpringClassNames.FIND_ALL_QUERY, DomainTypes.domainOf(metadata));
            builder
                .addMethod(
                    adapterGetter("getInputAdapterFindAll",
                        ParameterizedTypeName.get(SpringClassNames.INPUT_ADAPTER_FIND_ALL, findAllQueryOfModel,
                            metadata.boxedIdType(), DomainTypes.domainOf(metadata), responseEntityWildcard),
                        adapterField));
        }
    }

    private void addCountAccessor(final TypeSpec.Builder builder, final String adapterField) {

        builder
            .addMethod(adapterGetter("getInputAdapterCountFiltered",
                ParameterizedTypeName.get(SpringClassNames.INPUT_ADAPTER_COUNT_FILTERED,
                    DomainTypes.filterRequestOf(metadata), metadata.boxedIdType(), responseEntityWildcard),
                adapterField));
    }

    private static MethodSpec adapterGetter(
        final String methodName, final ParameterizedTypeName returnType, final String fieldName) {

        return MethodSpec.methodBuilder(methodName)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(returnType)
            .addStatement(RETURN_FIELD, fieldName)
            .build();
    }

    /**
     * Bundle of optional weave configuration the controller generator
     * threads to its support helpers.
     *
     * @param  bulkConfig     the resolved bulk configuration
     * @param  onTheFlyMode   the on-the-fly {@code ?fields=} mode
     * @param  hateoasEnabled whether {@code @Queryable(hateoas = true)} is set
     * @param  apiSecurity    the OpenAPI security declaration; drives per-operation
     *                        {@code @SecurityRequirement} emission under {@code @Secured}
     * @param  apiInfo        the {@code @ApiInfo} block; supplies the {@code MEDIA_TYPE} vendor token
     * @param  asyncConfig    the {@code @Async} configuration; drives the {@code 202 Accepted} overrides
     * @param  exportConfig   the {@code @Export} configuration; drives the {@code GET /export.<format>} endpoints
     * @author                Malcolm Rozé
     * @since                 0.9.0
     */
    public record WeaveOptions(
        BulkConfig bulkConfig, OnTheFlyMode onTheFlyMode, boolean hateoasEnabled, ApiSecurityConfig apiSecurity,
        ApiInfoConfig apiInfo, AsyncConfig asyncConfig, ExportConfig exportConfig) {

        /** Shared marker for the un-customised baseline. */
        public static final WeaveOptions DISABLED
            = new WeaveOptions(BulkConfig.disabled(), OnTheFlyMode.DISABLED, false, ApiSecurityConfig.disabled(),
                ApiInfoConfig.disabled(), AsyncConfig.disabled(), ExportConfig.disabled());

        /**
         * Canonical constructor performing null-validation.
         *
         * @param bulkConfig     the resolved bulk configuration
         * @param onTheFlyMode   the on-the-fly mode
         * @param hateoasEnabled whether HATEOAS is enabled
         * @param apiSecurity    the resolved API security
         * @param apiInfo        the resolved application info block
         * @param asyncConfig    the resolved async configuration
         * @param exportConfig   the resolved export configuration
         */
        public WeaveOptions {

            Objects.requireNonNull(bulkConfig, "bulkConfig");
            Objects.requireNonNull(onTheFlyMode, "onTheFlyMode");
            Objects.requireNonNull(apiSecurity, "apiSecurity");
            Objects.requireNonNull(apiInfo, "apiInfo");
            Objects.requireNonNull(asyncConfig, "asyncConfig");
            Objects.requireNonNull(exportConfig, "exportConfig");
        }
    }

    /**
     * Tri-state describing whether the on-the-fly {@code ?fields=}
     * controller weave is emitted and which find-all variant
     * (unfiltered or filtered) is wired.
     *
     * <p>
     * Bundling these two booleans into one enum prevents the
     * inconsistent state "{@code queryEnabled = false} but
     * {@code queryFilterEnabled = true}" from being expressible at
     * the call site.
     * </p>
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public enum OnTheFlyMode {

        /** {@code @Queryable} is absent — no on-the-fly weave. */
        DISABLED,

        /**
         * {@code @Queryable} present without
         * {@code filterable = true} — weave the find-by-id and
         * unfiltered find-all on-the-fly handlers.
         */
        UNFILTERED,

        /**
         * {@code @Queryable(filterable = true)} — weave the
         * find-by-id and filtered find-all on-the-fly handlers
         * plus the {@link OnTheFlyControllerSupport
         * spec-builder bean} dependency.
         */
        FILTERED
    }
}

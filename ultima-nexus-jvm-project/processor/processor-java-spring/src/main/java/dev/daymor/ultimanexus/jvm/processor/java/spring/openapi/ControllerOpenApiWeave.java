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

package dev.daymor.ultimanexus.jvm.processor.java.spring.openapi;

import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiInfoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiMetaConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiSecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.DefaultResponseCodeRegistry;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.OperationDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.OperationKind;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ResponseCode;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ResponseCodeRegistry;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Codegen helper that emits OpenAPI / Swagger annotations on the
 * framework's generated {@code @RestController} classes so
 * {@code springdoc-openapi} produces a complete, drift-free
 * OpenAPI 3.1 spec at runtime on {@code /v3/api-docs}.
 *
 * <p>
 * Two emissions happen here:
 * </p>
 * <ol>
 * <li>A class-level {@code @Tag} that groups every operation on
 * the controller under the entity's simple name.</li>
 * <li>A per-operation {@code @ApiResponses({...})} matrix sourced
 * from the {@link ResponseCodeRegistry} SPI in
 * {@code processor-java-common}. Where a prior weave
 * (security, HATEOAS, conditional) already emitted a method
 * override, the matrix is appended to the existing
 * {@link MethodSpec}. Where no override exists yet, this
 * weave emits a minimal delegating override carrying only the
 * {@code @ApiResponses} annotation, so springdoc sees the
 * per-entity context at runtime.</li>
 * </ol>
 *
 * <p>
 * The weave is additive only: when the user has hand-rolled an
 * {@code @ApiResponses} annotation on the generated controller (via
 * a subclass override or a {@code @Configuration} post-processor),
 * the framework's emission is suppressed for that method. The class
 * is constructed once per generated controller and is not
 * thread-safe — the framework's annotation processor is
 * single-threaded.
 * </p>
 *
 * {@snippet :
 *
 * ControllerOpenApiWeave.addOpenApiAnnotationsIfNeeded(builder, metadata, surfaces);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Internal
@SuppressWarnings({
    "PMD.TooManyMethods", "PMD.GodClass", "PMD.CouplingBetweenObjects", "checkstyle:MethodCount"
})
public final class ControllerOpenApiWeave {

    /** {@code @Tag.name} attribute name. */
    private static final String NAME = "name";

    /** Shared {@code org.springframework.web.bind.annotation} package. */
    private static final String SPRING_WEB_BIND = "org.springframework.web.bind.annotation";

    /** Shared {@code MvcControllerXxx} readable package. */
    private static final String MVC_READABLE = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.readable";

    /** Shared {@code MvcControllerXxx} pagination package. */
    private static final String MVC_PAGINATION = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.pagination";

    /** Shared {@code MvcControllerXxx} filter package. */
    private static final String MVC_FILTER = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.filter";

    /** Spring's {@code @ModelAttribute}. */
    private static final ClassName MODEL_ATTRIBUTE = ClassName.get(SPRING_WEB_BIND, "ModelAttribute");

    /** Find-all query-string parameter name. */
    private static final String QUERY_PARAM = "query";

    /** Filter-request parameter name. */
    private static final String FILTER_PARAM = "filter";

    /** Aggregate-request parameter name. */
    private static final String AGGREGATE_PARAM = "aggregate";

    /** Delegation statement template. */
    private static final String DELEGATE_TEMPLATE = "return $T.super.$N($L)";

    /** Suffix used for the typed filter-request record. */
    private static final String FILTER_REQUEST_SUFFIX = "FilterRequest";

    /** Suffix used for the typed aggregate-request record. */
    private static final String AGGREGATE_REQUEST_SUFFIX = "AggregateRequest";

    /** Generated controller method name for find-by-id reads. */
    private static final String FIND_BY_ID_METHOD = "findById";

    /** Generated controller method name for unfiltered find-all reads. */
    private static final String FIND_ALL_METHOD = "findAll";

    /** Generated controller method name for filtered find-all reads. */
    private static final String FIND_ALL_FILTERED_METHOD = "findAllFiltered";

    /** Generated controller method name for filtered count reads. */
    private static final String COUNT_FILTERED_METHOD = "countFiltered";

    /** Generated controller method name for filtered aggregate reads. */
    private static final String AGGREGATE_FILTERED_METHOD = "aggregateFiltered";

    /** The status of a request refused by a safety policy or a reused key. */
    private static final int UNPROCESSABLE_ENTITY = 422;

    /** Generated controller method name for create writes. */
    private static final String SAVE_METHOD = "save";

    /** Generated controller method name for full-replacement writes. */
    private static final String UPDATE_BY_ID_METHOD = "updateById";

    /** Generated controller method name for partial-update writes. */
    private static final String PATCH_BY_ID_METHOD = "patchById";

    /** Generated controller method name for delete writes. */
    private static final String DELETE_BY_ID_METHOD = "deleteById";

    private ControllerOpenApiWeave() {

        // Not instantiable
    }

    /**
     * Emits the class-level {@link SpringOpenApiClassNames#TAG}
     * annotation on the generated controller and attaches the
     * per-operation OpenAPI metadata stack ({@code @Operation},
     * {@code @ApiResponses}, deprecation headers,
     * {@code Idempotency-Key} parameter, and
     * {@code @SecurityRequirement} when applicable) to every
     * enabled CRUD method.
     *
     * @param builder     the controller class builder to decorate.
     * @param metadata    the entity metadata.
     * @param surfaces    the per-controller read surface flags.
     * @param apiSecurity the resolved application-wide OpenAPI
     *                    security declaration; drives the
     *                    per-operation
     *                    {@code @SecurityRequirement} emission
     *                    on every method whose entity also
     *                    carries {@code @Secured}. Pass
     *                    {@link ApiSecurityConfig#disabled()}
     *                    when the application is not declaring a
     *                    security scheme.
     * @param bulkConfig  the resolved per-entity bulk configuration;
     *                    drives the per-bulk-kind
     *                    {@code @ApiResponses} matrix emission
     *                    (and the inherited bulk method override
     *                    that carries it). Pass
     *                    {@link BulkConfig#disabled()} when the
     *                    entity declares no bulk surface.
     * @param apiInfo     the resolved application-wide
     *                    {@code @ApiInfo} block; supplies the
     *                    vendor media-type token consumed by
     *                    {@link VersioningEmitter#consumesFor(ApiMetaConfig)} when the entity uses the
     *                    {@code MEDIA_TYPE} versioning strategy.
     *                    Pass {@link ApiInfoConfig#disabled()} when
     *                    the application is not declaring an
     *                    {@code @ApiInfo} block.
     */
    public static void addOpenApiAnnotationsIfNeeded(
        final TypeSpec.Builder builder, final EntityMetadata metadata, final ReadSurfaceFlags surfaces,
        final ApiSecurityConfig apiSecurity, final BulkConfig bulkConfig, final ApiInfoConfig apiInfo) {

        addClassLevelOpenApi(builder, metadata, DeprecatedApiAnnotationEmitter.SERVLET_MARKER);

        if (metadata.hasBaseType()) {

            return;
        }
        emitApiResponses(builder, metadata, surfaces, apiSecurity, bulkConfig, apiInfo);
    }

    /**
     * Adds the class-level OpenAPI annotations of a controller: the {@code @Tag} that groups its operations by
     * entity (or by the first {@code @ApiMeta(tags)}), and the runtime deprecation marker when the entity is
     * deprecated.
     *
     * @param builder  the controller under construction.
     * @param metadata the entity.
     * @param marker   the stack's deprecation marker, {@link DeprecatedApiAnnotationEmitter#SERVLET_MARKER} or
     *                 {@link DeprecatedApiAnnotationEmitter#REACTIVE_MARKER}.
     */
    public static void addClassLevelOpenApi(
        final TypeSpec.Builder builder, final EntityMetadata metadata, final ClassName marker) {

        builder.addAnnotation(AnnotationSpec.builder(SpringOpenApiClassNames.TAG)
            .addMember(NAME, "$S", resolveControllerTag(metadata))
            .build());
        final AnnotationSpec deprecatedApi
            = DeprecatedApiAnnotationEmitter.build(metadata.apiMeta().deprecation(), marker);

        if (deprecatedApi != null) {

            builder.addAnnotation(deprecatedApi);
        }
    }

    private static String resolveControllerTag(final EntityMetadata metadata) {

        final ApiMetaConfig apiMeta = metadata.apiMeta();

        if (apiMeta.enabled() && !apiMeta.tags().isEmpty()) {

            return apiMeta.tags().iterator().next();
        }
        return metadata.entitySimpleName();
    }

    private static void emitApiResponses(
        final TypeSpec.Builder builder, final EntityMetadata metadata, final ReadSurfaceFlags surfaces,
        final ApiSecurityConfig apiSecurity, final BulkConfig bulkConfig, final ApiInfoConfig apiInfo) {

        final PreparedWeave weave = prepare(metadata, apiSecurity, apiInfo);
        emitForEnabledReads(builder, weave.context(), surfaces, weave.flags());
        emitForEnabledWrites(builder, weave.context(), weave.flags());

        if (bulkConfig.enabled()) {

            emitForEnabledBulk(builder, weave.context(), weave.flags(), bulkConfig.operations(), BulkStack.MVC);
        }
    }

    /**
     * Decorates the bulk handlers of a generated controller with the OpenAPI matrix of their operation: the
     * {@code @ApiResponses} (200 and 207 carrying the bulk result schema, the problem-detail failures), the
     * {@code @Operation} and security requirement, and, for an idempotent entity, the {@code Idempotency-Key}
     * parameter.
     *
     * <p>
     * The blocking weave does this as part of {@link #addOpenApiAnnotationsIfNeeded}; a stack that weaves the
     * other surfaces itself calls this entry alone. A handler the controller does not yet override is
     * re-declared as a delegating override so the annotations have a method to sit on.
     * </p>
     *
     * @param builder     the controller under construction.
     * @param metadata    the entity.
     * @param apiSecurity the application-wide security scheme.
     * @param apiInfo     the application-wide API information.
     * @param operations  the bulk operations whose handler the controller inherits.
     * @param stack       the web stack the controller runs on.
     */
    public static void addBulkOpenApi(
        final TypeSpec.Builder builder, final EntityMetadata metadata, final ApiSecurityConfig apiSecurity,
        final ApiInfoConfig apiInfo, final Set<BulkOperation> operations, final BulkStack stack) {

        if (metadata.hasBaseType()) {

            return;
        }
        final AnnotationSpec marker;

        if (stack == BulkStack.REACTIVE) {

            marker = IdempotentAnnotationEmitter.reactive();
        } else {

            marker = IdempotentAnnotationEmitter.build();
        }
        final PreparedWeave weave = prepare(metadata, apiSecurity, apiInfo, marker);
        emitForEnabledBulk(builder, weave.context(), weave.flags(), operations, stack);
    }

    static PreparedWeave prepare(
        final EntityMetadata metadata, final ApiSecurityConfig apiSecurity, final ApiInfoConfig apiInfo) {

        return prepare(metadata, apiSecurity, apiInfo, IdempotentAnnotationEmitter.build());
    }

    static PreparedWeave prepare(
        final EntityMetadata metadata, final ApiSecurityConfig apiSecurity, final ApiInfoConfig apiInfo,
        final AnnotationSpec idempotentMarker) {

        final SecurityConfig security = metadata.dtoContext().securityConfig();
        final EntityFlags flags = new EntityFlags(security.enabled(), security.enabled()
            && (security.fieldAccess() || security.preAuth().hasAnyExpression() || !security.roleMatrix().isEmpty()),
            metadata.versioned() || metadata.auditable(), metadata.persistenceConfig().immutable());
        final ApiMetaConfig apiMeta = metadata.apiMeta();
        final List<AnnotationSpec> deprecationHeaders = DeprecationHeadersEmitter.build(apiMeta.deprecation());
        final AnnotationSpec operationAnnotation = OperationEmitter.build(apiMeta);
        final AnnotationSpec securityRequirement = resolveSecurityRequirement(security, apiSecurity);
        final WeaveContext context = new WeaveContext(metadata, apiMeta, apiInfo,
            new WeaveAnnotations(deprecationHeaders, operationAnnotation, securityRequirement, idempotentMarker));
        return new PreparedWeave(context, flags);
    }

    private static @Nullable
        AnnotationSpec resolveSecurityRequirement(final SecurityConfig security, final ApiSecurityConfig apiSecurity) {

        if (!security.enabled()) {

            return null;
        }
        return SecurityRequirementEmitter.build(apiSecurity);
    }

    private static void emitForEnabledReads(
        final TypeSpec.Builder builder, final WeaveContext context, final ReadSurfaceFlags surfaces,
        final EntityFlags flags) {

        final ResponseCodeRegistry registry = DefaultResponseCodeRegistry.INSTANCE;
        final EntityMetadata metadata = context.metadata();

        if (metadata.operations().hasFindById()) {

            attachOrEmit(builder, FIND_BY_ID_METHOD, () -> buildFindByIdOverride(metadata),
                registry.codesFor(new OperationDescriptor(OperationKind.FIND_BY_ID, true, false, flags.etag(),
                    flags.securityEnabled(), flags.hasGating(), flags.immutable())),
                context, OperationKind.FIND_BY_ID);
        }

        if (metadata.operations().hasFindAll()) {

            emitFindAll(builder, context, surfaces.filterEnabled(), flags);
        }

        if (surfaces.countEnabled()) {

            attachOrEmit(builder, COUNT_FILTERED_METHOD, () -> buildCountFilteredOverride(metadata),
                registry.codesFor(new OperationDescriptor(OperationKind.COUNT, false, false, false,
                    flags.securityEnabled(), flags.hasGating(), flags.immutable())),
                context, OperationKind.COUNT);
        }

        if (surfaces.aggregateEnabled()) {

            attachOrEmit(builder, AGGREGATE_FILTERED_METHOD, () -> buildAggregateFilteredOverride(metadata),
                registry.codesFor(new OperationDescriptor(OperationKind.AGGREGATE, false, true, false,
                    flags.securityEnabled(), flags.hasGating(), flags.immutable())),
                context, OperationKind.AGGREGATE);
        }
    }

    private static void emitFindAll(
        final TypeSpec.Builder builder, final WeaveContext context, final boolean filterEnabled,
        final EntityFlags flags) {

        final OperationDescriptor descriptor = new OperationDescriptor(OperationKind.FIND_ALL, false, false, false,
            flags.securityEnabled(), flags.hasGating(), flags.immutable());
        final Set<ResponseCode> codes = DefaultResponseCodeRegistry.INSTANCE.codesFor(descriptor);
        final EntityMetadata metadata = context.metadata();

        if (filterEnabled) {

            attachOrEmit(builder, FIND_ALL_FILTERED_METHOD, () -> buildFindAllFilteredOverride(metadata), codes,
                context, OperationKind.FIND_ALL);
        } else {

            attachOrEmit(builder, FIND_ALL_METHOD, () -> buildFindAllOverride(metadata), codes, context,
                OperationKind.FIND_ALL);
        }
    }

    private static
        void emitForEnabledWrites(final TypeSpec.Builder builder, final WeaveContext context, final EntityFlags flags) {

        final ResponseCodeRegistry registry = DefaultResponseCodeRegistry.INSTANCE;
        final EntityMetadata metadata = context.metadata();

        if (metadata.operations().exposesSave()) {

            attachOrEmit(builder, SAVE_METHOD, () -> WriteMethodOverrides.save(metadata),
                registry.codesFor(new OperationDescriptor(OperationKind.SAVE, false, true, false,
                    flags.securityEnabled(), flags.hasGating(), flags.immutable())),
                context, OperationKind.SAVE);
        }

        if (metadata.operations().hasUpdateById()) {

            attachOrEmit(builder, UPDATE_BY_ID_METHOD, () -> WriteMethodOverrides.updateById(metadata),
                registry.codesFor(new OperationDescriptor(OperationKind.UPDATE, true, true, flags.etag(),
                    flags.securityEnabled(), flags.hasGating(), flags.immutable())),
                context, OperationKind.UPDATE);
        }

        if (metadata.operations().hasPatchById()) {

            attachOrEmit(builder, PATCH_BY_ID_METHOD, () -> WriteMethodOverrides.patchById(metadata),
                registry.codesFor(new OperationDescriptor(OperationKind.PATCH, true, true, flags.etag(),
                    flags.securityEnabled(), flags.hasGating(), flags.immutable())),
                context, OperationKind.PATCH);
        }

        if (metadata.operations().hasDeleteById()) {

            attachOrEmit(builder, DELETE_BY_ID_METHOD, () -> WriteMethodOverrides.deleteById(metadata),
                registry.codesFor(new OperationDescriptor(OperationKind.DELETE_BY_ID, true, false, flags.etag(),
                    flags.securityEnabled(), flags.hasGating(), flags.immutable())),
                context, OperationKind.DELETE_BY_ID);
        }
    }

    private static void emitForEnabledBulk(
        final TypeSpec.Builder builder, final WeaveContext context, final EntityFlags flags,
        final Set<BulkOperation> ops, final BulkStack stack) {

        final ResponseCodeRegistry registry = DefaultResponseCodeRegistry.INSTANCE;
        final EntityMetadata metadata = context.metadata();
        final Set<BulkOperation> served = EnumSet.noneOf(BulkOperation.class);
        served.addAll(ops);

        // A reactive unfiltered delete is served by the filtered delete's handler, like the blocking one.
        if (stack == BulkStack.REACTIVE && served.contains(BulkOperation.DELETE_ALL)) {

            served.add(BulkOperation.DELETE_FILTERED);
        }

        for (final Map.Entry<BulkOperation, BulkHandlers.Handler> entry: BulkHandlers.ALL.entrySet()) {

            if (served.contains(entry.getKey())) {

                final BulkHandlers.Handler handler = entry.getValue();
                attachOrEmit(builder, handler.method(), () -> handler.override().apply(metadata, stack),
                    withKeyReuseRefusal(
                        registry.codesFor(bulkDescriptor(handler.kind(), flags, handler.validatedBody())), context),
                    context, handler.kind());
            }
        }
    }

    // The bulk replay of both stacks answers 422 when an Idempotency-Key is reused with another body; a filtered
    // write already documents its own 422.
    private static Set<ResponseCode> withKeyReuseRefusal(final Set<ResponseCode> codes, final WeaveContext context) {

        final boolean documented = codes.stream().anyMatch(code -> code.status() == UNPROCESSABLE_ENTITY);

        if (!context.apiMeta().idempotent() || documented) {

            return codes;
        }
        final Set<ResponseCode> withRefusal = new LinkedHashSet<>(codes);
        withRefusal.add(ResponseCode.problem(UNPROCESSABLE_ENTITY,
            "The Idempotency-Key was already used with a different request body"));
        return withRefusal;
    }

    private static OperationDescriptor bulkDescriptor(
        final OperationKind kind, final EntityFlags flags, final boolean hasValidatedBody) {

        return new OperationDescriptor(kind, false, hasValidatedBody, false, flags.securityEnabled(), flags.hasGating(),
            flags.immutable());
    }

    static void attachOrEmit(
        final TypeSpec.Builder builder, final String methodName, final Supplier<MethodSpec> overrideFactory,
        final Set<ResponseCode> codes, final WeaveContext context, final OperationKind kind) {

        final List<AnnotationSpec> responseHeaders = OperationHeadersAssembler
            .merge(context.annotations().deprecationHeaders(), context.apiMeta(), context.apiInfo(), kind);
        final AnnotationSpec apiResponses = ApiResponsesEmitter.build(codes, responseHeaders);
        final int existingIndex = findMethodByName(builder, methodName);
        final MethodSpec source;

        if (existingIndex >= 0) {

            source = builder.methodSpecs.get(existingIndex);
        } else {

            source = overrideFactory.get();
        }

        if (alreadyHasApiResponses(source)) {

            return;
        }
        final MethodSpec decorated = decorate(source, apiResponses, context, kind);

        if (existingIndex >= 0) {

            builder.methodSpecs.set(existingIndex, decorated);
        } else {

            builder.addMethod(decorated);
        }
    }

    private static MethodSpec decorate(
        final MethodSpec source, final AnnotationSpec apiResponses, final WeaveContext context,
        final OperationKind kind) {

        final MethodSpec.Builder methodBuilder = source.toBuilder().addAnnotation(apiResponses);
        final WeaveAnnotations annotations = context.annotations();
        final AnnotationSpec operation = annotations.operationAnnotation();

        if (operation != null) {

            methodBuilder.addAnnotation(operation);
        }

        if (kind.isWrite() && context.apiMeta().idempotent()) {

            methodBuilder.addAnnotation(IdempotencyKeyParameterEmitter.build());
            methodBuilder.addAnnotation(annotations.idempotentMarker());
        }
        final AnnotationSpec securityRequirement = annotations.securityRequirement();

        if (securityRequirement != null) {

            methodBuilder.addAnnotation(securityRequirement);
        }

        if (kind.acceptsRequestBody()) {

            final AnnotationSpec methodMapping = VersioningEmitter.methodMapping(mappingTypeFor(kind),
                VersioningEmitter.consumesFor(context.apiMeta()), VersioningEmitter.pathsFor(kind));

            if (methodMapping != null) {

                methodBuilder.addAnnotation(methodMapping);
            }
        }

        if (kind == OperationKind.PATCH) {

            methodBuilder.addAnnotation(PatchRequestBodyEmitter.build(DomainTypes.patchRequestOf(context.metadata())));
        }
        return methodBuilder.build();
    }

    @SuppressWarnings("PMD.CyclomaticComplexity")
    private static ClassName mappingTypeFor(final OperationKind kind) {

        return switch (kind) {

            case SAVE, SAVE_ALL -> SpringClassNames.POST_MAPPING;
            case UPDATE, UPDATE_ALL, UPDATE_FILTERED -> SpringClassNames.PUT_MAPPING;
            case PATCH, PATCH_ALL, PATCH_FILTERED -> SpringClassNames.PATCH_MAPPING;
            case DELETE_ALL_BY_ID -> SpringClassNames.DELETE_MAPPING;
            default -> throw new IllegalStateException("No method-mapping for non-body kind: " + kind);
        };
    }

    private static int findMethodByName(final TypeSpec.Builder builder, final String methodName) {

        for (int index = 0; index < builder.methodSpecs.size(); index++) {

            if (methodName.equals(builder.methodSpecs.get(index).name)) {

                return index;
            }
        }
        return -1;
    }

    private static boolean alreadyHasApiResponses(final MethodSpec method) {

        for (final AnnotationSpec annotation: method.annotations) {

            if (SpringOpenApiClassNames.API_RESPONSES.equals(annotation.type)) {

                return true;
            }
        }
        return false;
    }

    private static MethodSpec buildFindByIdOverride(final EntityMetadata metadata) {

        final ClassName iface = ClassName.get(MVC_READABLE, "MvcControllerFindById");
        return MethodSpec.methodBuilder(FIND_BY_ID_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(OverrideParameters.wildcardResponseEntity())
            .addParameter(OverrideParameters.idPathVariable(metadata.boxedIdType()))
            .addParameter(OverrideParameters.optionalHeaderParameter("ifNoneMatch", "IF_NONE_MATCH"))
            .addParameter(OverrideParameters.optionalHeaderParameter("ifModifiedSince", "IF_MODIFIED_SINCE"))
            .addStatement(DELEGATE_TEMPLATE, iface, FIND_BY_ID_METHOD, "id, ifNoneMatch, ifModifiedSince")
            .build();
    }

    private static MethodSpec buildFindAllOverride(final EntityMetadata metadata) {

        final ClassName iface = ClassName.get(MVC_PAGINATION, "MvcControllerFindAll");
        final ParameterSpec query = ParameterSpec
            .builder(ParameterizedTypeName.get(SpringClassNames.FIND_ALL_QUERY, DomainTypes.domainOf(metadata)),
                QUERY_PARAM, Modifier.FINAL)
            .build();
        return MethodSpec.methodBuilder(FIND_ALL_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(OverrideParameters.wildcardResponseEntity())
            .addParameter(query)
            .addStatement(DELEGATE_TEMPLATE, iface, FIND_ALL_METHOD, QUERY_PARAM)
            .build();
    }

    private static MethodSpec buildFindAllFilteredOverride(final EntityMetadata metadata) {

        final ClassName iface = ClassName.get(MVC_FILTER, "MvcControllerFindAllFiltered");
        final ParameterSpec query = ParameterSpec
            .builder(ParameterizedTypeName.get(SpringClassNames.FIND_ALL_QUERY, DomainTypes.domainOf(metadata)),
                QUERY_PARAM, Modifier.FINAL)
            .build();
        final ParameterSpec filter = ParameterSpec.builder(typedFilterRequest(metadata), FILTER_PARAM, Modifier.FINAL)
            .addAnnotation(MODEL_ATTRIBUTE)
            .build();
        return MethodSpec.methodBuilder(FIND_ALL_FILTERED_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(OverrideParameters.wildcardResponseEntity())
            .addParameter(filter)
            .addParameter(query)
            .addStatement(DELEGATE_TEMPLATE, iface, FIND_ALL_FILTERED_METHOD, "filter, query")
            .build();
    }

    private static MethodSpec buildCountFilteredOverride(final EntityMetadata metadata) {

        final ClassName iface = ClassName.get(MVC_FILTER, "MvcControllerCountFiltered");
        final ParameterSpec filter = ParameterSpec.builder(typedFilterRequest(metadata), FILTER_PARAM, Modifier.FINAL)
            .addAnnotation(MODEL_ATTRIBUTE)
            .build();
        return MethodSpec.methodBuilder(COUNT_FILTERED_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(OverrideParameters.wildcardResponseEntity())
            .addParameter(filter)
            .addStatement(DELEGATE_TEMPLATE, iface, COUNT_FILTERED_METHOD, FILTER_PARAM)
            .build();
    }

    private static MethodSpec buildAggregateFilteredOverride(final EntityMetadata metadata) {

        final ClassName iface = ClassName.get(MVC_FILTER, "MvcControllerAggregateFiltered");
        final ParameterSpec aggregate
            = ParameterSpec.builder(typedAggregateRequest(metadata), AGGREGATE_PARAM, Modifier.FINAL)
                .addAnnotation(MODEL_ATTRIBUTE)
                .build();
        final ParameterSpec filter = ParameterSpec.builder(typedFilterRequest(metadata), FILTER_PARAM, Modifier.FINAL)
            .addAnnotation(MODEL_ATTRIBUTE)
            .build();
        return MethodSpec.methodBuilder(AGGREGATE_FILTERED_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(OverrideParameters.wildcardResponseEntity())
            .addParameter(aggregate)
            .addParameter(filter)
            .addStatement(DELEGATE_TEMPLATE, iface, AGGREGATE_FILTERED_METHOD, "aggregate, filter")
            .build();
    }

    private static ClassName typedFilterRequest(final EntityMetadata metadata) {

        return ClassName.get(metadata.packageName(), metadata.entitySimpleName() + FILTER_REQUEST_SUFFIX);
    }

    private static ClassName typedAggregateRequest(final EntityMetadata metadata) {

        return ClassName.get(metadata.packageName(), metadata.entitySimpleName() + AGGREGATE_REQUEST_SUFFIX);
    }

    /**
     * Bundles the per-controller flags the weave needs to build
     * per-operation {@link OperationDescriptor}s. Mirrors the flags
     * {@code ControllerClassGenerator} already computes for its own
     * superinterface and accessor wiring.
     *
     * @param  filterEnabled    whether {@code findAll} uses the
     *                          filtered variant.
     * @param  countEnabled     whether the count surface is enabled.
     * @param  aggregateEnabled whether the aggregate surface is
     *                          enabled.
     * @author                  Malcolm Rozé
     * @since                   0.9.0
     */
    public record ReadSurfaceFlags(boolean filterEnabled, boolean countEnabled, boolean aggregateEnabled) {

    }

    /**
     * Internal carrier that bundles the per-entity boolean triggers
     * shared across the read and write emission helpers, keeping
     * those helpers within the framework's 7-parameter cap.
     *
     * @param securityEnabled {@code true} when {@code @Secured} is
     *                        enabled on the entity.
     * @param hasGating       {@code true} when the entity carries
     *                        any role / SpEL / restricted-field
     *                        gating (driving {@code 403 Forbidden}).
     * @param etag            {@code true} when the entity has
     *                        {@code @Version} or
     *                        {@code @LastModifiedDate} (driving
     *                        {@code 412 Precondition Failed}).
     * @param immutable       {@code true} when the entity is
     *                        {@code @Persistence(immutable=true)}.
     */
    record EntityFlags(boolean securityEnabled, boolean hasGating, boolean etag, boolean immutable) {

    }

    /**
     * The per-controller weave context together with the entity flags every response matrix is computed from.
     *
     * @param context the weave context.
     * @param flags   the entity flags.
     */
    record PreparedWeave(WeaveContext context, EntityFlags flags) {

    }

    /**
     * Per-controller weave context — the entity metadata plus the
     * resolved {@link ApiMetaConfig} + {@link ApiInfoConfig} plus a
     * {@link WeaveAnnotations} bundle of pre-built per-method
     * annotation specs.
     *
     * @param metadata    the entity metadata.
     * @param apiMeta     the resolved API metadata.
     * @param apiInfo     the resolved application-wide API information.
     * @param annotations the precomputed per-method annotation bundle.
     */
    record WeaveContext(
        EntityMetadata metadata, ApiMetaConfig apiMeta, ApiInfoConfig apiInfo, WeaveAnnotations annotations) {

    }

    /**
     * Bundle of pre-built per-method OpenAPI annotation specs the
     * weave applies in {@link #decorate}. Kept off the parent
     * {@link WeaveContext} so the parent stays under the framework's
     * 7-component cap as it grows.
     *
     * @param deprecationHeaders  precomputed {@code @Header}
     *                            annotations to stamp on every
     *                            {@code @ApiResponse}.
     * @param operationAnnotation the {@code @Operation} annotation
     *                            to attach, or {@code null} when no
     *                            override applies.
     * @param securityRequirement the {@code @SecurityRequirement}
     *                            annotation to attach when the
     *                            entity is secured AND the
     *                            application declared an
     *                            {@code @ApiSecurity} scheme; or
     *                            {@code null} when either condition
     *                            is unmet.
     * @param idempotentMarker    the runtime {@code @Idempotent} marker of the stack, stamped on the writes of an
     *                            idempotent entity.
     */
    record WeaveAnnotations(
        List<AnnotationSpec> deprecationHeaders, @Nullable AnnotationSpec operationAnnotation,
        @Nullable AnnotationSpec securityRequirement, AnnotationSpec idempotentMarker) {

    }
}

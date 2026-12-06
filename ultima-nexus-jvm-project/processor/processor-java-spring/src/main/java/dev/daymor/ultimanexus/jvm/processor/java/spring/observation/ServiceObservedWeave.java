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

package dev.daymor.ultimanexus.jvm.processor.java.spring.observation;

import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;
import dev.daymor.ultimanexus.jvm.processor.common.observability.ObservedConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.JdkClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.OwnedRowClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.WriteSeam;

/**
 * Codegen helper that emits thin delegating overrides of every
 * generated service operation when the entity carries
 * {@code @Observed}.
 *
 * <p>
 * The framework observation aspect matches with an
 * {@code @within(@Observed)} pointcut, which keys off each
 * executing method's <strong>declaring type</strong>. Every CRUD,
 * filtered, and bulk operation a generated service exposes is a
 * {@code default} method declared on a framework {@code Service*}
 * interface, none of which carries {@code @Observed}; the pointcut
 * therefore never matches them on its own. Re-declaring each
 * operation as an override on the generated (annotated) class moves
 * the declaring type onto the {@code @Observed} class so the
 * pointcut matches and the operation is observed:
 * </p>
 *
 * <pre>{@code
 *
 * @Override
 * public CompanyEntity save(final CompanyEntity model) {
 *
 *     return ServiceSave.super.save(model);
 * }
 * }</pre>
 *
 * <p>
 * Each override delegates straight to the super-interface default,
 * preserving the framework behaviour while giving the aspect a
 * concrete join point declared on the annotated class. The weave
 * covers the full surface gated by the entity's
 * {@link CrudOperationSet} and {@link BulkConfig}: reads
 * ({@code findById}, {@code existsById}, {@code findAll}, the
 * filtered {@code findAll}, {@code count}, {@code aggregate}),
 * writes ({@code save}, {@code updateById}, {@code applyPatchById},
 * {@code deleteById}), and the bulk / filtered-write operations
 * ({@code saveAll}, {@code updateAll}, {@code patchAll},
 * {@code deleteAllById}, {@code updateAllFiltered},
 * {@code patchAllFiltered}, {@code deleteAllFiltered}).
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Internal
public final class ServiceObservedWeave {

    /** Delegation statement template for value-returning overrides. */
    private static final String RETURN_TEMPLATE = "return $T.super.$N($L)";

    /** Delegation statement template for void overrides. */
    private static final String VOID_TEMPLATE = "$T.super.$N($L)";

    /** The {@code id} parameter name. */
    private static final String ID_PARAM = "id";

    /** The {@code model} parameter name. */
    private static final String MODEL_PARAM = "model";

    /** The {@code query} parameter name. */
    private static final String QUERY_PARAM = "query";

    /** The {@code filter} parameter name. */
    private static final String FILTER_PARAM = "filter";

    /** The {@code request} parameter name. */
    private static final String REQUEST_PARAM = "request";

    /** The {@code limits} parameter name. */
    private static final String LIMITS_PARAM = "limits";

    /** The {@code findById} method name. */
    private static final String FIND_BY_ID = "findById";

    /** The {@code existsById} method name. */
    private static final String EXISTS_BY_ID = "existsById";

    /** The {@code save} method name. */
    private static final String SAVE = "save";

    /** The {@code findAll} method name. */
    private static final String FIND_ALL = "findAll";

    /** The {@code count} method name. */
    private static final String COUNT = "count";

    /** The {@code aggregate} method name. */
    private static final String AGGREGATE = "aggregate";

    /** The {@code updateById} method name. */
    private static final String UPDATE_BY_ID = "updateById";

    /** The {@code applyPatchById} method name. */
    private static final String APPLY_PATCH_BY_ID = "applyPatchById";

    /** The {@code deleteById} method name. */
    private static final String DELETE_BY_ID = "deleteById";

    /** The {@code patch} parameter name. */
    private static final String PATCH_PARAM = "patch";

    /** The {@code saveAll} method name. */
    private static final String SAVE_ALL = "saveAll";

    /** The {@code updateAll} method name. */
    private static final String UPDATE_ALL = "updateAll";

    /** The {@code patchAll} method name. */
    private static final String PATCH_ALL = "patchAll";

    /** The {@code deleteAllById} method name. */
    private static final String DELETE_ALL_BY_ID = "deleteAllById";

    /** The {@code updateAllFiltered} method name. */
    private static final String UPDATE_ALL_FILTERED = "updateAllFiltered";

    /** The {@code patchAllFiltered} method name. */
    private static final String PATCH_ALL_FILTERED = "patchAllFiltered";

    /** The {@code deleteAllFiltered} method name. */
    private static final String DELETE_ALL_FILTERED = "deleteAllFiltered";

    private ServiceObservedWeave() {

        // Not instantiable
    }

    /**
     * Emits the delegating overrides on the generated service builder
     * when the entity carries {@code @Observed}. A no-op otherwise.
     *
     * <p>
     * Skips any method already overridden by an earlier weave (such
     * as {@code ServiceCacheWeave}) — Micrometer's
     * {@code @target}-based aspect intercepts every public method on
     * the proxy, so a single override per method covers every
     * stacked interceptor without duplication.
     * </p>
     *
     * @param builder           the service class builder.
     * @param metadata          the entity metadata.
     * @param ops               the resolved CRUD operation set.
     * @param surfaces          the resolved read-surface flags
     *                          (filter / count / aggregate).
     * @param bulkConfig        the resolved bulk configuration.
     * @param alreadyOverridden method names already emitted as
     *                          overrides by an earlier weave;
     *                          must not be {@code null} (pass
     *                          {@link java.util.Collections#emptySet()}
     *                          when no earlier weave ran).
     */
    public static void addObservedOverridesIfNeeded(
        final TypeSpec.Builder builder, final EntityMetadata metadata, final CrudOperationSet ops,
        final ReadSurfaceFlags surfaces, final BulkConfig bulkConfig, final Set<String> alreadyOverridden) {

        if (!metadata.dtoContext().observedConfig().enabled()) {

            return;
        }
        final Context context = new Context(metadata, alreadyOverridden);
        addReadOverrides(builder, ops, context, surfaces.filterEnabled(), surfaces.countEnabled(),
            surfaces.aggregateEnabled());
        addWriteOverrides(builder, ops, context);
        addBulkOverrides(builder, context, bulkConfig);
    }

    private static void addReadOverrides(
        final TypeSpec.Builder builder, final CrudOperationSet ops, final Context context, final boolean filterEnabled,
        final boolean countEnabled, final boolean aggregateEnabled) {

        if (context.weaves(ops.hasFindById(), FIND_BY_ID)) {

            builder.addMethod(
                value(FIND_BY_ID, context.domain, SpringClassNames.SERVICE_FIND_BY_ID, context.idParam(), ID_PARAM));
        }

        if (context.weaves(ops.hasExistsById(), EXISTS_BY_ID)) {

            builder.addMethod(value(EXISTS_BY_ID, TypeName.BOOLEAN, SpringClassNames.SERVICE_EXISTS_BY_ID,
                context.idParam(), ID_PARAM));
        }

        if (context.weaves(ops.hasFindAll(), FIND_ALL)) {

            addFindAllOverride(builder, context, filterEnabled);
        }

        if (context.weaves(countEnabled, COUNT)) {

            builder.addMethod(value(COUNT, TypeName.LONG, SpringClassNames.SERVICE_COUNT_FILTERED,
                context.filterParam(), FILTER_PARAM));
        }

        if (context.weaves(aggregateEnabled, AGGREGATE)) {

            addAggregateOverride(builder, context);
        }
    }

    private static
        void addFindAllOverride(final TypeSpec.Builder builder, final Context context, final boolean filterEnabled) {

        final ParameterizedTypeName page = ParameterizedTypeName.get(SpringClassNames.FRAMEWORK_PAGE, context.domain);
        final ParameterSpec query
            = ParameterSpec
                .builder(ParameterizedTypeName.get(SpringClassNames.FIND_ALL_QUERY, context.domain), QUERY_PARAM,
                    Modifier.FINAL)
                .build();

        if (filterEnabled) {

            builder.addMethod(MethodSpec.methodBuilder(FIND_ALL)
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(page)
                .addParameter(context.filterParam())
                .addParameter(query)
                .addStatement(RETURN_TEMPLATE, SpringClassNames.SERVICE_FIND_ALL_FILTERED, FIND_ALL, "filter, query")
                .build());
        } else {

            builder.addMethod(MethodSpec.methodBuilder(FIND_ALL)
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(page)
                .addParameter(query)
                .addStatement(RETURN_TEMPLATE, SpringClassNames.SERVICE_FIND_ALL, FIND_ALL, QUERY_PARAM)
                .build());
        }
    }

    private static void addAggregateOverride(final TypeSpec.Builder builder, final Context context) {

        final ParameterizedTypeName mapType
            = ParameterizedTypeName.get(ClassName.get(Map.class), ClassName.get(String.class), TypeName.OBJECT);
        final ParameterizedTypeName returnType = ParameterizedTypeName.get(ClassName.get(List.class), mapType);
        final ParameterSpec aggregate
            = ParameterSpec.builder(SpringClassNames.AGGREGATE_REQUEST, AGGREGATE, Modifier.FINAL).build();
        builder.addMethod(MethodSpec.methodBuilder(AGGREGATE)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(returnType)
            .addParameter(aggregate)
            .addParameter(context.filterParam())
            .addStatement(RETURN_TEMPLATE, SpringClassNames.SERVICE_AGGREGATE_FILTERED, AGGREGATE,
                AGGREGATE + ", filter")
            .build());
    }

    private static
        void addWriteOverrides(final TypeSpec.Builder builder, final CrudOperationSet ops, final Context context) {

        if (context.weaves(ops.hasSave(), SAVE)) {

            builder.addMethod(value(SAVE, context.domain, context.service(SpringClassNames.SERVICE_SAVE),
                context.modelParam(), MODEL_PARAM));
        }

        if (context.weaves(ops.hasSave(), WriteSeam.SAVE)) {

            builder.addMethod(value(WriteSeam.SAVE, WriteSeam.versionedResultOf(context.domain),
                context.service(SpringClassNames.SERVICE_SAVE), context.modelParam(), MODEL_PARAM));
        }

        if (context.weaves(ops.hasUpdateById(), UPDATE_BY_ID)) {

            builder.addMethod(MethodSpec.methodBuilder(UPDATE_BY_ID)
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(context.domain)
                .addParameter(context.idParam())
                .addParameter(context.modelParam())
                .addStatement(RETURN_TEMPLATE, context.service(SpringClassNames.SERVICE_UPDATE_BY_ID), UPDATE_BY_ID,
                    "id, model")
                .build());
        }

        if (context.weaves(ops.hasUpdateById(), WriteSeam.UPDATE_BY_ID)) {

            builder.addMethod(MethodSpec.methodBuilder(WriteSeam.UPDATE_BY_ID)
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(WriteSeam.versionedResultOf(context.domain))
                .addParameter(context.idParam())
                .addParameter(context.modelParam())
                .addParameter(preconditionParam())
                .addStatement(RETURN_TEMPLATE, context.service(SpringClassNames.SERVICE_UPDATE_BY_ID),
                    WriteSeam.UPDATE_BY_ID, "id, model, precondition")
                .build());
        }

        if (context.weaves(ops.hasPatchById(), APPLY_PATCH_BY_ID)) {

            addPatchByIdOverride(builder, context);
        }

        if (context.weaves(ops.hasDeleteById(), DELETE_BY_ID)) {

            builder.addMethod(MethodSpec.methodBuilder(DELETE_BY_ID)
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .addParameter(context.idParam())
                .addStatement(VOID_TEMPLATE, SpringClassNames.SERVICE_DELETE_BY_ID, DELETE_BY_ID, ID_PARAM)
                .build());
        }
    }

    private static void addPatchByIdOverride(final TypeSpec.Builder builder, final Context context) {

        final ParameterSpec patch = ParameterSpec.builder(SpringClassNames.PATCH, PATCH_PARAM, Modifier.FINAL).build();
        final ParameterSpec applier
            = ParameterSpec
                .builder(ParameterizedTypeName.get(SpringClassNames.PATCH_APPLIER, context.domain), "applier",
                    Modifier.FINAL)
                .build();
        final ParameterSpec precondition = preconditionParam();
        builder.addMethod(MethodSpec.methodBuilder(APPLY_PATCH_BY_ID)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(context.domain)
            .addParameter(context.idParam())
            .addParameter(patch)
            .addParameter(applier)
            .addParameter(precondition)
            .addStatement(RETURN_TEMPLATE, context.service(SpringClassNames.SERVICE_PATCH_BY_ID), APPLY_PATCH_BY_ID,
                "id, patch, applier, precondition")
            .build());
    }

    private static
        void addBulkOverrides(final TypeSpec.Builder builder, final Context context, final BulkConfig bulkConfig) {

        final ParameterizedTypeName resultOfDomain
            = ParameterizedTypeName.get(SpringClassNames.BULK_RESULT, context.domain);
        final ParameterizedTypeName resultOfId
            = ParameterizedTypeName.get(SpringClassNames.BULK_RESULT, context.boxedId);

        if (context.weaves(bulkConfig.operations().contains(BulkOperation.SAVE_ALL), SAVE_ALL)) {

            builder.addMethod(envelope(SAVE_ALL, resultOfDomain, context.service(SpringClassNames.SERVICE_SAVE_ALL),
                context.bulkRequestOf(context.domain)));
        }

        if (context.weaves(bulkConfig.operations().contains(BulkOperation.UPDATE_ALL), UPDATE_ALL)) {

            builder.addMethod(envelope(UPDATE_ALL, resultOfDomain, context.service(SpringClassNames.SERVICE_UPDATE_ALL),
                context.bulkRequestOf(context.domain)));
        }

        if (context.weaves(bulkConfig.operations().contains(BulkOperation.DELETE_ALL_BY_ID), DELETE_ALL_BY_ID)) {

            builder.addMethod(MethodSpec.methodBuilder(DELETE_ALL_BY_ID)
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(resultOfId)
                .addParameter(context.idsParam())
                .addParameter(context.limitsParam())
                .addStatement(RETURN_TEMPLATE, context.service(SpringClassNames.SERVICE_DELETE_ALL_BY_ID),
                    DELETE_ALL_BY_ID, "ids, limits")
                .build());
        }

        if (context.weaves(bulkConfig.operations().contains(BulkOperation.PATCH_ALL), PATCH_ALL)) {

            addPatchAllOverride(builder, context, resultOfDomain);
        }
        addFilteredWriteOverrides(builder, context, bulkConfig, resultOfDomain, resultOfId);
    }

    private static void addPatchAllOverride(
        final TypeSpec.Builder builder, final Context context, final ParameterizedTypeName resultOfDomain) {

        final ParameterSpec request
            = ParameterSpec
                .builder(ParameterizedTypeName.get(SpringClassNames.BULK_REQUEST, SpringClassNames.PATCH),
                    REQUEST_PARAM, Modifier.FINAL)
                .build();
        final ParameterSpec targetIds = ParameterSpec
            .builder(ParameterizedTypeName.get(ClassName.get(List.class), context.boxedId), "targetIds", Modifier.FINAL)
            .build();
        builder.addMethod(MethodSpec.methodBuilder(PATCH_ALL)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(resultOfDomain)
            .addParameter(request)
            .addParameter(targetIds)
            .addParameter(context.limitsParam())
            .addStatement(RETURN_TEMPLATE, context.service(SpringClassNames.SERVICE_PATCH_ALL), PATCH_ALL,
                "request, targetIds, limits")
            .build());
    }

    private static void addFilteredWriteOverrides(
        final TypeSpec.Builder builder, final Context context, final BulkConfig bulkConfig,
        final ParameterizedTypeName resultOfDomain, final ParameterizedTypeName resultOfId) {

        if (context.weaves(bulkConfig.operations().contains(BulkOperation.UPDATE_FILTERED), UPDATE_ALL_FILTERED)) {

            builder.addMethod(MethodSpec.methodBuilder(UPDATE_ALL_FILTERED)
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(resultOfDomain)
                .addParameter(ParameterSpec.builder(context.domain, "template", Modifier.FINAL).build())
                .addParameter(context.filterParam())
                .addParameter(context.limitsParam())
                .addStatement(RETURN_TEMPLATE, SpringClassNames.SERVICE_UPDATE_FILTERED, UPDATE_ALL_FILTERED,
                    "template, filter, limits")
                .build());
        }

        if (context.weaves(bulkConfig.operations().contains(BulkOperation.PATCH_FILTERED), PATCH_ALL_FILTERED)) {

            builder.addMethod(MethodSpec.methodBuilder(PATCH_ALL_FILTERED)
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(resultOfDomain)
                .addParameter(ParameterSpec.builder(SpringClassNames.PATCH, PATCH_PARAM, Modifier.FINAL).build())
                .addParameter(context.filterParam())
                .addParameter(context.limitsParam())
                .addStatement(RETURN_TEMPLATE, SpringClassNames.SERVICE_PATCH_FILTERED, PATCH_ALL_FILTERED,
                    "patch, filter, limits")
                .build());
        }

        if (context.weaves(bulkConfig.operations().contains(BulkOperation.DELETE_FILTERED), DELETE_ALL_FILTERED)) {

            builder.addMethod(MethodSpec.methodBuilder(DELETE_ALL_FILTERED)
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(resultOfId)
                .addParameter(context.filterParam())
                .addParameter(context.limitsParam())
                .addStatement(RETURN_TEMPLATE, SpringClassNames.SERVICE_DELETE_FILTERED, DELETE_ALL_FILTERED,
                    "filter, limits")
                .build());
        }
    }

    private static ParameterSpec preconditionParam() {

        return ParameterSpec
            .builder(ParameterizedTypeName.get(JdkClassNames.PREDICATE, SpringClassNames.VERSION_SNAPSHOT),
                "precondition", Modifier.FINAL)
            .build();
    }

    private static MethodSpec value(
        final String method, final TypeName returnType, final ClassName iface, final ParameterSpec param,
        final String args) {

        return MethodSpec.methodBuilder(method)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(returnType)
            .addParameter(param)
            .addStatement(RETURN_TEMPLATE, iface, method, args)
            .build();
    }

    private static MethodSpec envelope(
        final String method, final ParameterizedTypeName returnType, final ClassName iface,
        final ParameterizedTypeName requestType) {

        return MethodSpec.methodBuilder(method)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(returnType)
            .addParameter(ParameterSpec.builder(requestType, REQUEST_PARAM, Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(SpringClassNames.BULK_LIMITS, LIMITS_PARAM, Modifier.FINAL).build())
            .addStatement(RETURN_TEMPLATE, iface, method, "request, limits")
            .build();
    }

    /** Reusable per-entity type names and parameter factories. */
    private static final class Context {

        /** The domain entity type. */
        private final ClassName domain;

        /** The boxed id type. */
        private final TypeName boxedId;

        /** The resolved per-entity observability configuration. */
        private final ObservedConfig observed;

        /** Method names already overridden by an earlier weave. */
        private final Set<String> alreadyOverridden;

        /** The entity metadata, which decides the service interfaces a delegation names. */
        private final EntityMetadata metadata;

        Context(final EntityMetadata metadata, final Set<String> alreadyOverridden) {

            this.metadata = metadata;
            this.domain = DomainTypes.domainOf(metadata);
            this.boxedId = metadata.boxedIdType();
            this.observed = metadata.dtoContext().observedConfig();
            this.alreadyOverridden = alreadyOverridden;
        }

        private ClassName service(final ClassName plain) {

            return OwnedRowClassNames.serviceOf(metadata, plain);
        }

        private boolean weaves(final boolean operationEnabled, final String methodName) {

            return operationEnabled && observed.observes(methodName) && !alreadyOverridden.contains(methodName);
        }

        private ParameterSpec idParam() {

            return ParameterSpec.builder(boxedId, ID_PARAM, Modifier.FINAL).build();
        }

        private ParameterSpec modelParam() {

            return ParameterSpec.builder(domain, MODEL_PARAM, Modifier.FINAL).build();
        }

        private ParameterSpec filterParam() {

            return ParameterSpec.builder(SpringClassNames.FILTER_REQUEST, FILTER_PARAM, Modifier.FINAL).build();
        }

        private ParameterSpec limitsParam() {

            return ParameterSpec.builder(SpringClassNames.BULK_LIMITS, LIMITS_PARAM, Modifier.FINAL).build();
        }

        private ParameterSpec idsParam() {

            return ParameterSpec
                .builder(ParameterizedTypeName.get(ClassName.get(List.class), boxedId), "ids", Modifier.FINAL)
                .build();
        }

        private ParameterizedTypeName bulkRequestOf(final ClassName element) {

            return ParameterizedTypeName.get(SpringClassNames.BULK_REQUEST, element);
        }
    }

    /**
     * Bundles the three independent read-surface toggles
     * ({@code filterEnabled} / {@code countEnabled} /
     * {@code aggregateEnabled}) into a single carrier so the public
     * weave entry point stays under the framework's 7-parameter cap.
     *
     * @param  filterEnabled    whether the filtered read surface is
     *                          enabled.
     * @param  countEnabled     whether the count surface is enabled.
     * @param  aggregateEnabled whether the aggregate surface is
     *                          enabled.
     * @author                  Malcolm Rozé
     * @since                   0.9.0
     */
    public record ReadSurfaceFlags(boolean filterEnabled, boolean countEnabled, boolean aggregateEnabled) {

        // Record canonical constructor — primitives need no validation.
    }
}

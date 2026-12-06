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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.async.AsyncConfig;

/**
 * Codegen helper that emits {@code 202 Accepted} overrides on a generated
 * controller for the bulk and filtered-write operations an entity selects
 * through {@code @Async}.
 *
 * <p>
 * A bulk operation does more request-thread work than a single-row write —
 * it resolves the {@code Prefer:} header and the bulk query parameters into
 * the effective limits, and the patch variants parse the document(s) and
 * convert the per-item identifiers. All of that reads only the bound request
 * parameters, so it stays on the request thread; only the persist runs off
 * it. Each override therefore resolves the request first, then wraps the
 * request-context-free {@code *ModelsFrom} adapter call in
 * {@code asyncOperationResponder.poll(...)} (or {@code fireAndForget}),
 * returning {@code 202 Accepted} immediately with the shaped
 * {@code BulkResponseBody} as the eventual job result.
 * </p>
 *
 * <p>
 * The override reproduces each handler's exact parameter binding (shared with
 * {@link BulkOverrideParameters}) so the OpenAPI weave — which runs afterwards
 * and decorates handlers in place — attaches its {@code @ApiResponses} to this
 * override rather than emitting a duplicate. The HATEOAS and per-method
 * security weaves never override bulk handlers, so no claim hand-off is needed
 * for them.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    BulkOverrideClaims
 * @see    BulkOverrideParameters
 * @since  0.9.0
 */
final class AsyncBulkControllerWeave {

    /** The injected async-responder field name (matches the controller collaborator). */
    private static final String RESPONDER_FIELD = "asyncOperationResponder";

    /** Method name on the save-all override. */
    private static final String SAVE_ALL = "saveAll";

    /** Method name on the update-all override. */
    private static final String UPDATE_ALL = "updateAll";

    /** Method name on the patch-all override. */
    private static final String PATCH_ALL = "patchAll";

    /** Method name on the delete-all-by-id override. */
    private static final String DELETE_ALL_BY_ID = "deleteAllById";

    /** Method name on the update-filtered override. */
    private static final String UPDATE_ALL_FILTERED = "updateAllFiltered";

    /** Method name on the patch-filtered override. */
    private static final String PATCH_ALL_FILTERED = "patchAllFiltered";

    /** Method name on the delete-filtered override. */
    private static final String DELETE_ALL_FILTERED = "deleteAllFiltered";

    /** {@code BulkRequestContext} type emitted into the {@code resolveRequest} local. */
    private static final ClassName BULK_REQUEST_CONTEXT
        = SpringClassNames.BULK_QUERY_PARAMS.peerClass("BulkRequestContext");

    /** Shared {@code context.limits(),} argument segment closing each poll-delegation's limits argument. */
    private static final String LIMITS_ARG = " context.limits(),";

    /** Shared tail of the poll-delegation statement closing the {@code returnRepresentation()} argument. */
    private static final String RETURN_REPRESENTATION_TAIL = " context.preferences().returnRepresentation()))";

    /** Shared {@code filter.toFilterRequest()} argument used by the filtered resolve and the filtered persist. */
    private static final String FILTER_REQUEST_ARG = "filter.toFilterRequest()";

    /** Statement template resolving the request context for a filtered-write override. */
    private static final String RESOLVE_FILTERED_CONTEXT
        = "final $T context = resolveRequest($T.$L, preferHeaders, queryParams, " + FILTER_REQUEST_ARG + ")";

    private AsyncBulkControllerWeave() {

        // Not instantiable
    }

    /**
     * Emits the {@code 202 Accepted} overrides for every bulk and
     * filtered-write operation the entity makes asynchronous.
     *
     * @param builder  the controller builder.
     * @param metadata the entity metadata.
     * @param async    the resolved async config.
     * @param claims   the bulk handlers this weave overrides.
     */
    static void addAsyncOverrides(
        final TypeSpec.Builder builder, final EntityMetadata metadata, final AsyncConfig async,
        final BulkOverrideClaims claims) {

        if (!claims.any()) {

            return;
        }
        final TypeName boxedId = metadata.boxedIdType();
        final String call = AsyncResponderCall.of(async.mode());

        if (claims.saveAll()) {

            builder.addMethod(buildEnvelopeOverride(SAVE_ALL, "getInputAdapterSaveAll", "saveAllModelsFrom",
                DomainTypes.requestOf(metadata), RequestBodyValidation.createAnnotationFor(metadata), "SAVE_ALL",
                call));
        }

        if (claims.updateAll()) {

            builder.addMethod(buildEnvelopeOverride(UPDATE_ALL, "getInputAdapterUpdateAll", "updateAllModelsFrom",
                DomainTypes.requestOf(metadata), RequestBodyValidation.annotationFor(metadata), "UPDATE_ALL", call));
        }

        if (claims.patchAll()) {

            builder.addMethod(buildPatchAllOverride(boxedId, call));
        }

        if (claims.deleteAllById()) {

            builder.addMethod(buildDeleteAllByIdOverride(boxedId, call));
        }

        if (claims.updateFiltered()) {

            builder.addMethod(buildUpdateFilteredOverride(metadata, call));
        }

        if (claims.patchFiltered()) {

            builder.addMethod(buildPatchFilteredOverride(metadata, call));
        }

        if (claims.deleteFiltered()) {

            builder.addMethod(buildDeleteFilteredOverride(metadata, call));
        }
    }

    private static MethodSpec buildEnvelopeOverride(
        final String method, final String adapterGetter, final String seam, final TypeName envelopeItemType,
        final AnnotationSpec validation, final String operation, final String call) {

        return MethodSpec.methodBuilder(method)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(BulkOverrideParameters.wildcardResponseEntity())
            .addParameter(BulkOverrideParameters.envelopeBodyParameter(envelopeItemType, validation))
            .addParameter(BulkOverrideParameters.preferHeaderParameter())
            .addParameter(BulkOverrideParameters.bulkQueryParamsParameter())
            .addStatement("final $T context = resolveRequest($T.$L, preferHeaders, queryParams)", BULK_REQUEST_CONTEXT,
                SpringClassNames.BULK_OPERATION, operation)
            .addStatement("final $T effectiveRequest = request.withEffectiveStrictHandling("
                + "context.preferences().strictHandling())", BulkOverrideParameters.bulkRequestOf(envelopeItemType))
            .addStatement("return $N.$N(() -> $N().$N(effectiveRequest," + LIMITS_ARG + RETURN_REPRESENTATION_TAIL,
                RESPONDER_FIELD, call, adapterGetter, seam)
            .build();
    }

    private static MethodSpec buildPatchAllOverride(final TypeName boxedId, final String call) {

        return MethodSpec.methodBuilder(PATCH_ALL)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(BulkOverrideParameters.wildcardResponseEntity())
            .addParameter(BulkOverrideParameters.byteArrayBodyParameter())
            .addParameter(BulkOverrideParameters.optionalContentTypeHeader())
            .addParameter(BulkOverrideParameters.preferHeaderParameter())
            .addParameter(BulkOverrideParameters.bulkQueryParamsParameter())
            .addStatement("final $T prepared = preparePatchAll(body, contentType, preferHeaders, queryParams)",
                BulkOverrideParameters.patchAllPreparationOf(boxedId))
            .addStatement("return $N.$N(() -> getInputAdapterPatchAll().patchAllModelsFrom(prepared.request(),"
                + " prepared.targetIds(), prepared.context().limits(),"
                + " prepared.context().preferences().returnRepresentation()))", RESPONDER_FIELD, call)
            .build();
    }

    private static String pollFiltered(final String adapterGetter, final String seam, final String leadingArgs) {

        return "return $N.$N(() -> "
            + adapterGetter
            + "()."
            + seam
            + "("
            + leadingArgs
            + LIMITS_ARG
            + RETURN_REPRESENTATION_TAIL;
    }

    private static MethodSpec buildDeleteAllByIdOverride(final TypeName boxedId, final String call) {

        return MethodSpec.methodBuilder(DELETE_ALL_BY_ID)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(BulkOverrideParameters.wildcardResponseEntity())
            .addParameter(BulkOverrideParameters.envelopeBodyParameter(boxedId))
            .addParameter(BulkOverrideParameters.preferHeaderParameter())
            .addParameter(BulkOverrideParameters.bulkQueryParamsParameter())
            .addStatement("final $T context = resolveRequest($T.DELETE_ALL_BY_ID, preferHeaders, queryParams)",
                BULK_REQUEST_CONTEXT, SpringClassNames.BULK_OPERATION)
            .addStatement("return $N.$N(() -> getInputAdapterDeleteAllById().deleteAllByIdModelsFrom(request.items(),"
                + LIMITS_ARG
                + RETURN_REPRESENTATION_TAIL, RESPONDER_FIELD, call)
            .build();
    }

    private static MethodSpec buildUpdateFilteredOverride(final EntityMetadata metadata, final String call) {

        return MethodSpec.methodBuilder(UPDATE_ALL_FILTERED)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(BulkOverrideParameters.wildcardResponseEntity())
            .addParameter(BulkOverrideParameters.typedFilterModelAttribute(metadata))
            .addParameter(BulkOverrideParameters.templateBodyParameter(metadata))
            .addParameter(BulkOverrideParameters.preferHeaderParameter())
            .addParameter(BulkOverrideParameters.bulkQueryParamsParameter())
            .addStatement(RESOLVE_FILTERED_CONTEXT, BULK_REQUEST_CONTEXT, SpringClassNames.BULK_OPERATION,
                "UPDATE_FILTERED")
            .addStatement(pollFiltered("getInputAdapterUpdateFiltered", "updateModelsFilteredFrom",
                "template, " + FILTER_REQUEST_ARG + ","), RESPONDER_FIELD, call)
            .build();
    }

    private static MethodSpec buildPatchFilteredOverride(final EntityMetadata metadata, final String call) {

        return MethodSpec.methodBuilder(PATCH_ALL_FILTERED)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(BulkOverrideParameters.wildcardResponseEntity())
            .addParameter(BulkOverrideParameters.typedFilterModelAttribute(metadata))
            .addParameter(BulkOverrideParameters.byteArrayBodyParameter())
            .addParameter(BulkOverrideParameters.optionalContentTypeHeader())
            .addParameter(BulkOverrideParameters.preferHeaderParameter())
            .addParameter(BulkOverrideParameters.bulkQueryParamsParameter())
            .addStatement(RESOLVE_FILTERED_CONTEXT, BULK_REQUEST_CONTEXT, SpringClassNames.BULK_OPERATION,
                "PATCH_FILTERED")
            .addStatement("final $T shared = getPatchPayloadParser().parse(contentType, body, getAllowedStrategies(),"
                + " getMergeDtoPatchParser())", SpringClassNames.PATCH)
            .addStatement(pollFiltered("getInputAdapterPatchFiltered", "patchModelsFilteredFrom",
                "shared, " + FILTER_REQUEST_ARG + ","), RESPONDER_FIELD, call)
            .build();
    }

    private static MethodSpec buildDeleteFilteredOverride(final EntityMetadata metadata, final String call) {

        return MethodSpec.methodBuilder(DELETE_ALL_FILTERED)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(BulkOverrideParameters.wildcardResponseEntity())
            .addParameter(BulkOverrideParameters.typedFilterModelAttribute(metadata))
            .addParameter(BulkOverrideParameters.preferHeaderParameter())
            .addParameter(BulkOverrideParameters.bulkQueryParamsParameter())
            .addStatement(RESOLVE_FILTERED_CONTEXT, BULK_REQUEST_CONTEXT, SpringClassNames.BULK_OPERATION,
                "DELETE_FILTERED")
            .addStatement(
                pollFiltered("getInputAdapterDeleteFiltered", "deleteModelsFilteredFrom", FILTER_REQUEST_ARG + ","),
                RESPONDER_FIELD, call)
            .build();
    }
}

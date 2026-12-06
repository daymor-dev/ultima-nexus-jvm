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

import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.async.AsyncConfig;

/**
 * Codegen helper that emits {@code 202 Accepted} overrides on a generated
 * controller for the single-entity write operations an entity selects
 * through {@code @Async}.
 *
 * <p>
 * Making a write operation asynchronous means overriding its inherited
 * handler so the framework's super-interface default runs off the request
 * thread: the override wraps the delegation in
 * {@code asyncOperationResponder.poll(() -> Mvc*.super.op(args))} (or
 * {@code fireAndForget}), returning {@code 202 Accepted} immediately while
 * the work is dispatched on the managed virtual-thread executor. The
 * override reproduces the handler's parameter binding exactly (shared with
 * {@link WriteOverrideParameters}) and carries the operation's
 * {@code @PreAuthorize} when security is configured, so authorization still
 * runs before dispatch.
 * </p>
 *
 * <p>
 * An async operation is not a synchronous hypermedia resource — the
 * {@code 202 Accepted} carries no entity body — so an async-selected
 * operation is emitted here <strong>instead of</strong> the HATEOAS or
 * per-method security override for that operation. The HATEOAS and security
 * weaves consult the {@link WriteOverrideClaims} this weave returns to skip
 * what it already claimed, so each handler is overridden exactly once.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    AsyncConfig
 * @see    WriteOverrideClaims
 * @see    WriteOverrideParameters
 * @since  0.9.0
 */
final class AsyncControllerWeave {

    /** The injected async-responder field name (matches the controller collaborator). */
    private static final String RESPONDER_FIELD = "asyncOperationResponder";

    /** Method name on the save override. */
    private static final String SAVE = "save";

    /** Method name on the update-by-id override. */
    private static final String UPDATE_BY_ID = "updateById";

    /** Method name on the patch-by-id override. */
    private static final String PATCH_BY_ID = "patchById";

    /** Method name on the delete-by-id override. */
    private static final String DELETE_BY_ID = "deleteById";

    /**
     * Async-wrapping delegation template:
     * {@code return responder.<call>(() -> getInputAdapter<Op>().<op>ModelFrom(args))}. The request-context-free
     * {@code *ModelFrom} variant runs the input mapping and the persist off the request thread, returning the model
     * as the job result — never the controller default, whose output adapter builds a request-relative
     * {@code Location} that cannot be read once the servlet request is recycled.
     */
    private static final String ASYNC_DELEGATE = "return $N.$N(() -> $N().$N($L))";

    private AsyncControllerWeave() {

        // Not instantiable
    }

    /**
     * Emits the {@code 202 Accepted} overrides for every single-entity
     * write operation the entity makes asynchronous.
     *
     * @param builder  the controller builder.
     * @param metadata the entity metadata.
     * @param async    the resolved async config.
     * @param claims   the write handlers this weave overrides.
     */
    static void addAsyncOverrides(
        final TypeSpec.Builder builder, final EntityMetadata metadata, final AsyncConfig async,
        final WriteOverrideClaims claims) {

        if (!claims.any()) {

            return;
        }
        final TypeName boxedId = metadata.boxedIdType();
        final String call = AsyncResponderCall.of(async.mode());

        if (claims.save()) {

            builder.addMethod(
                secured(buildSaveOverride(metadata, call), metadata, SecurityControllerSupport.Operation.SAVE));
        }

        if (claims.update()) {

            builder.addMethod(secured(buildUpdateByIdOverride(metadata, boxedId, call), metadata,
                SecurityControllerSupport.Operation.UPDATE_BY_ID));
        }

        if (claims.patch()) {

            builder.addMethod(secured(buildPatchByIdOverride(boxedId, call), metadata,
                SecurityControllerSupport.Operation.PATCH_BY_ID));
        }

        if (claims.delete()) {

            builder.addMethod(secured(buildDeleteByIdOverride(boxedId, call), metadata,
                SecurityControllerSupport.Operation.DELETE_BY_ID));
        }
    }

    private static MethodSpec secured(
        final MethodSpec base, final EntityMetadata metadata, final SecurityControllerSupport.Operation op) {

        return SecurityControllerSupport.withPreAuthorize(base, metadata.dtoContext().securityConfig(), op);
    }

    private static MethodSpec buildSaveOverride(final EntityMetadata metadata, final String call) {

        return MethodSpec.methodBuilder(SAVE)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(WriteOverrideParameters.wildcardResponseEntity())
            .addParameter(RequestBodyValidation.createRequestBodyParameter(metadata, DomainTypes.requestOf(metadata),
                WriteOverrideParameters.BODY_PARAM))
            .addStatement(ASYNC_DELEGATE, RESPONDER_FIELD, call, "getInputAdapterSave", "saveModelFrom",
                WriteOverrideParameters.BODY_PARAM)
            .build();
    }

    private static
        MethodSpec buildUpdateByIdOverride(final EntityMetadata metadata, final TypeName boxedId, final String call) {

        return MethodSpec.methodBuilder(UPDATE_BY_ID)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(WriteOverrideParameters.wildcardResponseEntity())
            .addParameter(WriteOverrideParameters.idPathVariable(boxedId))
            .addParameter(RequestBodyValidation.requestBodyParameter(metadata, DomainTypes.requestOf(metadata),
                WriteOverrideParameters.BODY_PARAM))
            .addParameter(WriteOverrideParameters.optionalHeaderParameter(WriteOverrideParameters.IF_MATCH_PARAM,
                WriteOverrideParameters.IF_MATCH))
            .addParameter(WriteOverrideParameters.optionalHeaderParameter(
                WriteOverrideParameters.IF_UNMODIFIED_SINCE_PARAM, WriteOverrideParameters.IF_UNMODIFIED_SINCE))
            .addStatement(ASYNC_DELEGATE, RESPONDER_FIELD, call, "getInputAdapterUpdateById", "updateModelByIdFrom",
                "id, body")
            .build();
    }

    private static MethodSpec buildPatchByIdOverride(final TypeName boxedId, final String call) {

        return MethodSpec.methodBuilder(PATCH_BY_ID)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(WriteOverrideParameters.wildcardResponseEntity())
            .addParameter(WriteOverrideParameters.idPathVariable(boxedId))
            .addParameter(WriteOverrideParameters.patchBodyParameter())
            .addParameter(WriteOverrideParameters.optionalHeaderParameter(WriteOverrideParameters.CONTENT_TYPE_PARAM,
                WriteOverrideParameters.CONTENT_TYPE))
            .addParameter(WriteOverrideParameters.optionalHeaderParameter(WriteOverrideParameters.IF_MATCH_PARAM,
                WriteOverrideParameters.IF_MATCH))
            .addParameter(WriteOverrideParameters.optionalHeaderParameter(
                WriteOverrideParameters.IF_UNMODIFIED_SINCE_PARAM, WriteOverrideParameters.IF_UNMODIFIED_SINCE))
            .addStatement("final $T patch = getPatchPayloadParser().parse(contentType, body, getAllowedStrategies(),"
                + " getMergeDtoPatchParser())", SpringClassNames.PATCH)
            .addStatement("return $N.$N(() -> getInputAdapterPatchById().patchModelByIdFrom(id, patch))",
                RESPONDER_FIELD, call)
            .build();
    }

    private static MethodSpec buildDeleteByIdOverride(final TypeName boxedId, final String call) {

        return MethodSpec.methodBuilder(DELETE_BY_ID)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(WriteOverrideParameters.wildcardResponseEntity())
            .addParameter(WriteOverrideParameters.idPathVariable(boxedId))
            .addParameter(WriteOverrideParameters.optionalHeaderParameter(WriteOverrideParameters.IF_MATCH_PARAM,
                WriteOverrideParameters.IF_MATCH))
            .addParameter(WriteOverrideParameters.optionalHeaderParameter(
                WriteOverrideParameters.IF_UNMODIFIED_SINCE_PARAM, WriteOverrideParameters.IF_UNMODIFIED_SINCE))
            .addStatement(ASYNC_DELEGATE, RESPONDER_FIELD, call, "getInputAdapterDeleteById", "deleteModelByIdFrom",
                "id")
            .build();
    }
}

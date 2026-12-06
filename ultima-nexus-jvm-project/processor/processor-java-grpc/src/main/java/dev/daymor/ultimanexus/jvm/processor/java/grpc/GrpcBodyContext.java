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

package dev.daymor.ultimanexus.jvm.processor.java.grpc;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.annotation.GrpcOperation;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;

/**
 * The names and shared fragments every generated procedure body is
 * built from.
 *
 * <p>
 * The blocking and reactive bodies differ in shape but agree on
 * everything around them — the same local names, the same identifier
 * decoding, the same model assembly. Holding those here is what keeps
 * the two emitters from drifting into two different vocabularies for
 * the same generated code.
 * </p>
 *
 * {@snippet :
 *
 * context.appendDecodeId(method);
 * context.appendBuildModel(method, true);
 * }
 *
 * @param  surface the entity's gRPC surface.
 * @author         Malcolm Rozé
 * @see            GrpcServiceClassGenerator
 * @since          0.9.0
 */
record GrpcBodyContext(GrpcSurface surface) {

    /** The use-case service field name. */
    static final String SERVICE_FIELD = "service";

    /** The response-observer parameter name. */
    static final String OBSERVER = "responseObserver";

    /** The request parameter name. */
    static final String REQUEST = "request";

    /** The local variable holding the decoded identifier. */
    static final String ID = "id";

    /** The local variable holding the decoded business key. */
    static final String BUSINESS_KEY = "businessKey";

    /** The local variable holding the assembled model. */
    static final String MODEL = "model";

    /** The local variable holding a result being mapped onto a message. */
    static final String RESULT = "result";

    /** The local variable holding the request record a payload converts to. */
    static final String BODY = "body";

    /** The lambda parameter a text-carried key property is parsed from. */
    private static final String KEY_TEXT = "text";

    /** Calls a generated conversion on one argument. */
    private static final String CALL = "$N($L)";

    /** Declares a final local from an expression. */
    private static final String DECLARE = "final $T $N = $L";

    /** The local variable holding the request's payload message. */
    private static final String PAYLOAD = "payload";

    /** The local variable holding the model builder. */
    private static final String MODEL_BUILDER = "builder";

    /** Resolves the page size, falling back when the caller named none. */
    private static final String PAGE_SIZE_FALLBACK = "final int size = $N.$N() > 0 ? $N.$N() : $L";

    /**
     * How many rows a list procedure emits when the caller names no size.
     *
     * <p>
     * proto3 reports an unset {@code int32} as zero, which is
     * indistinguishable from an explicit zero — so a request that omits
     * the size falls back to this rather than streaming nothing.
     * </p>
     */
    private static final int DEFAULT_PAGE_SIZE = 20;

    /**
     * Decodes the request's textual identifier into the entity's key
     * type.
     *
     * @param method the procedure being built.
     */
    void appendDecodeId(final MethodSpec.Builder method) {

        method.addStatement("final $T $N = $T.decode($N.$N(), $T.class)", surface.metadata().boxedIdType(), ID,
            GrpcClassNames.GRPC_ID_CODEC, REQUEST, GrpcNames.getter(GrpcProtoRenderer.ID_FIELD, false),
            surface.metadata().boxedIdType());
    }

    /**
     * Decodes the request's key fields into the business key the lookup takes: the property's own value for a
     * one-property key, the insertion-ordered attribute-to-value map the REST route assembles for a compound one.
     *
     * <p>
     * A text-carried property is decoded through {@code GrpcBusinessKeyCodec}, so a field the caller left unset or a
     * value that does not parse is answered {@code INVALID_ARGUMENT} naming the field.
     * </p>
     *
     * @param method the procedure being built.
     */
    void appendBusinessKey(final MethodSpec.Builder method) {

        final List<PropertyDescriptor> properties = surface.businessKeyProperties();

        if (!surface.metadata().businessKey().isCompound()) {

            method.addStatement(DECLARE, properties.getFirst().type(), BUSINESS_KEY, keyValue(properties.getFirst()));
            return;
        }
        method.addStatement("final $T<$T, $T> $N = new $T<>()", Map.class, String.class, Object.class, BUSINESS_KEY,
            LinkedHashMap.class);

        for (final PropertyDescriptor property: properties) {

            method.addStatement("$N.put($S, $L)", BUSINESS_KEY, property.fieldName(), keyValue(property));
        }
    }

    private CodeBlock keyValue(final PropertyDescriptor property) {

        final String field = GrpcProtoRenderer.snakeCase(property.fieldName());
        final CodeBlock carried = GrpcFieldCodec.carried(property, REQUEST);

        if (GrpcTypeMapper.DEFAULT_TYPE.equals(GrpcTypeMapper.protoTypeOf(property.type()))) {

            return CodeBlock.of("$T.parse($S, $L, $N -> $L)", GrpcClassNames.GRPC_BUSINESS_KEY_CODEC, field, carried,
                KEY_TEXT, GrpcFieldCodec.parse(property, CodeBlock.of("$N", KEY_TEXT)));
        }

        // protobuf has no 16 or 8 bit integer: the field is an int the property's narrower type has to be cast from.
        if (TypeName.SHORT.equals(property.type().unbox()) || TypeName.BYTE.equals(property.type().unbox())) {

            return CodeBlock.of("($T) $L", property.type().unbox(), carried);
        }
        return carried;
    }

    /**
     * Resolves the requested page size, falling back when unset.
     *
     * @param method the procedure being built.
     */
    void appendPageSizeFallback(final MethodSpec.Builder method) {

        final String pageSize = GrpcNames.getter(GrpcProtoRenderer.PAGE_SIZE_FIELD, false);
        method.addStatement(PAGE_SIZE_FALLBACK, REQUEST, pageSize, REQUEST, pageSize, DEFAULT_PAGE_SIZE);
    }

    /**
     * Assembles the use-case model from the request's payload message,
     * validating the body the REST surface would validate — the request
     * record over a DTO topology, the entity otherwise — against the
     * create or the replacement groups.
     *
     * <p>
     * The identifier is set from the procedure's own argument rather than
     * the payload on an update, because the framework's update reads it
     * from the model — passing it only alongside would fail with a
     * missing-identifier error.
     * </p>
     *
     * @param method the procedure being built.
     * @param withId whether the decoded identifier is applied.
     */
    void appendBuildModel(final MethodSpec.Builder method, final boolean withId) {

        method.addStatement("final $T $N = $N.$N()", GrpcNames.messageType(surface), PAYLOAD, REQUEST,
            GrpcNames.getter(GrpcProtoRenderer.PAYLOAD_FIELD, false));

        if (surface.wire().mapped()) {

            appendMappedModel(method, withId);
            return;
        }
        final ClassName entityType = surface.metadata().entityTypeName();
        method.addStatement("final $T.Builder $N = $T.builder()", entityType, MODEL_BUILDER, entityType);

        if (withId) {

            method.addStatement("$N.$N($N)", MODEL_BUILDER, ID, ID);
        }
        GrpcModelAssembler.appendFieldAssignments(method, surface, MODEL_BUILDER);
        method.addStatement(DECLARE, entityType, MODEL,
            GrpcValidationGroups.validated(surface.metadata(), withId, CodeBlock.of("$N.build()", MODEL_BUILDER)));
    }

    /**
     * Returns the expression converting a use-case result into the
     * procedure's payload message.
     *
     * @param  result the local holding the use-case result.
     * @return        the conversion expression.
     */
    CodeBlock messageOf(final String result) {

        if (surface.wire().mapped()) {

            return CodeBlock.of("$N($N($N))", GrpcModelAssembler.TO_MESSAGE_METHOD,
                GrpcWireAssembler.TO_RESPONSE_BODY_METHOD, result);
        }
        return CodeBlock.of("$N($N)", GrpcModelAssembler.TO_MESSAGE_METHOD, result);
    }

    /**
     * Returns the expression converting one streamed row of the batch
     * procedure into the use-case model, validated as a create — the
     * groups the REST bulk create names.
     *
     * @param  row the lambda parameter holding the streamed request.
     * @return     the conversion expression.
     */
    CodeBlock modelOfRow(final String row) {

        final CodeBlock payload
            = CodeBlock.of("$N.$N()", row, GrpcNames.getter(GrpcProtoRenderer.PAYLOAD_FIELD, false));

        if (surface.wire().mapped()) {

            return CodeBlock.of(CALL, GrpcModelAssembler.TO_MODEL_METHOD, GrpcValidationGroups.validated(
                surface.metadata(), false, CodeBlock.of(CALL, GrpcWireAssembler.TO_REQUEST_BODY_METHOD, payload)));
        }
        return GrpcValidationGroups.validated(surface.metadata(), false,
            CodeBlock.of(CALL, GrpcModelAssembler.TO_MODEL_METHOD, payload));
    }

    /**
     * Returns whether any published procedure receives a payload to write.
     *
     * @param  surface the entity's gRPC surface.
     * @return         {@code true} when a create, update or batch import is
     *                 published.
     */
    static boolean acceptsPayload(final GrpcSurface surface) {

        return surface.carries(GrpcOperation.SAVE)
            || surface.carries(GrpcOperation.UPDATE_BY_ID)
            || surface.carries(GrpcOperation.SAVE_ALL);
    }

    /**
     * Assembles the model through the request record and the DTO mapper,
     * exactly as the REST input adapter does.
     *
     * <p>
     * On an update the procedure's identifier is the one written. A request
     * record carrying the identifier receives it directly; one that leaves
     * it off has it injected onto the blocking domain model, the way the
     * REST update does, while the reactive use case takes it alongside the
     * model and needs neither.
     * </p>
     *
     * @param method the procedure being built.
     * @param withId whether the decoded identifier is applied.
     */
    private void appendMappedModel(final MethodSpec.Builder method, final boolean withId) {

        final GrpcWireRecord request = surface.wire().request();
        final boolean recordCarriesId = request.has(GrpcWireShape.ID_COMPONENT);
        final CodeBlock source;

        if (withId && recordCarriesId) {

            source = CodeBlock.of("$N.toBuilder().$N($N.$N()).build()", PAYLOAD,
                GrpcNames.setter(GrpcProtoRenderer.ID_FIELD, false), REQUEST,
                GrpcNames.getter(GrpcProtoRenderer.ID_FIELD, false));
        } else {

            source = CodeBlock.of("$N", PAYLOAD);
        }
        method.addStatement(DECLARE, request.type(), BODY, GrpcValidationGroups.validated(surface.metadata(), withId,
            CodeBlock.of(CALL, GrpcWireAssembler.TO_REQUEST_BODY_METHOD, source)));

        if (withId && !recordCarriesId && !surface.isReactive()) {

            method.addStatement("final $T $N = $N($N).toBuilder().id($N).build()", surface.useCaseType(), MODEL,
                GrpcModelAssembler.TO_MODEL_METHOD, BODY, ID);
            return;
        }
        method.addStatement("final $T $N = $N($N)", surface.useCaseType(), MODEL, GrpcModelAssembler.TO_MODEL_METHOD,
            BODY);
    }
}

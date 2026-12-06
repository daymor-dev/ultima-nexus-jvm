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

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;

/**
 * Emits the conversions of a service whose entity declares a DTO topology:
 * protobuf message to request record to use-case model, and use-case model
 * to response record to protobuf message.
 *
 * <p>
 * The middle hop is the generated DTO mapper — the same one the REST input
 * adapter calls — so each transport applies the topology's decisions
 * identically. On the reactive stack the use case works on the generated
 * entity, so the mapper's domain model additionally passes through the
 * entity mapper, exactly as the reactive REST controller does.
 * </p>
 *
 * <p>
 * A mapping the domain model refuses surfaces as the framework's domain
 * invariant failure, as over REST, so it reaches the caller as its
 * classified status rather than as an internal error.
 * </p>
 *
 * {@snippet :
 *
 * GrpcWireAssembler.addTo(type, surface);
 * }
 *
 * @author Malcolm Rozé
 * @see    GrpcModelAssembler
 * @see    GrpcWireShape
 * @since  0.9.0
 */
final class GrpcWireAssembler {

    /** The generated DTO-mapper field of a service over a DTO topology. */
    static final String DTO_MAPPER_FIELD = "dtoMapper";

    /** The generated entity-mapper field of a reactive service over a DTO topology. */
    static final String ENTITY_MAPPER_FIELD = "entityMapper";

    /** The generated method converting a message into the request record. */
    static final String TO_REQUEST_BODY_METHOD = "toRequestBody";

    /** The generated method converting a use-case model into the response record. */
    static final String TO_RESPONSE_BODY_METHOD = "toResponseBody";

    /** The mapper method converting a wire record or an entity into the domain model. */
    private static final String TO_DOMAIN_METHOD = "toDomain";

    /** The entity-mapper method converting the domain model into the entity. */
    private static final String TO_ENTITY_METHOD = "toEntity";

    /** The payload parameter of the inbound conversion. */
    private static final String PAYLOAD = "payload";

    /** The response-record parameter of the outbound conversion. */
    private static final String RESPONSE = "response";

    /** The request-record parameter of the model mapping. */
    private static final String BODY = "body";

    /** The message-builder local of the outbound conversion. */
    private static final String BUILDER = "message";

    /** The use-case model parameter of the response mapping. */
    private static final String RESULT = "result";

    /** Calls a no-argument accessor. */
    private static final String ACCESSOR_CALL = "$N.$N()";

    /** Calls a mapper method on one argument. */
    private static final String MAPPER_CALL = "$N.$N($N)";

    private GrpcWireAssembler() {

        // Not instantiable
    }

    /**
     * Adds every conversion the published procedures need.
     *
     * <p>
     * The inbound pair is added only when a write procedure is published:
     * a read-only surface never receives a payload.
     * </p>
     *
     * @param type    the service implementation being built.
     * @param surface the entity's gRPC surface, over a DTO topology.
     */
    static void addTo(final TypeSpec.Builder type, final GrpcSurface surface) {

        type.addMethod(toMessage(surface)).addMethod(toResponseBody(surface));

        if (GrpcBodyContext.acceptsPayload(surface)) {

            type.addMethod(toRequestBody(surface)).addMethod(toModel(surface));
        }
    }

    private static MethodSpec toMessage(final GrpcSurface surface) {

        final ClassName messageType = GrpcNames.messageType(surface);
        final GrpcWireRecord response = surface.wire().response();
        final MethodSpec.Builder method = MethodSpec.methodBuilder(GrpcModelAssembler.TO_MESSAGE_METHOD)
            .addModifiers(Modifier.PRIVATE, Modifier.STATIC)
            .returns(messageType)
            .addParameter(response.type(), RESPONSE, Modifier.FINAL)
            .addStatement("final $T.Builder $N = $T.newBuilder()", messageType, BUILDER, messageType);

        if (response.has(GrpcWireShape.ID_COMPONENT)) {

            method.addStatement("$N.$N($T.encode($N.$N()))", BUILDER,
                GrpcNames.setter(GrpcProtoRenderer.ID_FIELD, false), GrpcClassNames.GRPC_ID_CODEC, RESPONSE,
                GrpcWireShape.ID_COMPONENT);
        }

        for (final PropertyDescriptor component: response.components()) {

            if (carriedByMessage(component)) {

                GrpcFieldCodec.appendWrite(method, component, BUILDER,
                    CodeBlock.of(ACCESSOR_CALL, RESPONSE, component.fieldName()));
            }
        }
        return method.addStatement("return $N.build()", BUILDER).build();
    }

    /**
     * Builds the request record through its canonical constructor.
     *
     * <p>
     * A component the message does not carry — a to-one link, which a
     * write names through its own sub-resource — is passed as absent, as
     * a JSON body omitting it would leave it.
     * </p>
     *
     * @param  surface the entity's gRPC surface.
     * @return         the generated conversion.
     */
    private static MethodSpec toRequestBody(final GrpcSurface surface) {

        final GrpcWireRecord request = surface.wire().request();
        final List<CodeBlock> arguments = new ArrayList<>(request.components().size());

        for (final PropertyDescriptor component: request.components()) {

            arguments.add(argument(component));
        }
        return MethodSpec.methodBuilder(TO_REQUEST_BODY_METHOD)
            .addModifiers(Modifier.PRIVATE, Modifier.STATIC)
            .returns(request.type())
            .addParameter(GrpcNames.messageType(surface), PAYLOAD, Modifier.FINAL)
            .addStatement("return new $T($L)", request.type(), CodeBlock.join(arguments, ", "))
            .build();
    }

    private static CodeBlock argument(final PropertyDescriptor component) {

        final CodeBlock argument;

        if (GrpcWireShape.ID_COMPONENT.equals(component.fieldName())) {

            final CodeBlock carried
                = CodeBlock.of(ACCESSOR_CALL, PAYLOAD, GrpcNames.getter(GrpcProtoRenderer.ID_FIELD, false));
            argument = CodeBlock.of("$L.isEmpty() ? null : $T.decode($L, $T.class)", carried,
                GrpcClassNames.GRPC_ID_CODEC, carried, component.type().box());
        } else if (carriedByMessage(component)) {

            argument = GrpcFieldCodec.valueOrNull(component, PAYLOAD);
        } else {

            argument = GrpcFieldCodec.absent(component.type());
        }
        return argument;
    }

    private static MethodSpec toModel(final GrpcSurface surface) {

        final CodeBlock domain = CodeBlock.of(MAPPER_CALL, DTO_MAPPER_FIELD, TO_DOMAIN_METHOD, BODY);
        final CodeBlock model;

        if (surface.isReactive()) {

            model = CodeBlock.of("$N.$N($L)", ENTITY_MAPPER_FIELD, TO_ENTITY_METHOD, domain);
        } else {

            model = domain;
        }
        return MethodSpec.methodBuilder(GrpcModelAssembler.TO_MODEL_METHOD)
            .addModifiers(Modifier.PRIVATE)
            .returns(surface.useCaseType())
            .addParameter(surface.wire().request().type(), BODY, Modifier.FINAL)
            .beginControlFlow("try")
            .addStatement("return $L", model)
            .nextControlFlow("catch (final $T invariant)", IllegalArgumentException.class)
            .addStatement("throw new $T(invariant.getMessage(), invariant)", GrpcClassNames.DOMAIN_INVARIANT_EXCEPTION)
            .endControlFlow()
            .build();
    }

    private static MethodSpec toResponseBody(final GrpcSurface surface) {

        final DtoTypology typology = surface.metadata().naming().dtoTypology();
        final CodeBlock domain;

        if (surface.isReactive()) {

            domain = CodeBlock.of(MAPPER_CALL, ENTITY_MAPPER_FIELD, TO_DOMAIN_METHOD, RESULT);
        } else {

            domain = CodeBlock.of("$N", RESULT);
        }
        return MethodSpec.methodBuilder(TO_RESPONSE_BODY_METHOD)
            .addModifiers(Modifier.PRIVATE)
            .returns(surface.wire().response().type())
            .addParameter(surface.useCaseType(), RESULT, Modifier.FINAL)
            .addStatement("return $N.$N($L)", DTO_MAPPER_FIELD, typology.responseMapperMethod(), domain)
            .build();
    }

    /**
     * Returns the generated DTO mapper the service injects.
     *
     * @param  surface the entity's gRPC surface, over a DTO topology.
     * @return         the mapper type.
     */
    static ClassName dtoMapperType(final GrpcSurface surface) {

        return Objects.requireNonNull(surface.metadata().naming().dtoTypology().dtoMapperType(), DTO_MAPPER_FIELD);
    }

    /**
     * Returns the generated entity mapper a reactive service injects.
     *
     * @param  surface the entity's gRPC surface, over a DTO topology.
     * @return         the mapper type.
     */
    static ClassName entityMapperType(final GrpcSurface surface) {

        return Objects.requireNonNull(surface.metadata().naming().dtoTypology().entityMapperType(),
            ENTITY_MAPPER_FIELD);
    }

    private static boolean carriedByMessage(final PropertyDescriptor component) {

        return !component.isRelationship() && !GrpcWireShape.ID_COMPONENT.equals(component.fieldName());
    }
}

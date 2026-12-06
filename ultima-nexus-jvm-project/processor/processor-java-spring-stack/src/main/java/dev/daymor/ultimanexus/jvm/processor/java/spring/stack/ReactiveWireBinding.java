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

import java.util.function.Function;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;

import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;

/**
 * Resolves the wire types a reactive controller binds, and emits the mappers
 * that convert between them and the domain.
 *
 * <p>
 * A reactive controller is parameterised on three types — the inbound request
 * body, the domain model, and the outbound response body — and supplies a
 * {@link Function} for each direction. When an entity declares no DTO topology
 * those three collapse to the entity and both functions are
 * {@link Function#identity()}. When it declares one, they are the generated
 * request and response records and the functions delegate to the generated DTO
 * mapper.
 * </p>
 *
 * <p>
 * Binding the entity when a topology exists is not merely redundant: Bean
 * Validation constraints are carried by the generated request record, so a
 * controller bound to the entity validates a type with nothing declared on it
 * and accepts a body the entity's own constraints forbid. It also makes the
 * identifier client-writable on create, because the entity carries one and the
 * request record does not.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveWireBinding binding = ReactiveWireBinding.of(metadata);
 *
 * // SPLIT topology: request and response records, mapping through the mapper.
 * // TrackRequest <- binding.requestType()
 * // TrackResponse <- binding.responseType()
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveControllerClassGenerator
 * @since  0.9.0
 */
public final class ReactiveWireBinding {

    /** The generated DTO-mapper field name on the controller. */
    public static final String MAPPER_FIELD = "dtoMapper";

    /** The generated entity-mapper field name on the controller. */
    public static final String ENTITY_MAPPER_FIELD = "entityMapper";

    /** The generated mapper method converting a wire body, or an entity, to the domain. */
    private static final String TO_DOMAIN_METHOD = "toDomain";

    /** The generated entity-mapper method converting the domain to the stored entity. */
    private static final String TO_ENTITY_METHOD = "toEntity";

    /** The JavaPoet format emitting a lambda composing the DTO and entity mappers. */
    private static final String RETURN_INBOUND = "return body -> $N.$N($N.$N(body))";

    /** The JavaPoet format emitting a lambda composing the entity and DTO mappers. */
    private static final String RETURN_OUTBOUND = "return stored -> $N.$N($N.$N(stored))";

    /** The JavaPoet format emitting an identity function. */
    private static final String RETURN_IDENTITY = "return $T.identity()";

    /** The entity type, used whenever a wire type collapses onto it. */
    private final ClassName entityType;

    /** The inbound request body type. */
    private final ClassName request;

    /** The outbound response body type. */
    private final ClassName response;

    /** The generated DTO mapper, or {@code null} when no mapping is required. */
    private final ClassName dtoMapper;

    /** The generated domain-to-entity mapper, or {@code null} when no mapping is required. */
    private final ClassName entityMapper;

    /** The forward mapper method name, empty when no mapping is required. */
    private final String responseMapperMethod;

    private ReactiveWireBinding(
        final ClassName entityType, final ClassName request, final ClassName response, final ClassName dtoMapper,
        final ClassName entityMapper, final String responseMapperMethod) {

        this.entityType = entityType;
        this.request = request;
        this.response = response;
        this.dtoMapper = dtoMapper;
        this.entityMapper = entityMapper;
        this.responseMapperMethod = responseMapperMethod;
    }

    /**
     * Resolves the binding an entity's declared DTO topology implies.
     *
     * @param  metadata the entity metadata.
     * @return          the binding to generate the controller against.
     */
    public static ReactiveWireBinding of(final EntityMetadata metadata) {

        final ClassName entityType = metadata.entityTypeName();
        final DtoTypology typology = metadata.naming().dtoTypology();
        final String responseMapperMethod = typology.responseMapperMethod();

        if (responseMapperMethod.isEmpty()) {

            return new ReactiveWireBinding(entityType, entityType, entityType, null, null, "");
        }

        return new ReactiveWireBinding(entityType, DomainTypes.requestOf(metadata), DomainTypes.responseOf(metadata),
            typology.dtoMapperType(), typology.entityMapperType(), responseMapperMethod);
    }

    /**
     * Whether the wire types differ from the entity and a mapper is needed.
     *
     * @return {@code true} when the controller must inject the DTO mapper.
     */
    public boolean mapped() {

        return dtoMapper != null;
    }

    /**
     * Returns the generated DTO mapper the controller injects.
     *
     * @return                       the mapper type.
     * @throws IllegalStateException when no mapping is required.
     */
    public ClassName mapperType() {

        if (dtoMapper == null) {

            throw new IllegalStateException("No DTO mapper is generated for a collapsed topology.");
        }
        return dtoMapper;
    }

    /**
     * Returns the inbound request body type.
     *
     * @return the request type.
     */
    public ClassName requestType() {

        return request;
    }

    /**
     * Returns the outbound response body type.
     *
     * @return the response type.
     */
    public ClassName responseType() {

        return response;
    }

    /**
     * Emits the mapper turning a request body into the domain model.
     *
     * @param  name the interface method to implement.
     * @return      the generated method.
     */
    public MethodSpec requestMapper(final String name) {

        return mapper(name, request, entityType, true).toBuilder()
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .build();
    }

    /**
     * Emits the mapper turning the domain model into a response body.
     *
     * @param  name the interface method to implement.
     * @return      the generated method.
     */
    public MethodSpec responseMapper(final String name) {

        return mapper(name, entityType, response, false).toBuilder()
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .build();
    }

    /**
     * Emits the same request mapping as a private helper, for a controller
     * that binds the entity's request body without implementing the
     * interface that declares the mapper.
     *
     * @param  name the helper's name.
     * @return      the generated method.
     */
    public MethodSpec privateRequestMapper(final String name) {

        return mapper(name, request, entityType, true).toBuilder().addModifiers(Modifier.PRIVATE).build();
    }

    /**
     * Emits the same response mapping as a private helper, for a controller
     * that answers with the entity's response body without implementing the
     * interface that declares the mapper.
     *
     * @param  name the helper's name.
     * @return      the generated method.
     */
    public MethodSpec privateResponseMapper(final String name) {

        return mapper(name, entityType, response, false).toBuilder().addModifiers(Modifier.PRIVATE).build();
    }

    // Two hops, not one: the generated DTO mapper converts between the wire record and the
    // application-layer domain type, and the entity mapper between that domain type and the stored entity
    // the reactive input port is parameterised on. A single mapper reference would not typecheck.
    private MethodSpec mapper(final String name, final ClassName from, final ClassName to, final boolean inbound) {

        final MethodSpec.Builder builder = MethodSpec.methodBuilder(name)
            .returns(ParameterizedTypeName.get(ClassName.get(Function.class), from, to));

        if (dtoMapper == null) {

            return builder.addStatement(RETURN_IDENTITY, ClassName.get(Function.class)).build();
        }

        if (inbound) {

            return builder
                .addStatement(RETURN_INBOUND, ENTITY_MAPPER_FIELD, TO_ENTITY_METHOD, MAPPER_FIELD, TO_DOMAIN_METHOD)
                .build();
        }

        return builder
            .addStatement(RETURN_OUTBOUND, MAPPER_FIELD, responseMapperMethod, ENTITY_MAPPER_FIELD, TO_DOMAIN_METHOD)
            .build();
    }

    /**
     * Returns the generated domain-to-entity mapper the controller injects.
     *
     * @return                       the entity mapper type.
     * @throws IllegalStateException when no mapping is required.
     */
    public ClassName entityMapperType() {

        if (entityMapper == null) {

            throw new IllegalStateException("No entity mapper is generated for a collapsed topology.");
        }
        return entityMapper;
    }
}

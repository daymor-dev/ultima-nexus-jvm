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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.BulkSupportAccessors;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * The reactive bulk create ({@code @Bulk(SAVE_ALL)}) as the reactive stack emits it.
 *
 * <p>
 * The service implements the bulk create mixin over its own single-row save, and the controller serves the
 * same {@code POST .../bulk} route and wire contract as the blocking controller. Both decisions hang on one
 * question, answered here: does the entity expose a create at all, and did {@code @Bulk} ask for
 * {@code SAVE_ALL}.
 * </p>
 *
 * {@snippet :
 *
 * if (ReactiveBulkSaveAll.offered(metadata, bulkConfig)) {
 *
 *     // implement ReactiveServiceSaveAll / ReactiveControllerSaveAll
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveControllerClassGenerator
 * @see    ReactiveServiceClassGenerator
 * @since  0.9.0
 */
final class ReactiveBulkSaveAll {

    /** The statement assigning a constructor parameter to its field. */
    private static final String ASSIGN_FIELD = "this.$N = $N";

    /** The collaborators a bulk controller injects: field names double as constructor parameter names. */
    private static final String[] FIELDS = {
        "bulkProperties", "bulkPreferHeaderParser", "bulkSafetyValidator", "bulkResponseEncoder"
    };

    private ReactiveBulkSaveAll() {

        // Not instantiable
    }

    /**
     * Whether the entity gets a reactive bulk create.
     *
     * @param  metadata the entity.
     * @param  bulk     the resolved {@code @Bulk} block.
     * @return          {@code true} when {@code SAVE_ALL} is requested and the entity exposes a create.
     */
    static boolean offered(final EntityMetadata metadata, final BulkConfig bulk) {

        return bulk.operations().contains(BulkOperation.SAVE_ALL) && metadata.operations().exposesSave();
    }

    /**
     * Adds the collaborator fields and the accessors the bulk controller interfaces read them through.
     *
     * @param builder the controller under construction.
     * @param bulk    the resolved {@code @Bulk} block, carrying the entity's own safety overrides.
     */
    static void addCollaborators(final TypeSpec.Builder builder, final BulkConfig bulk) {

        for (int index = 0; index < FIELDS.length; index++) {

            builder
                .addField(FieldSpec.builder(types()[index], FIELDS[index], Modifier.PRIVATE, Modifier.FINAL).build());
        }
        BulkSupportAccessors.addTo(builder, bulk);
    }

    /**
     * Adds the collaborators as constructor parameters and assigns them.
     *
     * @param constructor the constructor under construction.
     */
    static void addConstructorParameters(final MethodSpec.Builder constructor) {

        for (int index = 0; index < FIELDS.length; index++) {

            constructor.addParameter(ParameterSpec.builder(types()[index], FIELDS[index], Modifier.FINAL).build())
                .addStatement(ASSIGN_FIELD, FIELDS[index], FIELDS[index]);
        }
    }

    /**
     * The controller interface for the entity.
     *
     * @param  metadata the entity.
     * @param  idType   the boxed id type.
     * @param  entity   the entity type.
     * @param  request  the request body type.
     * @param  response the response body type.
     * @return          the parameterised controller interface.
     */
    static TypeName controller(
        final EntityMetadata metadata, final TypeName idType, final ClassName entity, final TypeName request,
        final TypeName response) {

        final ClassName controller;

        if (metadata.owned()) {

            controller = ReactiveStackClassNames.REACTIVE_CONTROLLER_SAVE_ALL_OWNED;
        } else {

            controller = ReactiveStackClassNames.REACTIVE_CONTROLLER_SAVE_ALL;
        }
        return ParameterizedTypeName.get(controller, idType, request, entity, response);
    }

    /**
     * The accessor returning the service as the bulk input port.
     *
     * @param  metadata the entity.
     * @param  idType   the boxed id type.
     * @param  entity   the entity type.
     * @return          the accessor.
     */
    static MethodSpec accessor(final EntityMetadata metadata, final TypeName idType, final ClassName entity) {

        final String name;
        final ClassName port;

        if (metadata.owned()) {

            name = "getReactiveInputPortSaveAllOwned";
            port = ReactiveStackClassNames.REACTIVE_INPUT_PORT_SAVE_ALL_OWNED;
        } else {

            name = "getReactiveInputPortSaveAll";
            port = ReactiveStackClassNames.REACTIVE_INPUT_PORT_SAVE_ALL;
        }
        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(port, idType, entity))
            .addStatement("return service")
            .build();
    }

    private static ClassName[] types() {

        return new ClassName[] {
            SpringClassNames.BULK_PROPERTIES, SpringClassNames.BULK_PREFER_HEADER_PARSER,
            SpringClassNames.BULK_SAFETY_VALIDATOR, SpringClassNames.BULK_RESPONSE_ENCODER
        };
    }
}

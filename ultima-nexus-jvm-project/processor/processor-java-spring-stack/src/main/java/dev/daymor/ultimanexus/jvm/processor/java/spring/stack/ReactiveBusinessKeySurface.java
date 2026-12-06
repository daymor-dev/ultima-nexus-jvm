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
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.BusinessKeyField;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.BusinessKeyControllerSupport;

/**
 * Adds the lookup by business key to the generated reactive service and controller of an entity that declares one.
 *
 * <p>
 * The service reads through the scope-taking port of an owned entity and the plain port otherwise; the controller
 * routes {@code GET /by-business-key/{value}} for a one-property key and one path segment per property for a compound
 * key, and answers {@code 404} for a row outside the caller's scope exactly as for an absent key.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveBusinessKeySurface.addToService(builder, metadata, entityType);
 * ReactiveBusinessKeySurface.addToController(builder, metadata, entityType, wire);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveServiceClassGenerator
 * @see    ReactiveControllerClassGenerator
 * @since  0.9.0
 */
final class ReactiveBusinessKeySurface {

    /** The statement returning a field. */
    private static final String RETURN_FIELD = "return $N";

    /** The field the generated service holds its output port in. */
    private static final String OUTPUT_PORT_FIELD = "outputPort";

    /** The field the generated controller holds its service in. */
    private static final String SERVICE_FIELD = "service";

    private ReactiveBusinessKeySurface() {

        // Not instantiable
    }

    /**
     * Makes the service answer the lookup, when the entity declares a business key.
     *
     * @param builder    the service being built.
     * @param metadata   the entity metadata.
     * @param ops        the operations the service offers.
     * @param entityType the stored entity type.
     */
    static void addToService(
        final TypeSpec.Builder builder, final EntityMetadata metadata, final CrudOperationSet ops,
        final ClassName entityType) {

        if (!metadata.hasBusinessKey()) {

            return;
        }
        final TypeName key = metadata.businessKey().keyType();

        if (metadata.owned()) {

            builder.addSuperinterface(ParameterizedTypeName
                .get(ReactiveStackClassNames.REACTIVE_SERVICE_FIND_BY_BUSINESS_KEY_OWNED, key, entityType));
            builder.addMethod(MethodSpec.methodBuilder("getReactiveOutputPortFindByBusinessKeyOwned")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(ParameterizedTypeName.get(R2dbcClassNames.REACTIVE_OUTPUT_PORT_FIND_BY_BUSINESS_KEY_OWNED, key,
                    entityType))
                .addStatement(RETURN_FIELD, OUTPUT_PORT_FIELD)
                .build());
            return;
        }
        builder.addSuperinterface(
            ParameterizedTypeName.get(ReactiveStackClassNames.REACTIVE_SERVICE_FIND_BY_BUSINESS_KEY, key, entityType));

        // The by-id and by-id write interfaces declare the model class the not-found error names; an entity serving
        // none of them declares it for the lookup.
        if (!(ops.hasFindById() || ops.hasUpdateById() || ops.hasDeleteById() || ops.hasPatchById())) {

            builder.addMethod(MethodSpec.methodBuilder("getModelClass")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(ParameterizedTypeName.get(ClassName.get(Class.class), entityType))
                .addStatement("return $T.class", entityType)
                .build());
        }
        builder.addMethod(MethodSpec.methodBuilder("getReactiveOutputPortFindByBusinessKey")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(
                ParameterizedTypeName.get(R2dbcClassNames.REACTIVE_OUTPUT_PORT_FIND_BY_BUSINESS_KEY, key, entityType))
            .addStatement(RETURN_FIELD, OUTPUT_PORT_FIELD)
            .build());
    }

    /**
     * Routes the lookup on the controller, when the entity declares a business key.
     *
     * @param builder    the controller being built.
     * @param metadata   the entity metadata.
     * @param entityType the stored entity type.
     * @param wire       the controller's request and response binding.
     */
    static void addToController(
        final TypeSpec.Builder builder, final EntityMetadata metadata, final ClassName entityType,
        final ReactiveWireBinding wire) {

        if (!metadata.hasBusinessKey()) {

            return;
        }
        final BusinessKeyField businessKey = metadata.businessKey();
        final TypeName key = businessKey.keyType();
        final ClassName routed;

        if (businessKey.isCompound()) {

            routed = ReactiveStackClassNames.REACTIVE_CONTROLLER_FIND_BY_BUSINESS_KEY_REPLY;
        } else {

            routed = ReactiveStackClassNames.REACTIVE_CONTROLLER_FIND_BY_BUSINESS_KEY;
        }
        builder.addSuperinterface(ParameterizedTypeName.get(routed, key, entityType, wire.responseType()));
        builder.addMethod(MethodSpec.methodBuilder("getReactiveInputPortFindByBusinessKey")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(ReactiveStackClassNames.REACTIVE_INPUT_PORT_FIND_BY_BUSINESS_KEY, key,
                entityType))
            .addStatement(RETURN_FIELD, SERVICE_FIELD)
            .build());
        builder.addMethod(wire.responseMapper("findByBusinessKeyResponseMapper"));

        if (businessKey.isCompound()) {

            BusinessKeyControllerSupport.addReactiveCompoundLookup(builder, metadata, wire.responseType());
        }
    }
}

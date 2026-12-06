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

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;

/**
 * Wires the restore and trash surface of a soft-deleting reactive entity into its generated service and
 * controller.
 *
 * <p>
 * The surface is the reactive peer of what the blocking stack generates for
 * {@code @Persistence(restorable = true)}: {@code POST /{id}/restore} brings a soft-deleted row back with
 * {@code 204}, and {@code GET /deleted} streams the trash. Both exist only when the entity is restorable and can be
 * deleted, because that is the only way a row reaches the trash. The two classes it touches would otherwise each
 * carry a second copy of that rule, so it lives here once.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveRestoreSurface.addToService(service, metadata);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveServiceClassGenerator
 * @see    ReactiveControllerClassGenerator
 * @since  0.9.0
 */
final class ReactiveRestoreSurface {

    /** The service field the controller delegates to. */
    private static final String SERVICE_FIELD = "service";

    /** The output port field the service delegates to. */
    private static final String OUTPUT_PORT_FIELD = "outputPort";

    /** The returned-field statement of an accessor. */
    private static final String RETURN_FIELD = "return $N";

    private ReactiveRestoreSurface() {

        // Not instantiable
    }

    /**
     * Whether the entity exposes a restore and a trash.
     *
     * @param  metadata the entity.
     * @return          {@code true} when it is restorable and can be deleted.
     */
    static boolean applies(final EntityMetadata metadata) {

        return metadata.restorable() && metadata.operations().hasDeleteById();
    }

    /**
     * Makes the service implement the restore and trash services and supply their output ports.
     *
     * @param service  the service under construction.
     * @param metadata the entity.
     */
    static void addToService(final TypeSpec.Builder service, final EntityMetadata metadata) {

        if (!applies(metadata)) {

            return;
        }
        final ClassName entityType = metadata.entityTypeName();
        final TypeName idType = metadata.boxedIdType();

        // An owned entity's adapter fulfils the scope-taking ports, so the service implements the scope-taking
        // interfaces and the accessors name those types: the plain ones would restore, and list, past the owner.
        if (metadata.owned()) {

            service
                .addSuperinterface(
                    ParameterizedTypeName.get(ReactiveStackClassNames.REACTIVE_SERVICE_RESTORE_BY_ID_OWNED, idType))
                .addSuperinterface(ParameterizedTypeName
                    .get(ReactiveStackClassNames.REACTIVE_SERVICE_FIND_ALL_DELETED_OWNED, idType, entityType))
                .addMethod(accessor("getReactiveOutputPortRestoreByIdOwned", OUTPUT_PORT_FIELD,
                    ParameterizedTypeName.get(R2dbcClassNames.REACTIVE_OUTPUT_PORT_RESTORE_BY_ID_OWNED, idType)))
                .addMethod(accessor("getReactiveOutputPortFindAllDeletedOwned", OUTPUT_PORT_FIELD, ParameterizedTypeName
                    .get(R2dbcClassNames.REACTIVE_OUTPUT_PORT_FIND_ALL_DELETED_OWNED, idType, entityType)));
            return;
        }

        service
            .addSuperinterface(
                ParameterizedTypeName.get(ReactiveStackClassNames.REACTIVE_SERVICE_RESTORE_BY_ID, idType))
            .addSuperinterface(ParameterizedTypeName.get(ReactiveStackClassNames.REACTIVE_SERVICE_FIND_ALL_DELETED,
                idType, entityType))
            .addMethod(accessor("getReactiveOutputPortRestoreById", OUTPUT_PORT_FIELD,
                ParameterizedTypeName.get(R2dbcClassNames.REACTIVE_OUTPUT_PORT_RESTORE_BY_ID, idType)))
            .addMethod(accessor("getReactiveOutputPortFindAllDeleted", OUTPUT_PORT_FIELD,
                ParameterizedTypeName.get(R2dbcClassNames.REACTIVE_OUTPUT_PORT_FIND_ALL_DELETED, idType, entityType)));
    }

    /**
     * Makes the controller serve the restore and trash endpoints and supply their input ports.
     *
     * @param controller the controller under construction.
     * @param metadata   the entity.
     * @param wire       how the entity is put on the wire.
     */
    static void addToController(
        final TypeSpec.Builder controller, final EntityMetadata metadata, final ReactiveWireBinding wire) {

        if (!applies(metadata)) {

            return;
        }
        final ClassName entityType = metadata.entityTypeName();
        final TypeName idType = metadata.boxedIdType();

        controller
            .addSuperinterface(
                ParameterizedTypeName.get(ReactiveStackClassNames.REACTIVE_CONTROLLER_RESTORE_BY_ID, idType))
            .addSuperinterface(ParameterizedTypeName.get(ReactiveStackClassNames.REACTIVE_CONTROLLER_FIND_ALL_DELETED,
                idType, entityType, wire.responseType()))
            .addMethod(accessor("getReactiveInputPortRestoreById", SERVICE_FIELD,
                ParameterizedTypeName.get(ReactiveStackClassNames.REACTIVE_INPUT_PORT_RESTORE_BY_ID, idType)))
            .addMethod(accessor("getReactiveInputPortFindAllDeleted", SERVICE_FIELD,
                ParameterizedTypeName.get(ReactiveStackClassNames.REACTIVE_INPUT_PORT_FIND_ALL_DELETED, idType,
                    entityType)))
            .addMethod(wire.responseMapper("findAllDeletedResponseMapper"));
    }

    private static MethodSpec accessor(final String name, final String field, final TypeName returnType) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(returnType)
            .addStatement(RETURN_FIELD, field)
            .build();
    }
}

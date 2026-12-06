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

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.FilteredUpdateMethods;

/**
 * The reactive predicate-driven writes ({@code UPDATE_FILTERED}, {@code PATCH_FILTERED},
 * {@code DELETE_FILTERED} and {@code DELETE_ALL}) as the reactive stack emits them.
 *
 * <p>
 * Each one rides on the entity's own filtered find and the single-row write of the same kind: the service
 * implements the filtered mixin over its own {@code findAll}, {@code updateById}, {@code applyPatchById} or
 * {@code deleteById}, so each is only offered when those are exposed ({@link ReactiveBulkPrecondition} reports
 * the combination otherwise). The controllers serve the same routes and wire contract as the blocking ones.
 * </p>
 *
 * {@snippet :
 *
 * if (ReactiveFilteredBulk.deleteOffered(metadata, bulkConfig)) {
 *
 *     // implement ReactiveServiceDeleteFiltered / ReactiveControllerDeleteFiltered
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveBulkOperations
 * @since  0.9.0
 */
final class ReactiveFilteredBulk {

    private ReactiveFilteredBulk() {

        // Not instantiable
    }

    /**
     * Whether the entity gets a reactive predicate-driven replace.
     *
     * @param  metadata the entity.
     * @param  bulk     the resolved {@code @Bulk} block.
     * @return          {@code true} when {@code UPDATE_FILTERED} is requested and the entity can serve it.
     */
    static boolean updateOffered(final EntityMetadata metadata, final BulkConfig bulk) {

        return bulk.operations().contains(BulkOperation.UPDATE_FILTERED)
            && metadata.operations().hasUpdateById()
            && metadata.operations().hasFindAll();
    }

    /**
     * Whether the entity gets a reactive predicate-driven patch.
     *
     * @param  metadata the entity.
     * @param  bulk     the resolved {@code @Bulk} block.
     * @return          {@code true} when {@code PATCH_FILTERED} is requested and the entity can serve it.
     */
    static boolean patchOffered(final EntityMetadata metadata, final BulkConfig bulk) {

        return bulk.operations().contains(BulkOperation.PATCH_FILTERED)
            && metadata.operations().hasPatchById()
            && metadata.operations().hasFindAll();
    }

    /**
     * Whether the entity gets a reactive predicate-driven delete (which {@code DELETE_ALL} also asks for).
     *
     * @param  metadata the entity.
     * @param  bulk     the resolved {@code @Bulk} block.
     * @return          {@code true} when a filtered delete is requested and the entity can serve it.
     */
    static boolean deleteOffered(final EntityMetadata metadata, final BulkConfig bulk) {

        return bulk.operations().contains(BulkOperation.DELETE_FILTERED)
            && metadata.operations().hasDeleteById()
            && metadata.operations().hasFindAll();
    }

    /**
     * Whether the entity gets any reactive predicate-driven write.
     *
     * @param  metadata the entity.
     * @param  bulk     the resolved {@code @Bulk} block.
     * @return          {@code true} when at least one is generated.
     */
    static boolean anyOffered(final EntityMetadata metadata, final BulkConfig bulk) {

        return updateOffered(metadata, bulk) || patchOffered(metadata, bulk) || deleteOffered(metadata, bulk);
    }

    /**
     * Adds the service interfaces, and the two replacement rebuilds, of the offered predicate-driven writes.
     *
     * @param builder  the service under construction.
     * @param metadata the entity.
     * @param bulk     the resolved {@code @Bulk} block.
     * @param idType   the boxed id type.
     * @param entity   the entity type.
     */
    static void addServiceSurface(
        final TypeSpec.Builder builder, final EntityMetadata metadata, final BulkConfig bulk, final TypeName idType,
        final ClassName entity) {

        if (updateOffered(metadata, bulk)) {

            builder.addSuperinterface(ParameterizedTypeName
                .get(owned(metadata, ReactiveStackClassNames.REACTIVE_SERVICE_UPDATE_FILTERED_OWNED,
                    ReactiveStackClassNames.REACTIVE_SERVICE_UPDATE_FILTERED), idType, entity));
            builder.addMethod(asClassMethod(FilteredUpdateMethods.rebuildWithIdentity(metadata)));
            builder.addMethod(asClassMethod(FilteredUpdateMethods.mergeKeepingMissing(metadata)));
        }

        if (patchOffered(metadata, bulk)) {

            builder.addSuperinterface(
                ParameterizedTypeName.get(owned(metadata, ReactiveStackClassNames.REACTIVE_SERVICE_PATCH_FILTERED_OWNED,
                    ReactiveStackClassNames.REACTIVE_SERVICE_PATCH_FILTERED), idType, entity));
        }

        if (deleteOffered(metadata, bulk)) {

            builder.addSuperinterface(ParameterizedTypeName
                .get(owned(metadata, ReactiveStackClassNames.REACTIVE_SERVICE_DELETE_FILTERED_OWNED,
                    ReactiveStackClassNames.REACTIVE_SERVICE_DELETE_FILTERED), idType, entity));
        }
    }

    /**
     * Adds the controller interfaces and service accessors of the offered predicate-driven writes.
     *
     * @param builder  the controller under construction.
     * @param metadata the entity.
     * @param bulk     the resolved {@code @Bulk} block.
     * @param idType   the boxed id type.
     * @param entity   the entity type.
     * @param wire     the request and response types the controller binds.
     */
    static void addControllerSurface(
        final TypeSpec.Builder builder, final EntityMetadata metadata, final BulkConfig bulk, final TypeName idType,
        final ClassName entity, final ReactiveWireBinding wire) {

        final ClassName filter = DomainTypes.filterRequestOf(metadata);

        if (updateOffered(metadata, bulk)) {

            builder.addSuperinterface(
                ParameterizedTypeName.get(ReactiveStackClassNames.REACTIVE_CONTROLLER_UPDATE_FILTERED, filter, idType,
                    wire.requestType(), entity));
            builder.addMethod(serviceAccessor("getReactiveInputPortUpdateFiltered", ParameterizedTypeName
                .get(ReactiveStackClassNames.REACTIVE_INPUT_PORT_UPDATE_FILTERED, idType, entity)));
        }

        if (patchOffered(metadata, bulk)) {

            builder.addSuperinterface(ParameterizedTypeName
                .get(ReactiveStackClassNames.REACTIVE_CONTROLLER_PATCH_FILTERED, filter, idType, entity));
            builder.addMethod(serviceAccessor("getReactiveInputPortPatchFiltered",
                ParameterizedTypeName.get(ReactiveStackClassNames.REACTIVE_INPUT_PORT_PATCH_FILTERED, idType, entity)));
        }

        if (deleteOffered(metadata, bulk)) {

            builder.addSuperinterface(
                ParameterizedTypeName.get(ReactiveStackClassNames.REACTIVE_CONTROLLER_DELETE_FILTERED, filter, idType));
            builder.addMethod(serviceAccessor("getReactiveInputPortDeleteFiltered",
                ParameterizedTypeName.get(ReactiveStackClassNames.REACTIVE_INPUT_PORT_DELETE_FILTERED, idType)));

            if (bulk.operations().contains(BulkOperation.DELETE_ALL)) {

                builder.addMethod(MethodSpec.methodBuilder("unfilteredDeleteOperation")
                    .addAnnotation(Override.class)
                    .addModifiers(Modifier.PUBLIC)
                    .returns(BulkOperation.class)
                    .addStatement("return $T.$L", BulkOperation.class, BulkOperation.DELETE_ALL.name())
                    .build());
            }
        }
    }

    // The mixin the JPA repository implements declares the rebuilds as defaults; the reactive service is a
    // class, so the same bodies become ordinary public overrides.
    private static MethodSpec asClassMethod(final MethodSpec method) {

        final MethodSpec.Builder converted = method.toBuilder();
        converted.modifiers.clear();
        return converted.addModifiers(Modifier.PUBLIC).build();
    }

    private static MethodSpec serviceAccessor(final String name, final TypeName returnType) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(returnType)
            .addStatement("return service")
            .build();
    }

    private static ClassName owned(final EntityMetadata metadata, final ClassName ownedType, final ClassName plain) {

        if (metadata.owned()) {

            return ownedType;
        }
        return plain;
    }
}

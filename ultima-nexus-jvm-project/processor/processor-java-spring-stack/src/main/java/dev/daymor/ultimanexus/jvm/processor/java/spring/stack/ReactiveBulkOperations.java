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

import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import com.squareup.javapoet.WildcardTypeName;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.ValidationGroupsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.RequestBodyValidation;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringWebClassNames;

/**
 * The reactive bulk replace, patch and delete ({@code UPDATE_ALL}, {@code PATCH_ALL}, {@code DELETE_ALL_BY_ID})
 * as the reactive stack emits them, next to the bulk create of {@link ReactiveBulkSaveAll}.
 *
 * <p>
 * Each operation rides on the single-row write of the same name: the service implements the bulk mixin over its
 * own {@code updateById}, {@code applyPatchById} or {@code deleteById}, so it is only offered when that
 * single-row write is exposed ({@link ReactiveBulkPrecondition} reports the combination otherwise). The
 * controllers serve the same {@code /bulk} routes and wire contract as the blocking ones, and read the acting
 * scope themselves, so an owned entity needs only the scope-narrowing service variant.
 * </p>
 *
 * {@snippet :
 *
 * if (ReactiveBulkOperations.replaceOffered(metadata, bulkConfig)) {
 *
 *     // implement ReactiveServiceUpdateAll / ReactiveControllerUpdateAll
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveBulkSaveAll
 * @since  0.9.0
 */
final class ReactiveBulkOperations {

    /** The statement assigning a constructor parameter to its field. */
    private static final String ASSIGN_FIELD = "this.$N = $N";

    /** The field holding the patch content-type negotiator. */
    private static final String NEGOTIATOR_FIELD = "patchContentTypeNegotiator";

    /** The field holding the patch body deserializer. */
    private static final String DESERIALIZER_FIELD = "bodyDeserializer";

    /** The field holding the bulk patch envelope parser. */
    private static final String PARSER_FIELD = "bulkRequestParser";

    /** The field holding the conversion service. */
    private static final String CONVERSION_FIELD = "conversionService";

    /** The collaborators a bulk patch controller injects beyond the shared bulk ones. */
    private static final String[] PATCH_FIELDS = {
        NEGOTIATOR_FIELD, DESERIALIZER_FIELD, PARSER_FIELD, CONVERSION_FIELD
    };

    /** The package of Spring's request-binding annotations. */
    private static final String WEB_BIND = "org.springframework.web.bind.annotation";

    private ReactiveBulkOperations() {

        // Not instantiable
    }

    /**
     * Whether the entity gets a reactive bulk replace.
     *
     * @param  metadata the entity.
     * @param  bulk     the resolved {@code @Bulk} block.
     * @return          {@code true} when {@code UPDATE_ALL} is requested and the entity exposes a replace.
     */
    static boolean replaceOffered(final EntityMetadata metadata, final BulkConfig bulk) {

        return bulk.operations().contains(BulkOperation.UPDATE_ALL) && metadata.operations().hasUpdateById();
    }

    /**
     * Whether the entity gets a reactive bulk patch.
     *
     * @param  metadata the entity.
     * @param  bulk     the resolved {@code @Bulk} block.
     * @return          {@code true} when {@code PATCH_ALL} is requested and the entity exposes a patch.
     */
    static boolean patchOffered(final EntityMetadata metadata, final BulkConfig bulk) {

        return bulk.operations().contains(BulkOperation.PATCH_ALL) && metadata.operations().hasPatchById();
    }

    /**
     * Whether the entity gets a reactive bulk delete.
     *
     * @param  metadata the entity.
     * @param  bulk     the resolved {@code @Bulk} block.
     * @return          {@code true} when {@code DELETE_ALL_BY_ID} is requested and the entity exposes a delete.
     */
    static boolean deleteOffered(final EntityMetadata metadata, final BulkConfig bulk) {

        return bulk.operations().contains(BulkOperation.DELETE_ALL_BY_ID) && metadata.operations().hasDeleteById();
    }

    /**
     * Whether the entity gets any reactive bulk operation, which is what makes its controller take the bulk
     * collaborators.
     *
     * @param  metadata the entity.
     * @param  bulk     the resolved {@code @Bulk} block.
     * @return          {@code true} when at least one bulk operation is generated.
     */
    static boolean anyOffered(final EntityMetadata metadata, final BulkConfig bulk) {

        return ReactiveBulkSaveAll.offered(metadata, bulk)
            || replaceOffered(metadata, bulk)
            || patchOffered(metadata, bulk)
            || deleteOffered(metadata, bulk)
            || ReactiveFilteredBulk.anyOffered(metadata, bulk);
    }

    /**
     * Adds the service interfaces of the offered replace, patch and delete operations.
     *
     * @param builder  the service under construction.
     * @param metadata the entity.
     * @param bulk     the resolved {@code @Bulk} block.
     * @param idType   the boxed id type.
     * @param entity   the entity type.
     */
    static void addServiceSuperInterfaces(
        final TypeSpec.Builder builder, final EntityMetadata metadata, final BulkConfig bulk, final TypeName idType,
        final ClassName entity) {

        if (replaceOffered(metadata, bulk)) {

            builder.addSuperinterface(
                ParameterizedTypeName.get(owned(metadata, ReactiveStackClassNames.REACTIVE_SERVICE_UPDATE_ALL_OWNED,
                    ReactiveStackClassNames.REACTIVE_SERVICE_UPDATE_ALL), idType, entity));
        }

        ReactiveFilteredBulk.addServiceSurface(builder, metadata, bulk, idType, entity);

        if (patchOffered(metadata, bulk)) {

            builder.addSuperinterface(
                ParameterizedTypeName.get(owned(metadata, ReactiveStackClassNames.REACTIVE_SERVICE_PATCH_ALL_OWNED,
                    ReactiveStackClassNames.REACTIVE_SERVICE_PATCH_ALL), idType, entity));
        }

        if (deleteOffered(metadata, bulk)) {

            builder.addSuperinterface(ParameterizedTypeName
                .get(owned(metadata, ReactiveStackClassNames.REACTIVE_SERVICE_DELETE_ALL_BY_ID_OWNED,
                    ReactiveStackClassNames.REACTIVE_SERVICE_DELETE_ALL_BY_ID), idType, entity));
        }
    }

    /**
     * Adds the fields the bulk patch controller injects beyond the shared bulk collaborators.
     *
     * @param builder  the controller under construction.
     * @param metadata the entity.
     * @param bulk     the resolved {@code @Bulk} block.
     */
    static void addPatchFields(final TypeSpec.Builder builder, final EntityMetadata metadata, final BulkConfig bulk) {

        if (!patchOffered(metadata, bulk)) {

            return;
        }
        final ClassName[] types = patchTypes();

        for (int index = 0; index < PATCH_FIELDS.length; index++) {

            builder.addField(
                FieldSpec.builder(types[index], PATCH_FIELDS[index], Modifier.PRIVATE, Modifier.FINAL).build());
        }
    }

    /**
     * Adds the bulk patch collaborators as constructor parameters and assigns them.
     *
     * @param constructor the constructor under construction.
     * @param metadata    the entity.
     * @param bulk        the resolved {@code @Bulk} block.
     */
    static void addPatchConstructorParameters(
        final MethodSpec.Builder constructor, final EntityMetadata metadata, final BulkConfig bulk) {

        if (!patchOffered(metadata, bulk)) {

            return;
        }
        final ClassName[] types = patchTypes();

        for (int index = 0; index < PATCH_FIELDS.length; index++) {

            constructor.addParameter(ParameterSpec.builder(types[index], PATCH_FIELDS[index], Modifier.FINAL).build())
                .addStatement(ASSIGN_FIELD, PATCH_FIELDS[index], PATCH_FIELDS[index]);
        }
    }

    /**
     * Adds the controller interfaces and accessors of the offered replace, patch and delete operations.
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

        ReactiveFilteredBulk.addControllerSurface(builder, metadata, bulk, idType, entity, wire);

        if (replaceOffered(metadata, bulk)) {

            builder.addSuperinterface(ParameterizedTypeName.get(ReactiveStackClassNames.REACTIVE_CONTROLLER_UPDATE_ALL,
                idType, wire.requestType(), entity, wire.responseType()));
            builder.addMethod(serviceAccessor("getReactiveInputPortUpdateAll",
                ParameterizedTypeName.get(ReactiveStackClassNames.REACTIVE_INPUT_PORT_UPDATE_ALL, idType, entity)));
        }

        if (patchOffered(metadata, bulk)) {

            builder.addSuperinterface(ParameterizedTypeName.get(ReactiveStackClassNames.REACTIVE_CONTROLLER_PATCH_ALL,
                idType, entity, wire.responseType()));
            builder.addMethod(serviceAccessor("getReactiveInputPortPatchAll",
                ParameterizedTypeName.get(ReactiveStackClassNames.REACTIVE_INPUT_PORT_PATCH_ALL, idType, entity)));
            addPatchAccessors(builder, idType);
        }

        if (deleteOffered(metadata, bulk)) {

            builder.addSuperinterface(
                ParameterizedTypeName.get(ReactiveStackClassNames.REACTIVE_CONTROLLER_DELETE_ALL_BY_ID, idType));
            builder.addMethod(serviceAccessor("getReactiveInputPortDeleteAllById",
                ParameterizedTypeName.get(ReactiveStackClassNames.REACTIVE_INPUT_PORT_DELETE_ALL_BY_ID, idType)));
        }
    }

    /**
     * Re-declares the bulk create and bulk replace handlers with the entity's own validation groups.
     *
     * <p>
     * The framework handlers validate each item with the default group (plus the create group on a create); an
     * entity that declares groups for a create or a replace has them applied to the bulk items the same way
     * they are to a single write, by binding the envelope under the entity's groups.
     * </p>
     *
     * @param builder  the controller under construction.
     * @param metadata the entity, carrying its resolved validation groups.
     * @param bulk     the resolved {@code @Bulk} block.
     * @param wire     the request type the controller binds.
     */
    static void addGroupedOverrides(
        final TypeSpec.Builder builder, final EntityMetadata metadata, final BulkConfig bulk,
        final ReactiveWireBinding wire) {

        final ValidationGroupsConfig groups = metadata.dtoContext().validationGroups();

        if (ReactiveBulkSaveAll.offered(metadata, bulk) && !groups.create().isEmpty()) {

            builder.addMethod(groupedOverride("saveAll",
                owned(metadata, ReactiveStackClassNames.REACTIVE_CONTROLLER_SAVE_ALL_OWNED,
                    ReactiveStackClassNames.REACTIVE_CONTROLLER_SAVE_ALL),
                wire.requestType(), RequestBodyValidation.createAnnotationFor(metadata)));
        }

        if (replaceOffered(metadata, bulk) && !groups.replace().isEmpty()) {

            builder.addMethod(groupedOverride("updateAll", ReactiveStackClassNames.REACTIVE_CONTROLLER_UPDATE_ALL,
                wire.requestType(), RequestBodyValidation.annotationFor(metadata)));
        }
    }

    private static MethodSpec groupedOverride(
        final String method, final ClassName controller, final TypeName requestType, final AnnotationSpec validation) {

        final ParameterSpec request = ParameterSpec
            .builder(ParameterizedTypeName.get(SpringClassNames.BULK_REQUEST, requestType), "request", Modifier.FINAL)
            .addAnnotation(validation)
            .addAnnotation(SpringWebClassNames.REQUEST_BODY)
            .build();
        final ParameterSpec prefer = ParameterSpec
            .builder(ParameterizedTypeName.get(ClassName.get(List.class), ClassName.get(String.class)), "preferHeaders",
                Modifier.FINAL)
            .addAnnotation(AnnotationSpec.builder(ClassName.get(WEB_BIND, "RequestHeader"))
                .addMember("value", "$S", "Prefer")
                .addMember("required", "$L", false)
                .build())
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .build();
        final ParameterSpec queryParams
            = ParameterSpec.builder(SpringClassNames.BULK_QUERY_PARAMS, "queryParams", Modifier.FINAL)
                .addAnnotation(ClassName.get(WEB_BIND, "ModelAttribute"))
                .build();

        return MethodSpec.methodBuilder(method)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(ReactorClassNames.MONO,
                ParameterizedTypeName.get(SpringClassNames.RESPONSE_ENTITY, WildcardTypeName.subtypeOf(Object.class))))
            .addParameter(request)
            .addParameter(prefer)
            .addParameter(queryParams)
            .addStatement("return $T.super.$N($N, $N, $N)", controller, method, request, prefer, queryParams)
            .build();
    }

    private static void addPatchAccessors(final TypeSpec.Builder builder, final TypeName idType) {

        final ClassName[] types = patchTypes();
        final String[] names = {
            "getPatchContentTypeNegotiator", "getBodyDeserializer", "getBulkRequestParser", "getConversionService"
        };

        for (int index = 0; index < names.length; index++) {

            builder.addMethod(fieldGetter(names[index], types[index], PATCH_FIELDS[index]));
        }
        builder.addMethod(MethodSpec.methodBuilder("getIdAdaptedType")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(ClassName.get(Class.class), idType))
            .addStatement("return $T.class", idType)
            .build());
    }

    private static MethodSpec fieldGetter(final String name, final TypeName returnType, final String field) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(returnType)
            .addStatement("return $N", field)
            .build();
    }

    private static MethodSpec serviceAccessor(final String name, final TypeName returnType) {

        return fieldGetter(name, returnType, "service");
    }

    private static ClassName owned(final EntityMetadata metadata, final ClassName ownedType, final ClassName plain) {

        if (metadata.owned()) {

            return ownedType;
        }
        return plain;
    }

    private static ClassName[] patchTypes() {

        return new ClassName[] {
            SpringClassNames.PATCH_CONTENT_TYPE_NEGOTIATOR, SpringClassNames.BODY_DESERIALIZER,
            SpringClassNames.BULK_REQUEST_PARSER, SpringClassNames.CONVERSION_SERVICE
        };
    }
}

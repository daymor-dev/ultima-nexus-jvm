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

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;

/**
 * Code-generation helper that emits the bulk and filtered-write
 * superinterfaces and accessor / pipeline methods on a generated
 * {@code {Entity}InputAdapter}.
 *
 * <p>
 * The envelope-bulk surface ({@code SAVE_ALL} / {@code UPDATE_ALL} /
 * {@code PATCH_ALL} / {@code DELETE_ALL_BY_ID}) and the
 * predicate-driven filtered-write surface ({@code UPDATE_FILTERED} /
 * {@code PATCH_FILTERED} / {@code DELETE_FILTERED}) adapters shape
 * their result into a {@code BulkResponseBody} — the HTTP-response
 * transport (status code, {@code Prefer: return=…} body
 * representation) is the controller's concern, done via
 * {@code BulkControllerSupport.bodyDrivenResponse} /
 * {@code filteredResponse}. So this helper emits the input-port
 * getters, the input pipelines (identity where the inbound type
 * equals the model type; a typed-filter fold for the filtered-write
 * surface) and the {@code BulkResponseBody} output pipelines.
 * Centralising the emission here keeps
 * {@code InputAdapterClassGenerator} focused on the single-row CRUD
 * surface and under the method-count cap.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    InputAdapterClassGenerator
 * @since  0.9.0
 */
final class BulkInputAdapterSupport {

    /** The JavaPoet identity return statement. */
    private static final String IDENTITY_RETURN = "return $T.identity()";

    /** The JavaPoet return-field statement template. */
    private static final String RETURN_FIELD = "return $N";

    /**
     * JavaPoet statement template for the wire-to-domain
     * {@code BulkRequest.map(...)} pipeline emitted when the DTO
     * topology is non-{@code SAME} (SINGLE or SPLIT modes).
     */
    private static final String MAP_REQUEST_TO_DOMAIN = "return $T.from(req -> req.map($N::toDomain))";

    /** The entity metadata. */
    private final EntityMetadata metadata;

    /** The resolved bulk configuration. */
    private final BulkConfig bulkConfig;

    /** The injected Domain↔Dto mapper field name, used when the DTO topology requires wire-to-domain mapping. */
    private final String dtoMapperField;

    /**
     * Creates a new bulk input-adapter support.
     *
     * @param metadata       the entity metadata.
     * @param bulkConfig     the resolved bulk configuration.
     * @param dtoMapperField the injected Domain↔Dto mapper field
     *                       name (typically {@code dtoMapper});
     *                       only read when the DTO topology is
     *                       non-{@code SAME}.
     */
    BulkInputAdapterSupport(final EntityMetadata metadata, final BulkConfig bulkConfig, final String dtoMapperField) {

        this.metadata = metadata;
        this.bulkConfig = bulkConfig;
        this.dtoMapperField = dtoMapperField;
    }

    /**
     * Adds the envelope-bulk and filtered-write superinterfaces to
     * the generated input-adapter class builder.
     *
     * @param builder                the input-adapter class builder.
     * @param typedFilterRequestType the per-entity typed
     *                               filter-request record type
     *                               ({@code F} binding for the
     *                               filtered-write contracts).
     */
    void addSuperInterfaces(final TypeSpec.Builder builder, final ClassName typedFilterRequestType) {

        final ClassName domainType = DomainTypes.domainOf(metadata);
        final ClassName requestType = DomainTypes.requestOf(metadata);
        final TypeName boxedId = metadata.boxedIdType();

        if (bulkConfig.operations().contains(BulkOperation.SAVE_ALL)) {

            builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.INPUT_ADAPTER_SAVE_ALL, boxedId,
                boxedId, requestType, domainType, SpringClassNames.BULK_RESPONSE_BODY));
        }

        if (bulkConfig.operations().contains(BulkOperation.UPDATE_ALL)) {

            builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.INPUT_ADAPTER_UPDATE_ALL, boxedId,
                boxedId, requestType, domainType, SpringClassNames.BULK_RESPONSE_BODY));
        }

        if (bulkConfig.operations().contains(BulkOperation.PATCH_ALL)) {

            builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.INPUT_ADAPTER_PATCH_ALL, boxedId,
                boxedId, domainType, SpringClassNames.BULK_RESPONSE_BODY));
        }

        if (bulkConfig.operations().contains(BulkOperation.DELETE_ALL_BY_ID)) {

            builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.INPUT_ADAPTER_DELETE_ALL_BY_ID,
                boxedId, boxedId, SpringClassNames.BULK_RESPONSE_BODY));
        }

        if (bulkConfig.operations().contains(BulkOperation.UPDATE_FILTERED)) {

            builder.addSuperinterface(
                ParameterizedTypeName.get(SpringClassNames.INPUT_ADAPTER_UPDATE_FILTERED, typedFilterRequestType,
                    boxedId, boxedId, requestType, domainType, SpringClassNames.BULK_RESPONSE_BODY));
        }

        if (bulkConfig.operations().contains(BulkOperation.PATCH_FILTERED)) {

            builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.INPUT_ADAPTER_PATCH_FILTERED,
                typedFilterRequestType, boxedId, boxedId, domainType, SpringClassNames.BULK_RESPONSE_BODY));
        }

        if (bulkConfig.operations().contains(BulkOperation.DELETE_FILTERED)) {

            builder.addSuperinterface(ParameterizedTypeName.get(SpringClassNames.INPUT_ADAPTER_DELETE_FILTERED,
                typedFilterRequestType, boxedId, boxedId, SpringClassNames.BULK_RESPONSE_BODY));
        }
    }

    /**
     * Adds the envelope-bulk and filtered-write accessor and
     * pipeline methods to the generated input-adapter class builder.
     *
     * @param builder                the input-adapter class builder.
     * @param svcField               the injected {@code {Entity}Service}
     *                               field name (the bulk/filtered input
     *                               ports).
     * @param applierField           the injected {@code {Entity}PatchApplier}
     *                               field name, or empty when the entity has
     *                               no PATCH surface.
     * @param hasPatchById           whether the single-row PATCH
     *                               surface is enabled (so
     *                               {@code getPatchApplier()} has
     *                               already been emitted by the
     *                               multi-strategy accessors and must
     *                               not be re-emitted for
     *                               {@code PATCH_ALL}).
     * @param typedFilterRequestType the per-entity typed filter-request
     *                               record type, used to emit the
     *                               filtered-write input pipelines
     *                               (typed record -> framework
     *                               {@code FilterRequest}).
     */
    void addAdapterMethods(
        final TypeSpec.Builder builder, final String svcField, final String applierField, final boolean hasPatchById,
        final ClassName typedFilterRequestType) {

        addEnvelopeBulkAdapterMethods(builder, svcField, applierField, hasPatchById);
        addFilteredWriteAdapterMethods(builder, svcField, typedFilterRequestType);
    }

    private void addEnvelopeBulkAdapterMethods(
        final TypeSpec.Builder builder, final String svcField, final String applierField, final boolean hasPatchById) {

        final ClassName domainType = DomainTypes.domainOf(metadata);
        final TypeName boxedId = metadata.boxedIdType();

        if (bulkConfig.operations().contains(BulkOperation.SAVE_ALL)) {

            builder.addMethod(inputPortGetter("getInputPortSaveAll",
                ParameterizedTypeName.get(SpringClassNames.INPUT_PORT_SAVE_ALL, boxedId, domainType), svcField));
            builder.addMethod(bulkRequestInputAdapter("saveAllInputAdapters"));
            builder.addMethod(responseBodyIdentityAdapter("saveAllOutputAdapters"));
        }

        if (bulkConfig.operations().contains(BulkOperation.UPDATE_ALL)) {

            builder.addMethod(inputPortGetter("getInputPortUpdateAll",
                ParameterizedTypeName.get(SpringClassNames.INPUT_PORT_UPDATE_ALL, boxedId, domainType), svcField));
            builder.addMethod(bulkRequestInputAdapter("updateAllInputAdapters"));
            builder.addMethod(responseBodyIdentityAdapter("updateAllOutputAdapters"));
        }

        if (bulkConfig.operations().contains(BulkOperation.PATCH_ALL)) {

            builder.addMethod(inputPortGetter("getInputPortPatchAll",
                ParameterizedTypeName.get(SpringClassNames.INPUT_PORT_PATCH_ALL, boxedId, domainType), svcField));

            if (!hasPatchById) {

                builder.addMethod(MethodSpec.methodBuilder("getPatchApplier")
                    .addAnnotation(Override.class)
                    .addModifiers(Modifier.PUBLIC)
                    .returns(ParameterizedTypeName.get(SpringClassNames.PATCH_APPLIER, domainType))
                    .addStatement(RETURN_FIELD, applierField)
                    .build());
            }
            builder.addMethod(responseBodyIdentityAdapter("patchAllOutputAdapters"));
        }

        if (bulkConfig.operations().contains(BulkOperation.DELETE_ALL_BY_ID)) {

            builder.addMethod(inputPortGetter("getInputPortDeleteAllById",
                ParameterizedTypeName.get(SpringClassNames.INPUT_PORT_DELETE_ALL_BY_ID, boxedId), svcField));
            builder.addMethod(responseBodyIdentityAdapter("deleteAllByIdOutputAdapters"));
        }
    }

    private void addFilteredWriteAdapterMethods(
        final TypeSpec.Builder builder, final String svcField, final ClassName typedFilterRequestType) {

        final ClassName domainType = DomainTypes.domainOf(metadata);
        final TypeName boxedId = metadata.boxedIdType();

        if (bulkConfig.operations().contains(BulkOperation.UPDATE_FILTERED)) {

            builder.addMethod(inputPortGetter("getInputPortUpdateFiltered",
                ParameterizedTypeName.get(SpringClassNames.INPUT_PORT_UPDATE_FILTERED, boxedId, domainType), svcField));
            builder.addMethod(updateFilteredInputAdapter());
            builder.addMethod(responseBodyIdentityAdapter("updateFilteredOutputAdapters"));
        }

        if (bulkConfig.operations().contains(BulkOperation.PATCH_FILTERED)) {

            builder.addMethod(inputPortGetter("getInputPortPatchFiltered",
                ParameterizedTypeName.get(SpringClassNames.INPUT_PORT_PATCH_FILTERED, boxedId, domainType), svcField));
            builder.addMethod(filterFoldAdapter("patchFilteredInputAdapters", typedFilterRequestType));
            builder.addMethod(responseBodyIdentityAdapter("patchFilteredOutputAdapters"));
        }

        if (bulkConfig.operations().contains(BulkOperation.DELETE_FILTERED)) {

            builder.addMethod(inputPortGetter("getInputPortDeleteFiltered",
                ParameterizedTypeName.get(SpringClassNames.INPUT_PORT_DELETE_FILTERED, boxedId), svcField));
            builder.addMethod(filterFoldAdapter("deleteFilteredInputAdapters", typedFilterRequestType));
            builder.addMethod(responseBodyIdentityAdapter("deleteFilteredOutputAdapters"));
        }
    }

    private static MethodSpec filterFoldAdapter(final String methodName, final ClassName typedFilterRequestType) {

        return filterFoldAdapter(methodName, typedFilterRequestType, SpringClassNames.BULK_RESPONSE_BODY);
    }

    static MethodSpec filterFoldAdapter(
        final String methodName, final ClassName typedFilterRequestType, final TypeName stopType) {

        return MethodSpec.methodBuilder(methodName)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.ADAPTABLE, typedFilterRequestType,
                SpringClassNames.FILTER_REQUEST, stopType))
            .addStatement("return $T.from($T::toFilterRequest)", SpringClassNames.ADAPTABLE, typedFilterRequestType)
            .build();
    }

    private static MethodSpec responseBodyIdentityAdapter(final String methodName) {

        return MethodSpec.methodBuilder(methodName)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.ADAPTABLE, SpringClassNames.BULK_RESPONSE_BODY,
                SpringClassNames.BULK_RESPONSE_BODY, SpringClassNames.BULK_RESPONSE_BODY))
            .addStatement(IDENTITY_RETURN, SpringClassNames.ADAPTABLE)
            .build();
    }

    private MethodSpec inputPortGetter(
        final String methodName, final ParameterizedTypeName returnType, final String fieldName) {

        return MethodSpec.methodBuilder(methodName)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(returnType)
            .addStatement(RETURN_FIELD, fieldName)
            .build();
    }

    private MethodSpec updateFilteredInputAdapter() {

        final ClassName domainType = DomainTypes.domainOf(metadata);
        final ClassName requestType = DomainTypes.requestOf(metadata);
        final MethodSpec.Builder method = MethodSpec.methodBuilder("updateFilteredInputAdapters")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.ADAPTABLE, requestType, domainType,
                SpringClassNames.BULK_RESPONSE_BODY));

        if (metadata.naming().dtoTypology().isSame()) {

            method.addStatement(IDENTITY_RETURN, SpringClassNames.ADAPTABLE);
        } else {

            method.addStatement("return $T.from($N::toDomain)", SpringClassNames.ADAPTABLE, dtoMapperField);
        }
        return method.build();
    }

    private MethodSpec bulkRequestInputAdapter(final String methodName) {

        final ClassName domainType = DomainTypes.domainOf(metadata);
        final ClassName requestType = DomainTypes.requestOf(metadata);
        final ParameterizedTypeName bulkRequestOfRequest
            = ParameterizedTypeName.get(SpringClassNames.BULK_REQUEST, requestType);
        final ParameterizedTypeName bulkRequestOfDomain
            = ParameterizedTypeName.get(SpringClassNames.BULK_REQUEST, domainType);
        final MethodSpec.Builder method = MethodSpec.methodBuilder(methodName)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.ADAPTABLE, bulkRequestOfRequest, bulkRequestOfDomain,
                SpringClassNames.BULK_RESPONSE_BODY));

        if (metadata.naming().dtoTypology().isSame()) {

            method.addStatement(IDENTITY_RETURN, SpringClassNames.ADAPTABLE);
        } else {

            method.addStatement(MAP_REQUEST_TO_DOMAIN, SpringClassNames.ADAPTABLE, dtoMapperField);
        }
        return method.build();
    }
}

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

import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import com.squareup.javapoet.WildcardTypeName;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;

/**
 * The bulk and filtered-write surface of a generated output port: the {@code OutputPort*All} and
 * {@code OutputPort*Filtered} interfaces the port implements for the operations an entity's bulk configuration
 * declares, and the adapter methods delegating each to the generated repository.
 *
 * {@snippet :
 *
 * OutputPortBulkDelegation bulk = new OutputPortBulkDelegation(metadata, bulkConfig, references);
 * bulk.addSuperInterfaces(superInterfaces);
 * bulk.addDelegationMethods(adapter, "repository");
 * }
 *
 * @author Malcolm Rozé
 * @see    OutputPortClassGenerator
 * @since  0.9.0
 */
final class OutputPortBulkDelegation {

    /** The parameter name for the item list in the envelope-bulk save and update delegations. */
    private static final String ITEMS_PARAM = "items";

    /** The parameter name for the filter argument. */
    private static final String FILTER_PARAM = "filter";

    /** The parameter name for the bulk-limits argument. */
    private static final String LIMITS_PARAM = "limits";

    /** The entity the port persists. */
    private final EntityMetadata metadata;

    /** The bulk operations the entity declares. */
    private final BulkConfig bulkConfig;

    /** Resolves the to-one references a written entity names by id to the managed rows. */
    private final JpaReferenceWrites references;

    /**
     * Creates the bulk surface of one entity's port.
     *
     * @param entity     the entity the port persists.
     * @param bulk       the bulk operations the entity declares.
     * @param referenced resolves the to-one references a written entity names by id.
     */
    OutputPortBulkDelegation(final EntityMetadata entity, final BulkConfig bulk, final JpaReferenceWrites referenced) {

        this.metadata = entity;
        this.bulkConfig = bulk;
        this.references = referenced;
    }

    /**
     * Adds the bulk and filtered-write interfaces the port implements.
     *
     * @param superInterfaces the port's interfaces so far.
     */
    void addSuperInterfaces(final List<TypeName> superInterfaces) {

        addEnvelopeBulkSuperInterfaces(superInterfaces);
        addFilteredWriteSuperInterfaces(superInterfaces);
    }

    /**
     * Adds the adapter methods delegating the bulk and filtered writes to the repository.
     *
     * @param builder   the adapter.
     * @param repoField the repository field the adapter delegates to.
     */
    void addDelegationMethods(final TypeSpec.Builder builder, final String repoField) {

        addEnvelopeBulkDelegationMethods(builder, repoField);
        addFilteredWriteDelegationMethods(builder, repoField);
    }

    private void addEnvelopeBulkSuperInterfaces(final List<TypeName> superInterfaces) {

        if (bulkConfig.operations().contains(BulkOperation.SAVE_ALL)) {

            superInterfaces
                .add(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_SAVE_ALL, metadata.entityTypeName()));
        }

        if (bulkConfig.operations().contains(BulkOperation.UPDATE_ALL)) {

            superInterfaces.add(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_UPDATE_ALL,
                metadata.boxedIdType(), metadata.entityTypeName()));
        }

        if (bulkConfig.operations().contains(BulkOperation.PATCH_ALL)) {

            superInterfaces.add(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_PATCH_ALL,
                metadata.boxedIdType(), metadata.entityTypeName()));
        }

        if (bulkConfig.operations().contains(BulkOperation.DELETE_ALL_BY_ID)) {

            superInterfaces
                .add(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_DELETE_ALL_BY_ID, metadata.boxedIdType()));
        }
    }

    private void addFilteredWriteSuperInterfaces(final List<TypeName> superInterfaces) {

        if (bulkConfig.operations().contains(BulkOperation.UPDATE_FILTERED)) {

            superInterfaces.add(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_UPDATE_FILTERED,
                metadata.boxedIdType(), metadata.entityTypeName()));
        }

        if (bulkConfig.operations().contains(BulkOperation.PATCH_FILTERED)) {

            superInterfaces.add(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_PATCH_FILTERED,
                metadata.boxedIdType(), metadata.entityTypeName()));
        }

        if (bulkConfig.operations().contains(BulkOperation.DELETE_FILTERED)) {

            superInterfaces
                .add(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_DELETE_FILTERED, metadata.boxedIdType()));
        }
    }

    private void addEnvelopeBulkDelegationMethods(final TypeSpec.Builder builder, final String repoField) {

        if (bulkConfig.operations().contains(BulkOperation.SAVE_ALL)) {

            builder.addMethod(listBulkDelegation("saveAll", ITEMS_PARAM, repoField));
        }

        if (bulkConfig.operations().contains(BulkOperation.UPDATE_ALL)) {

            builder.addMethod(listBulkDelegation("updateAll", ITEMS_PARAM, repoField));
        }

        if (bulkConfig.operations().contains(BulkOperation.PATCH_ALL)) {

            builder.addMethod(listBulkDelegation("patchAll", "patchedEntities", repoField));
        }

        if (bulkConfig.operations().contains(BulkOperation.DELETE_ALL_BY_ID)) {

            builder.addMethod(MethodSpec.methodBuilder("deleteAllById")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .addParameter(ParameterSpec
                    .builder(ParameterizedTypeName.get(SpringClassNames.LIST, metadata.boxedIdType()), "ids")
                    .addModifiers(Modifier.FINAL)
                    .build())
                .addStatement("$N.deleteAllById(ids)", repoField)
                .build());
        }
    }

    private MethodSpec listBulkDelegation(final String methodName, final String paramName, final String repoField) {

        final TypeName entityType = metadata.entityTypeName();
        final ParameterizedTypeName listOfEntity = ParameterizedTypeName.get(SpringClassNames.LIST, entityType);
        final ParameterizedTypeName listOfWildcardEntity
            = ParameterizedTypeName.get(SpringClassNames.LIST, WildcardTypeName.subtypeOf(entityType));
        return MethodSpec.methodBuilder(methodName)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(listOfEntity)
            .addParameter(ParameterSpec.builder(listOfWildcardEntity, paramName).addModifiers(Modifier.FINAL).build())
            .addStatement("return $N.$N($L)", repoField, methodName, references.wrapEach(paramName))
            .build();
    }

    private void addFilteredWriteDelegationMethods(final TypeSpec.Builder builder, final String repoField) {

        if (bulkConfig.operations().contains(BulkOperation.UPDATE_FILTERED)) {

            builder.addMethod(MethodSpec.methodBuilder("updateAllFiltered")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(ParameterizedTypeName.get(SpringClassNames.BULK_RESULT, metadata.entityTypeName()))
                .addParameter(
                    ParameterSpec.builder(metadata.entityTypeName(), "template").addModifiers(Modifier.FINAL).build())
                .addParameter(ParameterSpec.builder(SpringClassNames.FILTER_REQUEST, FILTER_PARAM)
                    .addModifiers(Modifier.FINAL)
                    .build())
                .addParameter(ParameterSpec.builder(SpringClassNames.BULK_LIMITS, LIMITS_PARAM)
                    .addModifiers(Modifier.FINAL)
                    .build())
                .addStatement("return $N.updateAllFiltered(template, $N, $N)", repoField, FILTER_PARAM, LIMITS_PARAM)
                .build());
        }

        if (bulkConfig.operations().contains(BulkOperation.PATCH_FILTERED)) {

            builder.addMethod(MethodSpec.methodBuilder("patchAllFiltered")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(ParameterizedTypeName.get(SpringClassNames.BULK_RESULT, metadata.entityTypeName()))
                .addParameter(
                    ParameterSpec.builder(SpringClassNames.PATCH, "patch").addModifiers(Modifier.FINAL).build())
                .addParameter(ParameterSpec.builder(SpringClassNames.FILTER_REQUEST, FILTER_PARAM)
                    .addModifiers(Modifier.FINAL)
                    .build())
                .addParameter(ParameterSpec.builder(SpringClassNames.BULK_LIMITS, LIMITS_PARAM)
                    .addModifiers(Modifier.FINAL)
                    .build())
                .addStatement("return $N.patchAllFiltered(patch, $N, $N)", repoField, FILTER_PARAM, LIMITS_PARAM)
                .build());
        }

        if (bulkConfig.operations().contains(BulkOperation.DELETE_FILTERED)) {

            builder.addMethod(MethodSpec.methodBuilder("deleteAllFiltered")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(ParameterizedTypeName.get(SpringClassNames.BULK_RESULT, metadata.boxedIdType()))
                .addParameter(ParameterSpec.builder(SpringClassNames.FILTER_REQUEST, FILTER_PARAM)
                    .addModifiers(Modifier.FINAL)
                    .build())
                .addParameter(ParameterSpec.builder(SpringClassNames.BULK_LIMITS, LIMITS_PARAM)
                    .addModifiers(Modifier.FINAL)
                    .build())
                .addStatement("return $N.deleteAllFiltered($N, $N)", repoField, FILTER_PARAM, LIMITS_PARAM)
                .build());
        }
    }
}

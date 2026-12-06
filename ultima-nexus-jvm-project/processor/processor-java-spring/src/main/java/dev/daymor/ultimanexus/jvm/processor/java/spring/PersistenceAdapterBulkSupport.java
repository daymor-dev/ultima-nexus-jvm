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

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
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
 * Emits the filtered and bulk output-port superinterfaces and the
 * matching boundary-mapping delegation methods for a
 * {@code SINGLE} / {@code SPLIT}-mode persistence adapter.
 *
 * <p>
 * The persistence adapter implements every framework output port
 * parameterised on the application-layer domain type, but the
 * generated repository it delegates to speaks the JPA entity type.
 * For the simple-CRUD ports the enclosing
 * {@link PersistenceAdapterClassGenerator} weaves the
 * {@code {Entity}EntityMapper} at the boundary directly; this helper
 * does the same for the filtered ({@code findAll(filter, …)},
 * {@code count}, {@code aggregate}, {@code updateAllFiltered},
 * {@code patchAllFiltered}, {@code deleteAllFiltered}) and the
 * envelope-bulk ({@code saveAll}, {@code updateAll}, {@code patchAll},
 * {@code deleteAllById}) surfaces, mapping each {@code Page} /
 * {@link dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult}
 * / list of entities back to the domain type at the layer boundary.
 * </p>
 *
 * <p>
 * It is a separate helper purely to keep
 * {@code PersistenceAdapterClassGenerator} under the per-class
 * method-count budget.
 * </p>
 *
 * {@snippet :
 *
 * PersistenceAdapterBulkSupport support = new PersistenceAdapterBulkSupport(metadata, "entityMapper");
 *
 * support.addSuperInterfaces(builder, domainType, true, true, false, bulkConfig);
 * support.addDelegationMethods(builder, "companyRepository", domainType, true, true, false, bulkConfig);
 * }
 *
 * @author Malcolm Rozé
 * @see    PersistenceAdapterClassGenerator
 * @since  0.9.0
 */
final class PersistenceAdapterBulkSupport {

    /** The call ending a rebuilt row. */
    private static final String BUILD_CALL = ".build()";

    /** The findAll / count / aggregate / filtered-write method names. */
    private static final String FIND_ALL_METHOD = "findAll";

    /** The count method name. */
    private static final String COUNT_METHOD = "count";

    /** The aggregate method name. */
    private static final String AGGREGATE_METHOD = "aggregate";

    /** Parameter name for the filter argument. */
    private static final String FILTER_PARAM = "filter";

    /** Parameter name for the {@code FindAllQuery} argument. */
    private static final String QUERY_PARAM = "query";

    /** Parameter name for the bulk-limits argument. */
    private static final String LIMITS_PARAM = "limits";

    /** Parameter name for the patch carrier argument. */
    private static final String PATCH_PARAM = "patch";

    /** Parameter name for the update-template argument. */
    private static final String TEMPLATE_PARAM = "template";

    /** Parameter name for the inbound item list on envelope-bulk delegations. */
    private static final String ITEMS_PARAM = "items";

    /** Parameter name for the id list on {@code deleteAllById}. */
    private static final String IDS_PARAM = "ids";

    /** Local variable holding the mapping-function reference to the entity mapper's {@code toDomain}. */
    private static final String TO_DOMAIN_REF = "::toDomain";

    /** The entity metadata. */
    private final EntityMetadata metadata;

    /** The injected entity-mapper field name. */
    private final String mapperField;

    /** Writes the to-one references a domain model carries onto the stored row. */
    private final JpaReferenceWrites references;

    /** Narrows an owned entity's filtered writes and decides the owner of every row they store. */
    private final JpaOwnedFilteredWrites ownedWrites;

    PersistenceAdapterBulkSupport(final EntityMetadata metadata, final String mapperField) {

        this.metadata = metadata;
        this.mapperField = mapperField;
        this.references = new JpaReferenceWrites(metadata);
        this.ownedWrites = new JpaOwnedFilteredWrites(metadata);
    }

    void collectSuperInterfaces(
        final List<TypeName> superInterfaces, final ClassName domainType, final boolean filterEnabled,
        final boolean countEnabled, final boolean aggregateEnabled, final BulkConfig bulkConfig) {

        if (metadata.operations().hasFindAll()) {

            final ClassName findAllSuper;

            if (filterEnabled) {

                findAllSuper = SpringClassNames.OUTPUT_PORT_FIND_ALL_FILTERED;
            } else {

                findAllSuper = SpringClassNames.OUTPUT_PORT_FIND_ALL;
            }
            superInterfaces.add(ParameterizedTypeName.get(findAllSuper, metadata.boxedIdType(), domainType));
        }

        if (countEnabled) {

            superInterfaces
                .add(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_COUNT_FILTERED, metadata.boxedIdType()));
        }

        if (aggregateEnabled) {

            superInterfaces.add(
                ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_AGGREGATE_FILTERED, metadata.boxedIdType()));
        }
        addEnvelopeBulkSuperInterfaces(superInterfaces, domainType, bulkConfig);
        addFilteredWriteSuperInterfaces(superInterfaces, domainType, bulkConfig);
    }

    private void addEnvelopeBulkSuperInterfaces(
        final List<TypeName> superInterfaces, final ClassName domainType, final BulkConfig bulkConfig) {

        if (metadata.owned()) {

            return;
        }

        if (bulkConfig.operations().contains(BulkOperation.SAVE_ALL)) {

            superInterfaces.add(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_SAVE_ALL, domainType));
        }

        if (bulkConfig.operations().contains(BulkOperation.UPDATE_ALL)) {

            superInterfaces.add(
                ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_UPDATE_ALL, metadata.boxedIdType(), domainType));
        }

        if (bulkConfig.operations().contains(BulkOperation.PATCH_ALL)) {

            superInterfaces.add(
                ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_PATCH_ALL, metadata.boxedIdType(), domainType));
        }

        if (bulkConfig.operations().contains(BulkOperation.DELETE_ALL_BY_ID)) {

            superInterfaces
                .add(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_DELETE_ALL_BY_ID, metadata.boxedIdType()));
        }
    }

    private void addFilteredWriteSuperInterfaces(
        final List<TypeName> superInterfaces, final ClassName domainType, final BulkConfig bulkConfig) {

        if (bulkConfig.operations().contains(BulkOperation.UPDATE_FILTERED)) {

            superInterfaces.add(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_UPDATE_FILTERED,
                metadata.boxedIdType(), domainType));
        }

        if (bulkConfig.operations().contains(BulkOperation.PATCH_FILTERED)) {

            superInterfaces.add(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_PATCH_FILTERED,
                metadata.boxedIdType(), domainType));
        }

        if (bulkConfig.operations().contains(BulkOperation.DELETE_FILTERED)) {

            superInterfaces
                .add(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_DELETE_FILTERED, metadata.boxedIdType()));
        }
    }

    void addDelegationMethods(
        final TypeSpec.Builder builder, final String repoField, final ClassName domainType, final boolean filterEnabled,
        final boolean countEnabled, final boolean aggregateEnabled, final BulkConfig bulkConfig) {

        if (metadata.operations().hasFindAll()) {

            addFindAllMethod(builder, repoField, domainType, filterEnabled);
        }

        if (countEnabled) {

            addCountMethods(builder, repoField);
        }

        if (aggregateEnabled) {

            addAggregateMethod(builder, repoField);
        }
        addEnvelopeBulkDelegationMethods(builder, repoField, domainType, bulkConfig);
        addFilteredWriteDelegationMethods(builder, repoField, domainType, bulkConfig);
    }

    private void addFindAllMethod(
        final TypeSpec.Builder builder, final String repoField, final ClassName domainType,
        final boolean filterEnabled) {

        final ParameterizedTypeName pageOfDomain
            = ParameterizedTypeName.get(SpringClassNames.FRAMEWORK_PAGE, domainType);
        final ParameterizedTypeName queryOfDomain
            = ParameterizedTypeName.get(SpringClassNames.FIND_ALL_QUERY, domainType);
        final MethodSpec.Builder method = MethodSpec.methodBuilder(FIND_ALL_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(pageOfDomain);

        if (filterEnabled) {

            method
                .addParameter(ParameterSpec.builder(SpringClassNames.FILTER_REQUEST, FILTER_PARAM)
                    .addModifiers(Modifier.FINAL)
                    .build())
                .addParameter(ParameterSpec.builder(queryOfDomain, QUERY_PARAM).addModifiers(Modifier.FINAL).build())
                .addStatement("return $N.$N($N, $N.cast()).map($N$L)", repoField, FIND_ALL_METHOD, FILTER_PARAM,
                    QUERY_PARAM, mapperField, TO_DOMAIN_REF);
            builder.addMethod(method.build());
            return;
        }
        method.addParameter(ParameterSpec.builder(queryOfDomain, QUERY_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("return $N.$N($N.cast()).map($N$L)", repoField, FIND_ALL_METHOD, QUERY_PARAM, mapperField,
                TO_DOMAIN_REF);
        builder.addMethod(method.build());
    }

    private void addCountMethods(final TypeSpec.Builder builder, final String repoField) {

        builder.addMethod(MethodSpec.methodBuilder(COUNT_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(long.class)
            .addStatement("return $N.count()", repoField)
            .build());
        builder.addMethod(MethodSpec.methodBuilder(COUNT_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(long.class)
            .addParameter(ParameterSpec.builder(SpringClassNames.FILTER_REQUEST, FILTER_PARAM)
                .addModifiers(Modifier.FINAL)
                .build())
            .addStatement("return $N.count($N)", repoField, FILTER_PARAM)
            .build());
    }

    private void addAggregateMethod(final TypeSpec.Builder builder, final String repoField) {

        final ParameterizedTypeName mapStringObject
            = ParameterizedTypeName.get(SpringClassNames.MAP, ClassName.get(String.class), ClassName.get(Object.class));
        final ParameterizedTypeName listOfRows = ParameterizedTypeName.get(SpringClassNames.LIST, mapStringObject);
        builder.addMethod(MethodSpec.methodBuilder(AGGREGATE_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(listOfRows)
            .addParameter(ParameterSpec.builder(SpringClassNames.AGGREGATE_REQUEST, AGGREGATE_METHOD)
                .addModifiers(Modifier.FINAL)
                .build())
            .addParameter(ParameterSpec.builder(SpringClassNames.FILTER_REQUEST, FILTER_PARAM)
                .addModifiers(Modifier.FINAL)
                .build())
            .addStatement("return $N.$N($N, $N)", repoField, AGGREGATE_METHOD, AGGREGATE_METHOD, FILTER_PARAM)
            .build());
    }

    // An owned entity's bulk services write every item through the narrowed single-row methods, so its
    // adapter does not expose the list delegations: they would reach every row by id, unnarrowed.
    private void addEnvelopeBulkDelegationMethods(
        final TypeSpec.Builder builder, final String repoField, final ClassName domainType,
        final BulkConfig bulkConfig) {

        if (metadata.owned()) {

            return;
        }

        if (bulkConfig.operations().contains(BulkOperation.SAVE_ALL)) {

            builder.addMethod(listBulkDelegation("saveAll", repoField, domainType));
        }

        if (bulkConfig.operations().contains(BulkOperation.UPDATE_ALL)) {

            builder.addMethod(listBulkDelegation("updateAll", repoField, domainType));
        }

        if (bulkConfig.operations().contains(BulkOperation.PATCH_ALL)) {

            builder.addMethod(listBulkDelegation("patchAll", repoField, domainType));
        }

        if (bulkConfig.operations().contains(BulkOperation.DELETE_ALL_BY_ID)) {

            final MethodSpec.Builder deleteAll = MethodSpec.methodBuilder("deleteAllById")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .addParameter(ParameterSpec
                    .builder(ParameterizedTypeName.get(SpringClassNames.LIST, metadata.boxedIdType()), IDS_PARAM)
                    .addModifiers(Modifier.FINAL)
                    .build());

            if (metadata.idBridge() == null) {

                deleteAll.addStatement("$N.deleteAllById($N)", repoField, IDS_PARAM);
            } else {

                deleteAll.addStatement("$N.deleteAllById($N.stream().map($N::map).toList())", repoField, IDS_PARAM,
                    mapperField);
            }
            builder.addMethod(deleteAll.build());
        }
    }

    private MethodSpec listBulkDelegation(final String methodName, final String repoField, final ClassName domainType) {

        final ParameterizedTypeName listOfDomain = ParameterizedTypeName.get(SpringClassNames.LIST, domainType);
        final ParameterizedTypeName listOfWildcardDomain
            = ParameterizedTypeName.get(SpringClassNames.LIST, WildcardTypeName.subtypeOf(domainType));
        return MethodSpec.methodBuilder(methodName)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(listOfDomain)
            .addParameter(ParameterSpec.builder(listOfWildcardDomain, ITEMS_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("return $N.$N($N.stream().map(item -> $L).toList()).stream().map($N$L).toList()", repoField,
                methodName, ITEMS_PARAM,
                references.wrap(CodeBlock.of("$N.toEntity(item)", mapperField), CodeBlock.of("item")), mapperField,
                TO_DOMAIN_REF)
            .build();
    }

    private void addFilteredWriteDelegationMethods(
        final TypeSpec.Builder builder, final String repoField, final ClassName domainType,
        final BulkConfig bulkConfig) {

        if (bulkConfig.hasFilteredOperations()) {

            ownedWrites.addClaim(builder, domainType);
        }

        if (bulkConfig.operations().contains(BulkOperation.UPDATE_FILTERED)) {

            builder.addMethod(MethodSpec.methodBuilder("updateAllFiltered")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(ParameterizedTypeName.get(SpringClassNames.BULK_RESULT, domainType))
                .addParameter(ParameterSpec.builder(domainType, TEMPLATE_PARAM).addModifiers(Modifier.FINAL).build())
                .addParameter(ParameterSpec.builder(SpringClassNames.FILTER_REQUEST, FILTER_PARAM)
                    .addModifiers(Modifier.FINAL)
                    .build())
                .addParameter(ParameterSpec.builder(SpringClassNames.BULK_LIMITS, LIMITS_PARAM)
                    .addModifiers(Modifier.FINAL)
                    .build())
                .addStatement("return $N.updateAllFiltered($N.toEntity($L), $N, $N$L).map($N$L)", repoField,
                    mapperField, ownedWrites.claimed(CodeBlock.of("$N", TEMPLATE_PARAM)), FILTER_PARAM, LIMITS_PARAM,
                    ownedWrites.writableRowsArgument(), mapperField, TO_DOMAIN_REF)
                .build());
        }

        if (bulkConfig.operations().contains(BulkOperation.PATCH_FILTERED)) {

            builder.addMethod(patchFilteredDelegation(repoField, domainType));
        }

        if (bulkConfig.operations().contains(BulkOperation.DELETE_FILTERED)) {

            builder.addMethod(deleteFilteredDelegation(repoField));
        }
    }

    private MethodSpec patchFilteredDelegation(final String repoField, final ClassName domainType) {

        final ClassName entityType = metadata.entityTypeName();
        final String rebuildIdentity;

        if (metadata.versioned()) {

            rebuildIdentity = ".toBuilder().id($N.getId()).version($N.getVersion())"
                + FilteredUpdateMethods.keepingInverseCollections(metadata)
                + BUILD_CALL;
        } else {

            rebuildIdentity = ".toBuilder().id($N.getId())"
                + FilteredUpdateMethods.keepingInverseCollections(metadata)
                + BUILD_CALL;
        }
        final CodeBlock rebuildLambda = ownedWrites.rebuildLambda(domainType,
            references.wrap(CodeBlock.of("$N.toEntity(merged)" + rebuildIdentity.replace("$N", "row"), mapperField),
                CodeBlock.of("merged")));
        return MethodSpec.methodBuilder("patchAllFiltered")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.BULK_RESULT, domainType))
            .addParameter(
                ParameterSpec.builder(SpringClassNames.PATCH, PATCH_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(SpringClassNames.FILTER_REQUEST, FILTER_PARAM)
                .addModifiers(Modifier.FINAL)
                .build())
            .addParameter(
                ParameterSpec.builder(SpringClassNames.BULK_LIMITS, LIMITS_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("final $T<$T> bridge = $T.bridge($T.forEntity($T.class), $N::toDomain, $L)",
                SpringClassNames.PATCH_APPLIER, entityType, SpringClassNames.MAPPING_PATCH_APPLIER,
                SpringClassNames.PATCH_APPLIER_HOLDER, domainType, mapperField, rebuildLambda)
            .addStatement("return $N.patchAllFiltered($N, $N, $N, bridge$L).map($N$L)", repoField, PATCH_PARAM,
                FILTER_PARAM, LIMITS_PARAM, ownedWrites.writableRowsArgument(), mapperField, TO_DOMAIN_REF)
            .build();
    }

    private MethodSpec deleteFilteredDelegation(final String repoField) {

        final TypeName idType = metadata.boxedIdType();
        return MethodSpec.methodBuilder("deleteAllFiltered")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.BULK_RESULT, idType))
            .addParameter(ParameterSpec.builder(SpringClassNames.FILTER_REQUEST, FILTER_PARAM)
                .addModifiers(Modifier.FINAL)
                .build())
            .addParameter(
                ParameterSpec.builder(SpringClassNames.BULK_LIMITS, LIMITS_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("return $N.deleteAllFiltered($N, $N$L)", repoField, FILTER_PARAM, LIMITS_PARAM,
                ownedWrites.writableRowsArgument())
            .build();
    }
}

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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.graphql.GraphQlRelationshipNames;
import dev.daymor.ultimanexus.jvm.processor.java.r2dbc.R2dbcReferenceKeys;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Emits the bodies of the {@code @BatchMapping} resolvers of a reactive
 * entity.
 *
 * <p>
 * A reactive service answers a publisher, so the batched read cannot be
 * handed back as a map straight away: the resolver returns a {@code Mono} of
 * the map, which Spring for GraphQL's batch loading accepts as readily as a
 * map. The keys are the R2DBC entity's own key fields rather than the
 * related instance, which R2DBC does not load: the row carries the key, and
 * reading it costs nothing.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveGraphQlBatchBodies.appendToOne(method, property, target);
 * }
 *
 * @author Malcolm Rozé
 * @see    GraphQlBatchMappingEmitter
 * @since  0.9.0
 */
final class ReactiveGraphQlBatchBodies {

    /** The parents parameter name. */
    private static final String PARENTS = "parents";

    /** The identifier property every entity is keyed by. */
    private static final String ID_FIELD = "id";

    /** The local variable holding the keys the page references. */
    private static final String KEYS = "keys";

    /** Answers an empty map when the page references nothing. */
    private static final String EMPTY_ANSWER = "return $T.just($T.of())";

    /** Guards the read on the page referencing anything. */
    private static final String IF_NO_KEYS = "if ($N.isEmpty())";

    private ReactiveGraphQlBatchBodies() {

        // Not instantiable
    }

    /**
     * Returns the type a reactive batched resolver answers: a {@code Mono}
     * of the map a blocking one returns.
     *
     * @param  blocking the map type the blocking resolver returns.
     * @return          the reactive return type.
     */
    static TypeName returnType(final TypeName blocking) {

        return ParameterizedTypeName.get(ReactorClassNames.MONO, blocking);
    }

    /**
     * Resolves a to-one relationship from each parent's key field, loading
     * the distinct keys in one filtered read.
     *
     * @param method   the resolver being built.
     * @param property the relationship property.
     * @param target   the related entity type.
     * @param idType   the related entity's identifier type.
     */
    static void appendToOne(
        final MethodSpec.Builder method, final PropertyDescriptor property, final ClassName target,
        final TypeName idType) {

        final String keyGetter = GraphQlRelationshipNames.getter(R2dbcReferenceKeys.keyName(property));

        method.addStatement(
            "final $T<$T> $N = $N.stream().map(parentRow -> parentRow.$N()).filter($T::nonNull).distinct().toList()",
            ClassName.get(List.class), idType, KEYS, PARENTS, keyGetter, ClassName.get(Objects.class))
            .beginControlFlow(IF_NO_KEYS, KEYS)
            .addStatement(EMPTY_ANSWER, ReactorClassNames.MONO, ClassName.get(Map.class))
            .endControlFlow()
            // The rows are read before the parents are matched, so the loader handed to loadToOne answers with
            // the map already read rather than reading again.
            .addStatement(
                "return $T.toFlux($N.findAll($T.of($T.in($S, $T.IN, new $T<>($N))), $T.of($T.ofSize($N.size()), "
                    + "$T.unsorted()))).collectMap($T::getId, row -> row).map(byId -> $N.loadToOne($N, "
                    + "parentRow -> parentRow.$N(), ids -> byId))",
                ReactorClassNames.REACTOR_FLOW, GraphQlRelationshipNames.loaderField(property),
                SpringClassNames.FILTER_REQUEST, SpringClassNames.FILTER_CRITERION, ID_FIELD,
                SpringClassNames.FILTER_OPERATOR, ClassName.get(ArrayList.class), KEYS, SpringClassNames.FIND_ALL_QUERY,
                GraphQlStackClassNames.PAGE_REQUEST, KEYS, GraphQlStackClassNames.ORDER, target,
                GraphQlBatchMappingEmitter.BATCH_LOADER_FIELD, PARENTS, keyGetter);
    }

    /**
     * Resolves a one-to-many relationship by loading every child of the page
     * in one filtered read on the children's key field, then grouping the
     * rows back onto their parents.
     *
     * @param method       the resolver being built.
     * @param property     the relationship property.
     * @param relationship the relationship metadata.
     * @param parent       the parent entity type.
     * @param idType       the parent's identifier type.
     */
    static void appendToMany(
        final MethodSpec.Builder method, final PropertyDescriptor property, final RelationshipDescriptor relationship,
        final ClassName parent, final TypeName idType) {

        final String backKey = R2dbcReferenceKeys.keyName(GraphQlRelationshipNames.backReference(relationship));
        final String backKeyGetter = GraphQlRelationshipNames.getter(backKey);

        method
            .addStatement("final $T<$T> $N = $N.stream().map($T::getId).filter($T::nonNull).distinct().toList()",
                ClassName.get(List.class), idType, KEYS, PARENTS, parent, ClassName.get(Objects.class))
            .beginControlFlow(IF_NO_KEYS, KEYS)
            .addStatement(EMPTY_ANSWER, ReactorClassNames.MONO, ClassName.get(Map.class))
            .endControlFlow()
            .addStatement(
                "return $T.toFlux($N.findAll($T.of($T.in($S, $T.IN, new $T<>($N))), $T.of($T.ofSize($T.MAX_VALUE), "
                    + "$T.unsorted()))).collectList().map(related -> $N.groupToMany($N, $T::getId, related, "
                    + "row -> row.$N()))",
                ReactorClassNames.REACTOR_FLOW, GraphQlRelationshipNames.loaderField(property),
                SpringClassNames.FILTER_REQUEST, SpringClassNames.FILTER_CRITERION, backKey,
                SpringClassNames.FILTER_OPERATOR, ClassName.get(ArrayList.class), KEYS, SpringClassNames.FIND_ALL_QUERY,
                GraphQlStackClassNames.PAGE_REQUEST, ClassName.get(Integer.class), GraphQlStackClassNames.ORDER,
                GraphQlBatchMappingEmitter.BATCH_LOADER_FIELD, PARENTS, parent, backKeyGetter);
    }
}

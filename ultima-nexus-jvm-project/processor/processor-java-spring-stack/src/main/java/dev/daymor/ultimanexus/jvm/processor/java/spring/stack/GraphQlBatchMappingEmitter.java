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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.graphql.GraphQlRelationshipNames;
import dev.daymor.ultimanexus.jvm.processor.java.graphql.GraphQlSurface;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Emits the {@code @BatchMapping} resolvers backing an entity's
 * relationship fields.
 *
 * <p>
 * Selecting a related entity across a page of parents is where a GraphQL
 * API most often degenerates into N+1 queries: the engine resolves the
 * field once per parent, and a naive resolver issues one lookup each.
 * A {@code @BatchMapping} method receives every parent of the page at
 * once, so the field costs a single query however many parents the page
 * holds. Spring for GraphQL backs these methods with a {@code DataLoader},
 * so the batching also applies across sibling fields of one request.
 * </p>
 *
 * <p>
 * The emitted methods hold no grouping logic — they hand the parents to
 * {@code RelationshipBatchLoader}, which is hand-written and unit-tested.
 * Keeping the logic out of the generator is what makes this behaviour
 * reviewable rather than buried in emitted strings.
 * </p>
 *
 * {@snippet :
 *
 * GraphQlBatchMappingEmitter.addBatchMappings(type, surface);
 * }
 *
 * @author Malcolm Rozé
 * @see    GraphQlSurface
 * @since  0.9.0
 */
final class GraphQlBatchMappingEmitter {

    /** The batch-loader helper field name. */
    static final String BATCH_LOADER_FIELD = "relationshipBatchLoader";

    /** The parents parameter name. */
    private static final String PARENTS = "parents";

    /** The identifier property every entity is keyed by. */
    private static final String ID_FIELD = "id";

    /** The local variable holding every related row loaded for the page. */
    private static final String RELATED = "related";

    /** Collects a batched read into a map keyed by identifier. */
    private static final ClassName COLLECTORS = ClassName.get(Collectors.class);

    /** Keeps a batched read's map in the order the rows came back. */
    private static final ClassName LINKED_HASH_MAP = ClassName.get(LinkedHashMap.class);

    private GraphQlBatchMappingEmitter() {

        // Not instantiable
    }

    /**
     * Adds a batched resolver for every relationship the surface
     * publishes.
     *
     * @param type    the resolver type being built.
     * @param surface the entity's GraphQL surface.
     */
    static void addBatchMappings(final TypeSpec.Builder type, final GraphQlSurface surface) {

        for (final PropertyDescriptor property: surface.batchedRelationships()) {

            type.addMethod(batchMethod(property, surface));
        }
    }

    /**
     * Returns the collaborators the batched resolvers are constructed
     * with: the shared grouping helper, then one service per published
     * relationship.
     *
     * @param  surface the entity's GraphQL surface.
     * @return         the constructor parameters, empty when no
     *                 relationship is published.
     */
    static List<ParameterSpec> collaborators(final GraphQlSurface surface) {

        if (surface.batchedRelationships().isEmpty()) {

            return List.of();
        }
        final List<ParameterSpec> parameters = new ArrayList<>();
        parameters.add(parameter(GraphQlStackClassNames.RELATIONSHIP_BATCH_LOADER, BATCH_LOADER_FIELD));

        for (final PropertyDescriptor property: surface.batchedRelationships()) {

            parameters.add(parameter(GraphQlRelationshipNames.serviceType(property),
                GraphQlRelationshipNames.loaderField(property)));
        }
        return parameters;
    }

    private static ParameterSpec parameter(final TypeName type, final String name) {

        return ParameterSpec.builder(type, name).addModifiers(Modifier.FINAL).build();
    }

    private static MethodSpec batchMethod(final PropertyDescriptor property, final GraphQlSurface surface) {

        final RelationshipDescriptor relationship = GraphQlRelationshipNames.relationshipOf(property);
        final ClassName parent = surface.metadata().entityTypeName();
        final ClassName target = GraphQlRelationshipNames.targetType(property);

        final MethodSpec.Builder method = MethodSpec.methodBuilder(property.fieldName())
            .addAnnotation(batchMappingAnnotation(property, surface))
            .addModifiers(Modifier.PUBLIC)
            .addParameter(parameter(ParameterizedTypeName.get(ClassName.get(List.class), parent), PARENTS));

        if (surface.metadata().adapterPlan().isReactive()) {

            appendReactiveBody(method, property, surface);
            return method.build();
        }
        method.returns(returnType(parent, target, relationship));

        if (relationship.isCollection()) {

            appendToManyBody(method, property, relationship, parent, target, surface);
        } else {

            appendToOneBody(method, property, target);
        }
        return method.build();
    }

    private static void appendReactiveBody(
        final MethodSpec.Builder method, final PropertyDescriptor property, final GraphQlSurface surface) {

        final RelationshipDescriptor relationship = GraphQlRelationshipNames.relationshipOf(property);
        final ClassName parent = surface.metadata().entityTypeName();
        final ClassName target = GraphQlRelationshipNames.targetType(property);
        // The R2DBC entity types every key field with its own identifier type.
        final TypeName idType = surface.metadata().boxedIdType();

        method.returns(ReactiveGraphQlBatchBodies.returnType(returnType(parent, target, relationship)));

        if (relationship.isCollection()) {

            ReactiveGraphQlBatchBodies.appendToMany(method, property, relationship, parent, idType);
        } else {

            ReactiveGraphQlBatchBodies.appendToOne(method, property, target, idType);
        }
    }

    private static
        AnnotationSpec batchMappingAnnotation(final PropertyDescriptor property, final GraphQlSurface surface) {

        // The published type name is configurable, so leaving it implicit would silently unbind the resolver
        // whenever an entity is exposed under a different name than its class.
        return AnnotationSpec.builder(GraphQlStackClassNames.BATCH_MAPPING)
            .addMember("typeName", "$S", surface.typeName())
            .addMember("field", "$S", property.fieldName())
            .build();
    }

    private static
        TypeName returnType(final ClassName parent, final ClassName target, final RelationshipDescriptor relationship) {

        return ParameterizedTypeName.get(ClassName.get(Map.class), parent, collectionValue(relationship, target));
    }

    private static TypeName collectionValue(final RelationshipDescriptor relationship, final ClassName target) {

        if (relationship.isCollection()) {

            return ParameterizedTypeName.get(ClassName.get(List.class), target);
        }
        return target;
    }

    /**
     * Resolves a to-one relationship by reading each parent's foreign
     * key and loading the distinct keys in one filtered read.
     *
     * @param method   the resolver being built.
     * @param property the relationship property.
     * @param target   the related entity type.
     */
    private static void appendToOneBody(
        final MethodSpec.Builder method, final PropertyDescriptor property, final ClassName target) {

        final String getter = GraphQlRelationshipNames.getter(property.fieldName());

        method.addStatement(
            "return $N.loadToOne($N, parentRow -> parentRow.$N() == null ? null : parentRow.$N().getId(), "
                + "ids -> $N.findAll($T.of($T.in($S, $T.IN, new $T<>(ids))), $T.of($T.ofSize(ids.size()), "
                + "$T.unsorted())).content().stream().collect($T.toMap($T::getId, row -> row, "
                + "(first, second) -> first, $T::new)))",
            BATCH_LOADER_FIELD, PARENTS, getter, getter, GraphQlRelationshipNames.loaderField(property),
            SpringClassNames.FILTER_REQUEST, SpringClassNames.FILTER_CRITERION, ID_FIELD,
            SpringClassNames.FILTER_OPERATOR, ClassName.get(ArrayList.class), SpringClassNames.FIND_ALL_QUERY,
            GraphQlStackClassNames.PAGE_REQUEST, GraphQlStackClassNames.ORDER, COLLECTORS, target, LINKED_HASH_MAP);
    }

    /**
     * Resolves a to-many relationship by loading every child of the
     * whole page in one filtered read on the inverse foreign key, then
     * grouping the rows back onto their parents.
     *
     * @param method       the resolver being built.
     * @param property     the relationship property.
     * @param relationship the relationship metadata.
     * @param parent       the parent entity type.
     * @param target       the related entity type.
     * @param surface      the entity's GraphQL surface.
     */
    private static void appendToManyBody(
        final MethodSpec.Builder method, final PropertyDescriptor property, final RelationshipDescriptor relationship,
        final ClassName parent, final ClassName target, final GraphQlSurface surface) {

        final String backReference = GraphQlRelationshipNames.backReference(relationship);
        final String inverseGetter = GraphQlRelationshipNames.getter(backReference);
        final TypeName idType = surface.metadata().boxedIdType();

        method
            .addStatement("final $T<$T> keys = $N.stream().map($T::getId).filter($T::nonNull).distinct().toList()",
                ClassName.get(List.class), idType, PARENTS, parent, ClassName.get(Objects.class))
            .beginControlFlow("if (keys.isEmpty())")
            .addStatement("return $T.of()", ClassName.get(Map.class))
            .endControlFlow()
            // The filter runs against the related entity, so the path names the inverse reference back to the
            // parent rather than the field being resolved.
            .addStatement(
                "final $T<$T> $N = $N.findAll($T.of($T.in($S, $T.IN, new $T<>(keys))), $T.of($T.ofSize($T.MAX_VALUE), "
                    + "$T.unsorted())).content()",
                ClassName.get(List.class), target, RELATED, GraphQlRelationshipNames.loaderField(property),
                SpringClassNames.FILTER_REQUEST, SpringClassNames.FILTER_CRITERION, backReference + '.' + ID_FIELD,
                SpringClassNames.FILTER_OPERATOR, ClassName.get(ArrayList.class), SpringClassNames.FIND_ALL_QUERY,
                GraphQlStackClassNames.PAGE_REQUEST, ClassName.get(Integer.class), GraphQlStackClassNames.ORDER)
            .addStatement("return $N.groupToMany($N, $T::getId, $N, row -> row.$N() == null ? null : row.$N().getId())",
                BATCH_LOADER_FIELD, PARENTS, parent, RELATED, inverseGetter, inverseGetter);
    }
}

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

package dev.daymor.ultimanexus.jvm.processor.java.graphql;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.annotation.GraphQlOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.GraphQlDirective;

/**
 * What an entity's GraphQL surface is called and which fields it
 * publishes.
 *
 * <p>
 * The schema and the resolver have to agree on every name and on every
 * decision about whether a field exists. Answering both questions in one
 * place is what guarantees they cannot drift: the renderer writes a
 * field only when this says it is published, and the generator emits the
 * matching method from the same answer.
 * </p>
 *
 * {@snippet :
 *
 * GraphQlSurface surface = new GraphQlSurface(metadata);
 *
 * String field = surface.queryFieldName();
 * }
 *
 * @author Malcolm Rozé
 * @see    GraphQlSchemaRenderer
 * @since  0.9.0
 */
public final class GraphQlSurface {

    /** Suffix of the generated class a mutation payload binds to. */
    private static final String INPUT_CLASS_SUFFIX = "GraphQlInput";

    /** The entity whose surface this describes. */
    private final EntityMetadata entity;

    /**
     * Creates a surface description for the given entity.
     *
     * @param metadata the entity metadata.
     */
    public GraphQlSurface(final EntityMetadata metadata) {

        this.entity = Objects.requireNonNull(metadata, "metadata");
    }

    /**
     * Returns the GraphQL type name the entity is published under.
     *
     * @return the type name.
     */
    public String typeName() {

        final GraphQlDirective directive = entity.adapterPlan().graphQlDirective();

        if (directive == null) {

            return entity.entitySimpleName();
        }
        return directive.resolvedTypeName(entity.entitySimpleName());
    }

    /**
     * Returns the {@code Query} field name for the single-entity read.
     *
     * @return the field name.
     */
    public String queryFieldName() {

        return decapitalize(typeName());
    }

    /**
     * Returns the {@code Query} field name for the read by business key.
     *
     * @return the decapitalised type name followed by {@code ByBusinessKey}.
     */
    public String businessKeyFieldName() {

        return decapitalize(typeName()) + "ByBusinessKey";
    }

    /**
     * Returns the {@code Query} field name for the collection read.
     *
     * @return the field name.
     */
    public String listFieldName() {

        return decapitalize(typeName()) + 's';
    }

    /**
     * Returns the class the mutations' {@code input} argument binds to.
     *
     * <p>
     * Named after the entity rather than the published type, so renaming the
     * GraphQL type never renames Java code.
     * </p>
     *
     * @return the input class name.
     */
    public ClassName inputClassName() {

        return ClassName.get(entity.packageName(), entity.entitySimpleName() + INPUT_CLASS_SUFFIX);
    }

    /**
     * Returns the {@code Subscription} field name for the change feed.
     *
     * @return the field name.
     */
    public String changedFieldName() {

        return decapitalize(typeName()) + "Changed";
    }

    /**
     * Returns whether the entity publishes a subscription field.
     *
     * <p>
     * A subscription is withheld when the entity publishes no domain
     * event, because the field would exist in the schema and then never
     * emit — worse for a consumer than its absence.
     * </p>
     *
     * @return {@code true} when a subscription is generated.
     */
    public boolean publishesSubscription() {

        final GraphQlDirective directive = entity.adapterPlan().graphQlDirective();
        return directive != null && directive.subscription() && entity.dtoContext().eventsConfig().publishesAny();
    }

    /**
     * Returns whether the entity publishes any mutation field.
     *
     * @return {@code true} when at least one write is carried.
     */
    public boolean hasAnyWrite() {

        return carries(GraphQlOperation.SAVE)
            || carries(GraphQlOperation.UPDATE_BY_ID)
            || carries(GraphQlOperation.DELETE_BY_ID);
    }

    /**
     * Returns whether the GraphQL surface carries the given operation.
     *
     * <p>
     * Both gates must pass: the core has to enable the operation at all,
     * and the annotation's scope has to include it.
     * </p>
     *
     * @param  operation the GraphQL operation.
     * @return           {@code true} when the field is published.
     */
    public boolean carries(final GraphQlOperation operation) {

        return coreEnables(operation) && entity.adapterPlan().carriesGraphQlOperation(operation);
    }

    /**
     * Returns the entity the surface describes.
     *
     * @return the entity metadata.
     */
    public EntityMetadata metadata() {

        return entity;
    }

    /**
     * Returns the properties published as plain schema fields.
     *
     * <p>
     * Relationships are excluded: they resolve to another entity type
     * rather than a scalar, and are served by a batched field instead.
     * </p>
     *
     * @return the scalar properties.
     */
    public List<PropertyDescriptor> scalarProperties() {

        final List<PropertyDescriptor> scalars = new ArrayList<>();

        for (final PropertyDescriptor property: entity.properties()) {

            if (!property.isRelationship()) {

                scalars.add(property);
            }
        }
        return scalars;
    }

    /**
     * Returns the relationships published as batch-loaded fields.
     *
     * <p>
     * Each of these becomes a {@code @BatchMapping} resolver, which is
     * what keeps selecting a related entity across a page of parents
     * from issuing one query per parent.
     * </p>
     *
     * <p>
     * A collection with no back-reference is left out: batching a
     * to-many means querying the related rows by the field that points
     * back at the parent, and a unidirectional collection has no such
     * field to filter on.
     * </p>
     *
     * @return the relationship properties.
     */
    public List<PropertyDescriptor> batchedRelationships() {

        final List<PropertyDescriptor> relationships = new ArrayList<>();

        for (final PropertyDescriptor property: entity.properties()) {

            if (property.isRelationship() && isBatchable(Objects.requireNonNull(property.relationship()))) {

                relationships.add(property);
            }
        }
        return relationships;
    }

    /**
     * Returns whether a relationship can be resolved for a whole page at
     * once.
     *
     * <p>
     * A to-one always can: the parent row already carries the foreign
     * key. A collection can only when {@code mappedBy} names the field on
     * the related entity pointing back — that is the column the batched
     * query filters on. {@code inverseFieldName} is not a substitute: on
     * an owning side it names this entity's own field, which the related
     * entity does not have.
     * </p>
     *
     * @param  relationship the relationship metadata.
     * @return              {@code true} when the field can be batched.
     */
    private static boolean isBatchable(final RelationshipDescriptor relationship) {

        return !relationship.isCollection() || !relationship.mappedBy().isEmpty();
    }

    private boolean coreEnables(final GraphQlOperation operation) {

        final CrudOperationSet operations = entity.operations();

        return switch (operation) {

            case FIND_BY_ID -> operations.hasFindById();
            case FIND_BY_BUSINESS_KEY -> entity.hasBusinessKey();
            case FIND_ALL -> operations.hasFindAll();
            case SAVE -> operations.exposesSave();
            case UPDATE_BY_ID -> operations.hasUpdateById();
            case DELETE_BY_ID -> operations.hasDeleteById();
        };
    }

    private static String decapitalize(final String value) {

        if (value.isEmpty()) {

            return value;
        }
        return Character.toLowerCase(value.charAt(0)) + value.substring(1);
    }
}

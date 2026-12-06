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

import dev.daymor.ultimanexus.jvm.annotation.GraphQlOperation;
import dev.daymor.ultimanexus.jvm.processor.common.BusinessKeyField;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryRequestComponent;

/**
 * Renders an entity's {@code .graphqls} schema fragment.
 *
 * <p>
 * Schema-first is the convention Spring for GraphQL is built around: the
 * engine loads every {@code .graphqls} on the classpath and matches
 * resolvers to the fields it finds. Generating the schema rather than
 * deriving it at runtime means the contract is a reviewable artefact — a
 * consumer can read it, diff it between versions, and generate a client
 * from it.
 * </p>
 *
 * <p>
 * Each fragment declares only the entity's own types and extends the
 * root operations, so several entities compose into one schema without
 * colliding.
 * </p>
 *
 * {@snippet :
 *
 * String schema = new GraphQlSchemaRenderer(metadata, queryConfig).render();
 * }
 *
 * @author Malcolm Rozé
 * @see    GraphQlTypeMapper
 * @since  0.9.0
 */
public final class GraphQlSchemaRenderer {

    /** Suffix naming the identifier of a to-one link in a mutation payload. */
    public static final String ID_SUFFIX = "Id";

    /** Marks a GraphQL field as non-null. */
    private static final String REQUIRED = "!";

    /** Opens a schema type declaration. */
    private static final String TYPE_KEYWORD = "type ";

    /** The keyword opening an input type block. */
    private static final String INPUT_KEYWORD = "input ";

    /** Suffix of the generated mutation input type. */
    private static final String INPUT_SUFFIX = "Input";

    /** The GraphQL string scalar, as written into a field type. */
    private static final String STRING = "String";

    /** The GraphQL boolean scalar, as written into a field type. */
    private static final String BOOLEAN = "Boolean";

    /** Suffix of the generated cursor-connection type. */
    private static final String CONNECTION_SUFFIX = "Connection";

    /** Suffix of the generated page-info type. */
    private static final String PAGE_INFO_SUFFIX = "PageInfo";

    /** Suffix of the generated change type a subscription emits. */
    private static final String CHANGE_SUFFIX = "Change";

    /** Opens the identifier argument of a by-id field. */
    private static final String ID_ARGUMENT_OPEN = "(id: " + GraphQlTypeMapper.ID_SCALAR + REQUIRED;

    /** The complete non-null identifier argument shared by the by-id fields. */
    private static final String ID_ARGUMENT = ID_ARGUMENT_OPEN + ')';

    /** The GraphQL long scalar, as written into a field type. */
    private static final String LONG = "Long";

    /** What the surface is called and which fields it publishes. */
    private final GraphQlSurface graphQlSurface;

    /** The filter and count the surface publishes. */
    private final GraphQlQuerySurface querySurface;

    /**
     * Creates a renderer for the given entity.
     *
     * @param metadata    the entity metadata.
     * @param queryConfig the entity's resolved query configuration, which
     *                    decides the filter input and the count field.
     */
    public GraphQlSchemaRenderer(final EntityMetadata metadata, final QueryConfig queryConfig) {

        this.graphQlSurface = new GraphQlSurface(Objects.requireNonNull(metadata, "metadata"));
        this.querySurface = GraphQlQuerySurface.of(graphQlSurface, queryConfig);
    }

    /**
     * Renders the schema fragment.
     *
     * @return the {@code .graphqls} text.
     */
    public String render() {

        final List<GraphQlSchemaBlock> blocks = new ArrayList<>();
        blocks.add(entityBlock());
        blocks.addAll(inputBlocks());
        blocks.addAll(filterBlocks());
        blocks.addAll(connectionBlocks());
        blocks.add(queryBlock());
        blocks.add(mutationBlock());
        blocks.addAll(subscriptionBlocks());

        final StringBuilder schema = new StringBuilder(512);

        for (final GraphQlSchemaBlock block: blocks) {

            if (!block.isEmpty()) {

                schema.append(block.render());
            }
        }
        return schema.toString();
    }

    /**
     * Returns what the surface is called and which fields it publishes.
     *
     * @return the surface description.
     */
    public GraphQlSurface surface() {

        return graphQlSurface;
    }

    private GraphQlSchemaBlock entityBlock() {

        final GraphQlSchemaBlock block = new GraphQlSchemaBlock(TYPE_KEYWORD + graphQlSurface.typeName());
        block.field("id", GraphQlTypeMapper.ID_SCALAR + REQUIRED);
        addProperties(block);

        for (final PropertyDescriptor property: graphQlSurface.batchedRelationships()) {

            block.field(property.fieldName(), relationshipType(property));
        }
        return block;
    }

    /**
     * Renders a relationship's field type as the related entity's own
     * GraphQL type.
     *
     * <p>
     * The target is named by its simple type name rather than resolved
     * through the other entity's surface, because the two fragments are
     * generated independently and only meet when the engine composes the
     * schema. The source type names it: the generated entity carries an
     * {@code Entity} suffix the published schema does not use.
     * </p>
     *
     * @param  property the relationship property.
     * @return          the field type reference.
     */
    private static String relationshipType(final PropertyDescriptor property) {

        final RelationshipDescriptor relationship = Objects.requireNonNull(property.relationship());
        final String target = relationship.targetSourceType().simpleName();

        if (relationship.isCollection()) {

            return '[' + target + REQUIRED + ']';
        }
        return target;
    }

    private List<GraphQlSchemaBlock> inputBlocks() {

        if (!graphQlSurface.hasAnyWrite()) {

            return List.of();
        }
        final GraphQlSchemaBlock block
            = new GraphQlSchemaBlock(INPUT_KEYWORD + graphQlSurface.typeName() + INPUT_SUFFIX);
        addProperties(block);
        return List.of(block);
    }

    private void addProperties(final GraphQlSchemaBlock block) {

        for (final PropertyDescriptor property: graphQlSurface.scalarProperties()) {

            block.field(property.fieldName(), GraphQlTypeMapper.scalarOf(property.type()));
        }
    }

    /**
     * Declares the filter input, one field per component of the typed
     * filter record the resolver binds it to.
     *
     * @return the filter input block, or none when the list read is not
     *         filterable.
     */
    private List<GraphQlSchemaBlock> filterBlocks() {

        if (!querySurface.filterable()) {

            return List.of();
        }
        final GraphQlSchemaBlock block = new GraphQlSchemaBlock(INPUT_KEYWORD + querySurface.inputTypeName());

        for (final QueryRequestComponent component: querySurface.fields()) {

            block.field(component.name(), GraphQlTypeMapper.scalarOf(component.type()));
        }
        return List.of(block);
    }

    private List<GraphQlSchemaBlock> connectionBlocks() {

        if (!graphQlSurface.carries(GraphQlOperation.FIND_ALL)) {

            return List.of();
        }
        final String type = graphQlSurface.typeName();

        final GraphQlSchemaBlock edge = new GraphQlSchemaBlock(TYPE_KEYWORD + type + "Edge");
        edge.field("node", type + REQUIRED).field("cursor", STRING + REQUIRED);

        final GraphQlSchemaBlock connection = new GraphQlSchemaBlock(TYPE_KEYWORD + type + CONNECTION_SUFFIX);
        connection.field("edges", '[' + type + "Edge!]" + REQUIRED)
            .field("pageInfo", type + PAGE_INFO_SUFFIX + REQUIRED)
            .field("totalCount", LONG + REQUIRED);

        final GraphQlSchemaBlock pageInfo = new GraphQlSchemaBlock(TYPE_KEYWORD + type + PAGE_INFO_SUFFIX);
        pageInfo.field("hasNextPage", BOOLEAN + REQUIRED)
            .field("hasPreviousPage", BOOLEAN + REQUIRED)
            .field("startCursor", STRING)
            .field("endCursor", STRING);

        return List.of(edge, connection, pageInfo);
    }

    private GraphQlSchemaBlock queryBlock() {

        final GraphQlSchemaBlock block = new GraphQlSchemaBlock("extend type Query");
        final String type = graphQlSurface.typeName();

        if (graphQlSurface.carries(GraphQlOperation.FIND_BY_ID)) {

            block.field(graphQlSurface.queryFieldName() + ID_ARGUMENT, type);
        }

        if (graphQlSurface.carries(GraphQlOperation.FIND_BY_BUSINESS_KEY)) {

            block.field(graphQlSurface.businessKeyFieldName() + '(' + businessKeyArguments() + ')', type);
        }

        if (graphQlSurface.carries(GraphQlOperation.FIND_ALL)) {

            block.field(graphQlSurface.listFieldName()
                + "(first: Int, after: String, last: Int, before: String"
                + filterArgument(", ")
                + ')', type + CONNECTION_SUFFIX + REQUIRED);
        }

        if (querySurface.counted()) {

            block.field(querySurface.countFieldName() + '(' + filterArgument("") + ')', LONG + REQUIRED);
        }
        return block;
    }

    // One required argument per key property, typed like the property, so the engine coerces each into the entity's
    // own field type.
    private String businessKeyArguments() {

        final List<String> arguments = new ArrayList<>();

        for (final BusinessKeyField.Component component: graphQlSurface.metadata().businessKey().components()) {

            arguments.add(component.fieldName() + ": " + GraphQlTypeMapper.scalarOf(component.type()) + REQUIRED);
        }
        return String.join(", ", arguments);
    }

    private String filterArgument(final String separator) {

        if (!querySurface.filterable()) {

            return "";
        }
        return separator + "filter: " + querySurface.inputTypeName();
    }

    private GraphQlSchemaBlock mutationBlock() {

        final GraphQlSchemaBlock block = new GraphQlSchemaBlock("extend type Mutation");
        final String type = graphQlSurface.typeName();
        final String inputSuffix = type + INPUT_SUFFIX + REQUIRED;

        // A to-one link travels as its own identifier argument rather than a field of the payload: a GraphQL
        // input type cannot reference an output type, and a nested object would have to decide between
        // creating the target and linking an existing one. A collection is not writable from this side at
        // all — it is owned by the other, which sets this same key.
        final String links = linkArguments();

        if (graphQlSurface.carries(GraphQlOperation.SAVE)) {

            block.field("create" + type + "(input: " + inputSuffix + links + ')', type + REQUIRED);
        }

        if (graphQlSurface.carries(GraphQlOperation.UPDATE_BY_ID)) {

            block.field("update" + type + ID_ARGUMENT_OPEN + ", input: " + inputSuffix + links + ')', type + REQUIRED);
        }

        if (graphQlSurface.carries(GraphQlOperation.DELETE_BY_ID)) {

            block.field("delete" + type + ID_ARGUMENT, BOOLEAN + REQUIRED);
        }
        return block;
    }

    /**
     * Renders the optional identifier arguments linking each to-one
     * relationship, ready to append to a mutation's argument list.
     *
     * @return the arguments, empty when nothing is linkable.
     */
    private String linkArguments() {

        final StringBuilder arguments = new StringBuilder();

        for (final PropertyDescriptor property: graphQlSurface.batchedRelationships()) {

            if (!Objects.requireNonNull(property.relationship()).isCollection()) {

                arguments.append(", ")
                    .append(property.fieldName())
                    .append(ID_SUFFIX)
                    .append(": ")
                    .append(GraphQlTypeMapper.ID_SCALAR);
            }
        }
        return arguments.toString();
    }

    private List<GraphQlSchemaBlock> subscriptionBlocks() {

        if (!graphQlSurface.publishesSubscription()) {

            return List.of();
        }
        final String type = graphQlSurface.typeName();

        final GraphQlSchemaBlock subscription = new GraphQlSchemaBlock("extend type Subscription");
        subscription.field(graphQlSurface.changedFieldName(), type + CHANGE_SUFFIX + REQUIRED);

        final GraphQlSchemaBlock change = new GraphQlSchemaBlock(TYPE_KEYWORD + type + CHANGE_SUFFIX);
        change.field("kind", STRING + REQUIRED)
            .field("entityId", STRING + REQUIRED)
            .field("entityType", STRING + REQUIRED);

        return List.of(subscription, change);
    }
}

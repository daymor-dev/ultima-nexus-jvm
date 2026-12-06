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

import java.util.EnumSet;
import java.util.List;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.GraphQlOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipCodegen;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipKind;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipMapping;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.GraphQlDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link GraphQlSchemaRenderer}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GraphQlSchemaRendererTest {

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the showcase entity. */
    private static final String ENTITY_NAME = "Order";

    /** The UUID id type the showcase entity is keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The REST path the entity is also exposed at. */
    private static final String REST_PATH = "/orders";

    /** The base table the entity persists to. */
    private static final String TABLE_BASE = "orders";

    /** The inheritance strategy the showcase entity uses. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The discriminator column of the showcase entity. */
    private static final String DISCRIMINATOR = "dtype";

    /** The header of the root query extension. */
    private static final String QUERY_EXTENSION = "extend type Query {";

    /** The rendered link argument closing a mutation signature. */
    private static final String LINK_ARGUMENT = "Id: ID)";

    /** The rendered type reference of the related entity. */
    private static final String TARGET_REFERENCE = ": Customer";

    /** The indent every rendered schema field carries. */
    private static final String FIELD_INDENT = "    ";

    /** The relationship field name of the showcase entity. */
    private static final String RELATION_FIELD = "customer";

    /** The scalar field name of the showcase entity. */
    private static final String SCALAR_FIELD = "reference";

    /** The header of the root mutation extension. */
    private static final String MUTATION_EXTENSION = "extend type Mutation {";

    @Test
    void shouldDeclareTheEntityTypeWithNonNullIdWhenRendered() {

        final String schema = render(fullPlan());

        assertThat(schema).contains("type Order {");
        assertThat(schema).contains("id: ID!");
    }

    @Test
    void shouldExtendTheRootOperationsWhenRendered() {

        final String schema = render(fullPlan());

        // Extending rather than declaring is what lets several entities compose into one schema.
        assertThat(schema).contains(QUERY_EXTENSION);
        assertThat(schema).contains(MUTATION_EXTENSION);
    }

    @Test
    void shouldDeclareTheCursorConnectionWhenTheListReadIsCarried() {

        final String schema = render(fullPlan());

        assertThat(schema).contains("type OrderConnection {");
        assertThat(schema).contains("type OrderEdge {");
        assertThat(schema).contains(
            "orders(first: Int, after: String, last: Int, before: String, filter: OrderFilter): OrderConnection!");
    }

    @Test
    void shouldWithholdTheMutationsWhenScopedToReadsOnly() {

        final GraphQlDirective readsOnly
            = new GraphQlDirective("", EnumSet.of(GraphQlOperation.FIND_BY_ID, GraphQlOperation.FIND_ALL), true);

        final String schema = render(planOf(readsOnly));

        assertThat(schema).contains(QUERY_EXTENSION);
        assertThat(schema).doesNotContain(MUTATION_EXTENSION);
        assertThat(schema).doesNotContain("input OrderInput {");
    }

    @Test
    void shouldUseTheConfiguredTypeNameWhenPresent() {

        final GraphQlDirective renamed
            = new GraphQlDirective("PurchaseOrder", EnumSet.noneOf(GraphQlOperation.class), true);

        final String schema = render(planOf(renamed));

        assertThat(schema).contains("type PurchaseOrder {");
        assertThat(schema).contains("purchaseOrder(id: ID!): PurchaseOrder");
    }

    @Test
    void shouldWithholdTheSubscriptionWhenTheEntityPublishesNoEvent() {

        final String schema = render(fullPlan());

        // The entity fixture publishes no domain event, so a subscription field would exist and never emit.
        assertThat(schema).doesNotContain("extend type Subscription {");
    }

    @Test
    void shouldPublishRelatedTypeWhenPropertyIsToOneRelationship() {

        final String schema = renderWith(relationshipProperty(RelationshipDescriptor.Type.MANY_TO_ONE, ""));

        assertThat(schema).contains(FIELD_INDENT + RELATION_FIELD + TARGET_REFERENCE);
    }

    @Test
    void shouldPublishListOfRelatedTypeWhenPropertyIsToManyRelationship() {

        final String schema = renderWith(relationshipProperty(RelationshipDescriptor.Type.ONE_TO_MANY, "order"));

        assertThat(schema).contains(FIELD_INDENT + RELATION_FIELD + ": [Customer!]");
    }

    @Test
    void shouldOmitRelationshipFromMutationInputWhenRendered() {

        final String schema
            = renderWith(List.of(scalarProperty(), relationshipProperty(RelationshipDescriptor.Type.MANY_TO_ONE, "")));
        final int inputStart = schema.indexOf("input " + ENTITY_NAME + "Input {");
        final String inputBlock = schema.substring(inputStart, schema.indexOf('}', inputStart));

        // A GraphQL input type cannot reference an output type, and a nested payload would have to decide
        // between creating and linking the target.
        assertThat(inputBlock).contains(SCALAR_FIELD).doesNotContain(RELATION_FIELD);
    }

    @Test
    void shouldTakeTheLinkAsIdentifierArgumentWhenMutating() {

        final String schema
            = renderWith(List.of(scalarProperty(), relationshipProperty(RelationshipDescriptor.Type.MANY_TO_ONE, "")));

        // The key travels as its own argument so the engine coerces the ID into the entity's real id type,
        // which is what makes a non-UUID-keyed entity linkable too.
        assertThat(schema).contains("createOrder(input: OrderInput!, " + RELATION_FIELD + LINK_ARGUMENT)
            .contains("updateOrder(id: ID!, input: OrderInput!, " + RELATION_FIELD + LINK_ARGUMENT);
    }

    private static PropertyDescriptor scalarProperty() {

        return new PropertyDescriptor(SCALAR_FIELD, ClassName.get(String.class), List.of(), false, false, false, null);
    }

    @Test
    void shouldOmitCollectionWhenItHasNoBackReference() {

        final String schema = renderWith(relationshipProperty(RelationshipDescriptor.Type.MANY_TO_MANY, ""));

        // Without a field pointing back at the parent there is nothing to batch the related rows by, so the
        // field is withheld rather than published with no resolver behind it.
        assertThat(schema).doesNotContain(RELATION_FIELD);
    }

    private static
        PropertyDescriptor relationshipProperty(final RelationshipDescriptor.Type type, final String mappedBy) {

        final ClassName target = ClassName.get(PACKAGE_NAME, "Customer");
        final RelationshipDescriptor relationship = new RelationshipDescriptor(
            new RelationshipKind(type, ClassName.get(PACKAGE_NAME, "CustomerEntity"), target),
            new RelationshipMapping(!mappedBy.isEmpty(), mappedBy, "", false),
            new RelationshipPersistence(false, List.of(), "", false), RelationshipCodegen.NONE);
        return new PropertyDescriptor(RELATION_FIELD, target, List.of(), false, false, false, relationship);
    }

    private static String renderWith(final PropertyDescriptor property) {

        return renderWith(List.of(property));
    }

    private static String renderWith(final List<PropertyDescriptor> properties) {

        return new GraphQlSchemaRenderer(metadata(fullPlan(), properties), QueryConfig.disabled()).render();
    }

    private static String render(final AdapterPlan plan) {

        return new GraphQlSchemaRenderer(metadata(plan), QueryConfig.disabled()).render();
    }

    private static AdapterPlan fullPlan() {

        return planOf(new GraphQlDirective("", EnumSet.noneOf(GraphQlOperation.class), true));
    }

    private static AdapterPlan planOf(final GraphQlDirective directive) {

        return new AdapterPlan(EnumSet.of(InputAdapterKind.GRAPHQL), EnumSet.of(OutputAdapterKind.JPA),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null, null, null, null, null, null,
            directive);
    }

    private static EntityMetadata metadata(final AdapterPlan adapterPlan) {

        return metadata(adapterPlan, List.of());
    }

    private static EntityMetadata metadata(final AdapterPlan adapterPlan, final List<PropertyDescriptor> properties) {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + "Entity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(properties, List.of())
            .api(CrudOperationSet.all(), REST_PATH)
            .persistence(TABLE_BASE, SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, DISCRIMINATOR, ""), PersistenceConfig.EMPTY)
            .adapterPlan(adapterPlan)
            .build();
    }
}

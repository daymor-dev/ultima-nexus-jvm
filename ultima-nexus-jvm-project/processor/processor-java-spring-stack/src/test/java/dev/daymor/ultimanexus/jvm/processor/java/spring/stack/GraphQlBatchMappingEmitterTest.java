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
 * Unit tests for the {@code @BatchMapping} resolvers emitted by
 * {@link GraphQlBatchMappingEmitter}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GraphQlBatchMappingEmitterTest {

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the showcase entity. */
    private static final String ENTITY_NAME = "Order";

    /** Canonical processor name written to {@code @Generated}. */
    private static final String PROCESSOR_NAME = "test.Processor";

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

    /** The suffix of the generated entity class. */
    private static final String ENTITY_SUFFIX = "Entity";

    /** The related entity the showcase relationship targets. */
    private static final String TARGET_NAME = "Customer";

    @Test
    void shouldBatchTheFieldWhenRelationshipIsToOne() {

        final String source = generateWith(relationshipProperty(RelationshipDescriptor.Type.MANY_TO_ONE, ""));

        assertThat(source).contains("@BatchMapping").contains("field = \"customer\"").contains("loadToOne");
    }

    @Test
    void shouldTakeWholePageOfParentsWhenFieldIsBatched() {

        final String source = generateWith(relationshipProperty(RelationshipDescriptor.Type.MANY_TO_ONE, ""));

        // Receiving the page rather than one parent is what makes the field cost a single query.
        assertThat(source).contains("List<OrderEntity> parents");
    }

    @Test
    void shouldReadTheGeneratedEntityAccessorWhenBatching() {

        final String source = generateWith(relationshipProperty(RelationshipDescriptor.Type.MANY_TO_ONE, ""));

        // The generated entity is a class with bean accessors even though the source was a record.
        assertThat(source).contains("getCustomer()").doesNotContain(".customer()");
    }

    @Test
    void shouldFilterOnTheBackReferenceWhenRelationshipIsToMany() {

        final String source = generateWith(relationshipProperty(RelationshipDescriptor.Type.ONE_TO_MANY, "order"));

        // The batched query runs against the related entity, so it filters on the field pointing back at
        // the parent rather than on the field being resolved.
        assertThat(source).contains("\"order.id\"").contains("groupToMany");
    }

    private static
        PropertyDescriptor relationshipProperty(final RelationshipDescriptor.Type type, final String mappedBy) {

        final ClassName target = ClassName.get(PACKAGE_NAME, TARGET_NAME);
        final RelationshipDescriptor relationship = new RelationshipDescriptor(
            new RelationshipKind(type, ClassName.get(PACKAGE_NAME, TARGET_NAME + ENTITY_SUFFIX), target),
            new RelationshipMapping(!mappedBy.isEmpty(), mappedBy, "", false),
            new RelationshipPersistence(false, List.of(), "", false), RelationshipCodegen.NONE);
        return new PropertyDescriptor("customer", target, List.of(), false, false, false, relationship);
    }

    private static String generateWith(final PropertyDescriptor property) {

        return new GraphQlControllerClassGenerator(metadata(fullPlan(), List.of(property)), QueryConfig.disabled(),
            PROCESSOR_NAME).generate().toString();
    }

    private static AdapterPlan fullPlan() {

        return new AdapterPlan(EnumSet.of(InputAdapterKind.GRAPHQL), EnumSet.of(OutputAdapterKind.JPA),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null, null, null, null, null, null,
            new GraphQlDirective("", EnumSet.noneOf(GraphQlOperation.class), true));
    }

    private static EntityMetadata metadata(final AdapterPlan adapterPlan, final List<PropertyDescriptor> properties) {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + ENTITY_SUFFIX))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(properties, List.of())
            .api(CrudOperationSet.all(), REST_PATH)
            .persistence(TABLE_BASE, SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, DISCRIMINATOR, ""), PersistenceConfig.EMPTY)
            .adapterPlan(adapterPlan)
            .build();
    }
}

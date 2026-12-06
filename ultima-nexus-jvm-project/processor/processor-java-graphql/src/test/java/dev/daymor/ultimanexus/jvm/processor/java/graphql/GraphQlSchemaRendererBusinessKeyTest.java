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
import dev.daymor.ultimanexus.jvm.processor.common.BusinessKeyField;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.GraphQlDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the read by business key {@link GraphQlSchemaRenderer} publishes for an entity declaring
 * {@code @BusinessKey}.
 *
 * <p>
 * The field takes one required argument per key property, typed like the property, and is published only for an
 * entity that declares a key and whose surface carries the operation.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GraphQlSchemaRendererBusinessKeyTest {

    /** The query field of the entity's read by business key. */
    private static final String FIELD = "orderByBusinessKey";

    /** The package of the entity. */
    private static final String PACKAGE = "com.example";

    /** The entity's simple name. */
    private static final String ENTITY = "Order";

    /** The first key property. */
    private static final String REFERENCE = "reference";

    /** The indent every rendered schema field carries. */
    private static final String FIELD_INDENT = "    ";

    @Test
    void shouldPublishTheReadWithOneRequiredArgumentForOnePropertyKey() {

        final String schema = render(new GraphQlDirective("", EnumSet.noneOf(GraphQlOperation.class), false),
            BusinessKeyField.of(List.of(new BusinessKeyField.Component(REFERENCE, ClassName.get(String.class)))));

        assertThat(schema).contains(FIELD_INDENT + FIELD + "(reference: String!): Order");
    }

    @Test
    void shouldPublishTheReadWithEveryKeyPropertyForCompoundKey() {

        final String schema = render(new GraphQlDirective("", EnumSet.noneOf(GraphQlOperation.class), false),
            BusinessKeyField.of(List.of(new BusinessKeyField.Component(REFERENCE, ClassName.get(String.class)),
                new BusinessKeyField.Component("revision", ClassName.get(Integer.class)))));

        assertThat(schema).contains(FIELD_INDENT + FIELD + "(reference: String!, revision: Int!): Order");
    }

    @Test
    void shouldPublishNoReadWhenTheEntityDeclaresNoKey() {

        assertThat(
            render(new GraphQlDirective("", EnumSet.noneOf(GraphQlOperation.class), false), BusinessKeyField.NONE))
            .doesNotContain(FIELD);
    }

    @Test
    void shouldPublishNoReadWhenTheSurfaceNamesOtherOperations() {

        final String schema = render(new GraphQlDirective("", EnumSet.of(GraphQlOperation.FIND_BY_ID), false),
            BusinessKeyField.of(List.of(new BusinessKeyField.Component(REFERENCE, ClassName.get(String.class)))));

        assertThat(schema).doesNotContain(FIELD);
    }

    @Test
    void shouldPublishTheReadWhenTheSurfaceNamesIt() {

        final String schema = render(new GraphQlDirective("", EnumSet.of(GraphQlOperation.FIND_BY_BUSINESS_KEY), false),
            BusinessKeyField.of(List.of(new BusinessKeyField.Component(REFERENCE, ClassName.get(String.class)))));

        assertThat(schema).contains(FIELD);
    }

    private static String render(final GraphQlDirective directive, final BusinessKeyField key) {

        final AdapterPlan plan = new AdapterPlan(EnumSet.of(InputAdapterKind.GRAPHQL),
            EnumSet.of(OutputAdapterKind.JPA), EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null,
            null, null, null, null, null, null, directive);
        final ClassName uuid = ClassName.get("java.util", "UUID");
        final EntityMetadata metadata = EntityMetadata.builder()
            .naming(PACKAGE, ENTITY, ClassName.get(PACKAGE, ENTITY), ClassName.get(PACKAGE, ENTITY + "Entity"))
            .idTypeInfo(uuid, uuid)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), "/orders")
            .persistence("orders", SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .adapterPlan(plan)
            .businessKey(key)
            .build();

        return new GraphQlSchemaRenderer(metadata, QueryConfig.disabled()).render();
    }
}

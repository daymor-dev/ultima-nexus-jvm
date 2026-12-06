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
import java.util.Set;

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
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.GraphQlDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryableProperty;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link GraphQlQuerySurface} and the filter input and count
 * field {@link GraphQlSchemaRenderer} publishes from it.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GraphQlQuerySurfaceTest {

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the showcase entity. */
    private static final String ENTITY_NAME = "Order";

    /** The filterable scalar field of the showcase entity. */
    private static final String FILTERED_FIELD = "reference";

    /** The UUID id type the showcase entity is keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The name the filter input type is published under. */
    private static final String FILTER_INPUT = "OrderFilter";

    /** The by-id read operation. */
    private static final String FIND_BY_ID = "FIND_BY_ID";

    /** The page read operation. */
    private static final String FIND_ALL = "FIND_ALL";

    /** The create operation. */
    private static final String SAVE = "SAVE";

    /** The count field's name. */
    private static final String COUNT_NAME = "orderCount";

    /** The count field's declaration, as rendered. */
    private static final String COUNT_FIELD = COUNT_NAME + "(filter: OrderFilter): Long!";

    /** The operations of an entity that serves a page, with no count. */
    private static final CrudOperationSet PAGE_OPERATIONS = CrudOperationSet.of(FIND_BY_ID, FIND_ALL, SAVE);

    @Test
    void shouldDeclareOneInputFieldPerFilterRecordComponentWhenFilterable() {

        final String schema = render(CrudOperationSet.all(), fullScope(), filterable());

        // The input mirrors the typed record field for field, which is what lets the resolver bind it directly.
        assertThat(schema).contains("input " + FILTER_INPUT + " {")
            .contains("referenceEq: String")
            .contains("referenceIn: [String]")
            .contains("or: Boolean");
    }

    @Test
    void shouldTakeTheFilterOnTheListQueryWhenFilterable() {

        final String schema = render(CrudOperationSet.all(), fullScope(), filterable());

        assertThat(schema).contains("before: String, filter: " + FILTER_INPUT + "): OrderConnection!");
    }

    @Test
    void shouldPublishTheCountWhenTheEntityCounts() {

        final String schema = render(CrudOperationSet.all(), fullScope(), filterable());

        assertThat(schema).contains(COUNT_FIELD);
    }

    @Test
    void shouldWithholdFilterAndCountWhenTheStackHasNoFilterChain() {

        final String schema
            = render(CrudOperationSet.of(FIND_BY_ID, FIND_ALL, SAVE), fullScope(), QueryConfig.disabled());

        assertThat(schema).doesNotContain(FILTER_INPUT).doesNotContain(COUNT_NAME);
    }

    // The filter chain an owned page runs through is implied, not declared: nothing is published for a client to call.
    @Test
    void shouldPublishNoFilterInputForTheChainAnOwnedPageImplies() {

        final CrudOperationSet operations = PAGE_OPERATIONS;

        final GraphQlQuerySurface surface = GraphQlQuerySurface
            .of(new GraphQlSurface(metadata(operations, fullScope(), owned())), QueryConfig.disabled());
        final String schema
            = new GraphQlSchemaRenderer(metadata(operations, fullScope(), owned()), QueryConfig.disabled()).render();

        assertThat(surface.filterable()).isFalse();
        assertThat(surface.counted()).isFalse();
        assertThat(schema).doesNotContain(FILTER_INPUT).doesNotContain(COUNT_NAME);
    }

    @Test
    void shouldWithholdTheCountWhenScopedToByIdReads() {

        final GraphQlDirective byIdOnly = new GraphQlDirective("", EnumSet.of(GraphQlOperation.FIND_BY_ID), true);

        final GraphQlQuerySurface surface
            = GraphQlQuerySurface.of(new GraphQlSurface(metadata(CrudOperationSet.all(), byIdOnly)), filterable());

        assertThat(surface.counted()).isFalse();
    }

    @Test
    void shouldBindTheRecordTheRestTransportBindsWhenFilterable() {

        final GraphQlQuerySurface surface
            = GraphQlQuerySurface.of(new GraphQlSurface(metadata(CrudOperationSet.all(), fullScope())), filterable());

        assertThat(surface.filterRecordSimpleName()).isEqualTo("OrderFilterRequest");
    }

    private static QueryConfig filterable() {

        return QueryConfig.of(PACKAGE_NAME, ENTITY_NAME,
            List.of(new QueryableProperty(FILTERED_FIELD, ClassName.get(String.class), false, Set.of("EQ", "IN"))));
    }

    private static GraphQlDirective fullScope() {

        return new GraphQlDirective("", EnumSet.noneOf(GraphQlOperation.class), true);
    }

    private static String render(
        final CrudOperationSet operations, final GraphQlDirective directive, final QueryConfig queryConfig) {

        return new GraphQlSchemaRenderer(metadata(operations, directive), queryConfig).render();
    }

    private static PersistenceFlags owned() {

        return PersistenceFlags.withOwnership(false, false, false,
            new OwnershipConfig(true, FILTERED_FIELD, List.of(), true, "", ""));
    }

    private static EntityMetadata metadata(final CrudOperationSet operations, final GraphQlDirective directive) {

        return metadata(operations, directive, PersistenceFlags.NONE);
    }

    private static EntityMetadata metadata(
        final CrudOperationSet operations, final GraphQlDirective directive, final PersistenceFlags flags) {

        final AdapterPlan plan = new AdapterPlan(EnumSet.of(InputAdapterKind.GRAPHQL),
            EnumSet.of(OutputAdapterKind.JPA), EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null,
            null, null, null, null, null, null, directive);
        final PropertyDescriptor property
            = new PropertyDescriptor(FILTERED_FIELD, ClassName.get(String.class), List.of(), false, false, false, null);

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + "Entity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.of(property), List.of())
            .api(operations, "/orders")
            .persistence("orders", SourceKind.RECORD, flags, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .adapterPlan(plan)
            .build();
    }
}

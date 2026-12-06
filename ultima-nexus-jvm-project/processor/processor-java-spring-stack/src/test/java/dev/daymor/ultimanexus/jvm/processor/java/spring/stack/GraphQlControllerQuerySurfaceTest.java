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
 * Unit tests for the filter and count resolvers of
 * {@link GraphQlControllerClassGenerator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GraphQlControllerQuerySurfaceTest {

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the showcase entity. */
    private static final String ENTITY_NAME = "Order";

    /** Canonical processor name written to {@code @Generated}. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** The UUID id type the showcase entity is keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The count resolver's signature, as emitted. */
    private static final String COUNT_RESOLVER = "public long orderCount(";

    /** The operations of an entity that serves a page, with no count. */
    private static final CrudOperationSet PAGE_OPERATIONS = CrudOperationSet.of("FIND_BY_ID", "FIND_ALL", "SAVE");

    /** The list resolver's call when no criteria are bound. */
    private static final String UNFILTERED_LISTING = "connectionAssembler.assemble(service.findAll(query))";

    /** The filterable scalar field of the showcase entity. */
    private static final String FILTERED_FIELD = "reference";

    @Test
    void shouldBindTheFilterIntoTheTypedRecordWhenListing() {

        final String code = generate(CrudOperationSet.all(), fullScope(), filterable());

        // Binding the record the REST controller binds is what makes a criterion mean the same on both transports.
        assertThat(code).contains("@Argument @Nullable final OrderFilterRequest filter")
            .contains("connectionAssembler.assemble(service.findAll(criteria, query))");
    }

    @Test
    void shouldSelectEveryRowWhenTheFilterIsOmitted() {

        final String code = generate(CrudOperationSet.all(), fullScope(), filterable());

        assertThat(code).contains("filter == null ? FilterRequest.empty() : filter.toFilterRequest()");
    }

    @Test
    void shouldCountThroughTheFilteredCountWhenTheEntityCounts() {

        final String code = generate(CrudOperationSet.all(), fullScope(), filterable());

        assertThat(code).contains(COUNT_RESOLVER).contains("return service.count(criteria)");
    }

    @Test
    void shouldListUnfilteredWhenTheStackHasNoFilterChain() {

        final String code = generate(PAGE_OPERATIONS, fullScope(), QueryConfig.disabled());

        // Without a filter chain the service implements only the unfiltered read, so asking for a filtered one
        // would not compile.
        assertThat(code).contains(UNFILTERED_LISTING).doesNotContain(COUNT_RESOLVER).doesNotContain("FilterRequest");
    }

    // The filtered read the owner narrows the page through is also the service's unfiltered one (it defaults to the
    // filtered read with no criteria), so the resolver calls it as it always did and publishes no argument nobody
    // declared.
    @Test
    void shouldPublishNoFilterArgumentWhenOwnedEntityDeclaresNoQuerySurface() {

        final String code = generateOwned(PAGE_OPERATIONS);

        assertThat(code).contains(UNFILTERED_LISTING)
            .doesNotContain("OrderFilterRequest")
            .doesNotContain(COUNT_RESOLVER);
    }

    @Test
    void shouldWithholdTheCountWhenScopedToByIdReads() {

        final GraphQlDirective byIdOnly = new GraphQlDirective("", EnumSet.of(GraphQlOperation.FIND_BY_ID), true);

        final String code = generate(CrudOperationSet.all(), byIdOnly, filterable());

        assertThat(code).doesNotContain(COUNT_RESOLVER);
    }

    private static QueryConfig filterable() {

        return QueryConfig.of(PACKAGE_NAME, ENTITY_NAME, List.of(
            new QueryableProperty(FILTERED_FIELD, ClassName.get(String.class), false, Set.of("EQ", "STARTS_WITH"))));
    }

    private static GraphQlDirective fullScope() {

        return new GraphQlDirective("", EnumSet.noneOf(GraphQlOperation.class), true);
    }

    private static String generate(
        final CrudOperationSet operations, final GraphQlDirective directive, final QueryConfig queryConfig) {

        return new GraphQlControllerClassGenerator(metadata(operations, directive), queryConfig, PROCESSOR_NAME)
            .generate()
            .toString();
    }

    private static String generateOwned(final CrudOperationSet operations) {

        return new GraphQlControllerClassGenerator(metadata(operations, fullScope(), owned()), QueryConfig.disabled(),
            PROCESSOR_NAME).generate().toString();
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

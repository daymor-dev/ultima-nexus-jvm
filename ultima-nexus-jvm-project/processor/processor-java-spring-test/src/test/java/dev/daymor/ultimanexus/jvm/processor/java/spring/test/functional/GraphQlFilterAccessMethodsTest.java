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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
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
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryableProperty;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SecurityRolesResolver;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.TenantResolverOption;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that the generated GraphQL functional suite mixes in the filter and
 * count assertions exactly when the schema publishes them and a row can be
 * seeded through the create mutation.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GraphQlFilterAccessMethodsTest {

    /** Source package of the fixture entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the fixture entity. */
    private static final String ENTITY_NAME = "Order";

    /** The filterable string field of the fixture entity. */
    private static final String ANCHOR_FIELD = "reference";

    /** The mixin a filterable suite implements. */
    private static final String FILTER_SUITE = "FTGraphQlFilterTest";

    /** The prefix operator, as the schema names it. */
    private static final String STARTS_WITH = "STARTS_WITH";

    /** The mixin of the prefix operator. */
    private static final String STARTS_WITH_SUITE = "FTGraphQlFilterStartsWithTest";

    /** The mixin of the membership operator. */
    private static final String IN_SUITE = "FTGraphQlFilterInTest";

    /** The mixin of the case-insensitive contains operator. */
    private static final String I_CONTAINS_SUITE = "FTGraphQlFilterCaseInsensitiveTest";

    /** The mixin of the inequality operator. */
    private static final String NEQ_SUITE = "FTGraphQlFilterNeqTest";

    /** The mixin a counting suite implements. */
    private static final String COUNT_SUITE = "FTGraphQlCountTest";

    /** The UUID id type the fixture entity is keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The operators the anchor field exposes by default in these tests. */
    private static final Set<String> EQ_AND_STARTS_WITH = Set.of("EQ", STARTS_WITH);

    @Test
    void shouldMixInTheFilterSuiteWhenTheListIsFilterable() {

        final String code = emit(fixture());

        assertThat(code).contains(FILTER_SUITE).contains("return \"" + ANCHOR_FIELD + "\";");
    }

    @Test
    void shouldSeedAndRemoveThroughTheMutationsWhenFilterable() {

        final String code = emit(fixture());

        assertThat(code).contains("return \"createOrder\";")
            .contains("return \"deleteOrder\";")
            .contains("return \"{ reference: \\\"\" + value + \"\\\" }\";");
    }

    @Test
    void shouldMixInTheCountSuiteWhenTheEntityCounts() {

        final String code = emit(fixture());

        assertThat(code).contains(COUNT_SUITE).contains("return \"orderCount\";");
    }

    @Test
    void shouldLeaveOutTheCountSuiteWhenTheEntityDoesNotCount() {

        final Fixture uncounted = new Fixture(fixture().directive(), fixture().properties(),
            CrudOperationSet.of("FIND_BY_ID", "FIND_ALL", "SAVE", "UPDATE_BY_ID", "DELETE_BY_ID"));

        final String code = emit(uncounted);

        assertThat(code).contains(FILTER_SUITE).doesNotContain(COUNT_SUITE);
    }

    @Test
    void shouldMixInSuiteOnlyForOperatorsTheAnchorFieldExposes() {

        final String code = emit(fixture());

        // A curated field gets no suite for the operators it withholds: a test would pass on an argument the schema
        // refuses.
        assertThat(code).contains(STARTS_WITH_SUITE)
            .doesNotContain(IN_SUITE)
            .doesNotContain(I_CONTAINS_SUITE)
            .doesNotContain(NEQ_SUITE);
    }

    @Test
    void shouldMixInTheInequalitySuiteOnlyBesideThePrefixOperatorItIsCombinedWith() {

        final String both = emit(fixture().exposing(Set.of("EQ", "NEQ", STARTS_WITH)));
        final String neqOnly = emit(fixture().exposing(Set.of("EQ", "NEQ")));

        assertThat(both).contains(NEQ_SUITE);
        assertThat(neqOnly).doesNotContain(NEQ_SUITE);
    }

    @Test
    void shouldSampleEveryOtherRequiredFieldWhenSeeding() {

        final String code = emit(fixture().with(scalar("quantity", ClassName.get(Integer.class))));

        assertThat(code).contains("{ quantity: ");
    }

    @Test
    void shouldSampleRequiredFieldPublishedAsStringWhenSeeding() {

        final String code = emit(fixture().with(scalar("trackingId", UUID_TYPE)));

        // The mutation binds its input to a typed class, so a UUID travelling as a string reaches the entity.
        assertThat(code).contains(FILTER_SUITE).contains("{ trackingId: \\\"");
    }

    @Test
    void shouldWithholdTheSuiteWhenRequiredFieldHasNoSample() {

        final String code = emit(fixture().with(scalar("address", ClassName.get(PACKAGE_NAME, "Address"))));

        assertThat(code).doesNotContain(FILTER_SUITE);
    }

    @Test
    void shouldWithholdTheSuiteWhenRequiredLinkCannotBeSet() {

        final String code = emit(fixture().with(requiredLink()));

        assertThat(code).doesNotContain(FILTER_SUITE);
    }

    @Test
    void shouldWithholdTheSuiteWhenTheCreateMutationIsNotPublished() {

        final GraphQlDirective readsOnly
            = new GraphQlDirective("", EnumSet.of(GraphQlOperation.FIND_BY_ID, GraphQlOperation.FIND_ALL), true);

        final String code = emit(new Fixture(readsOnly, fixture().properties(), CrudOperationSet.all()));

        assertThat(code).doesNotContain(FILTER_SUITE);
    }

    private static Fixture fixture() {

        return new Fixture(new GraphQlDirective("", EnumSet.noneOf(GraphQlOperation.class), true),
            List.of(scalar(ANCHOR_FIELD, ClassName.get(String.class))), CrudOperationSet.all());
    }

    private static PropertyDescriptor scalar(final String name, final TypeName type) {

        return new PropertyDescriptor(name, type, List.of(), false, false, false, null);
    }

    private static PropertyDescriptor requiredLink() {

        final ClassName target = ClassName.get(PACKAGE_NAME, "Customer");
        final RelationshipDescriptor relationship = new RelationshipDescriptor(
            new RelationshipKind(RelationshipDescriptor.Type.MANY_TO_ONE, ClassName.get(PACKAGE_NAME, "CustomerEntity"),
                target),
            new RelationshipMapping(false, "", "", false), new RelationshipPersistence(false, List.of(), "", false),
            RelationshipCodegen.NONE);
        return new PropertyDescriptor("customer", target, List.of(), false, false, false, relationship);
    }

    private static String emit(final Fixture fixture) {

        final QueryConfig queryConfig = QueryConfig.of(PACKAGE_NAME, ENTITY_NAME,
            List.of(new QueryableProperty(ANCHOR_FIELD, ClassName.get(String.class), false, fixture.operators())));

        return Objects
            .requireNonNull(EntityGraphQlFunctionalTestEmitter.emit(fixture.metadata(), queryConfig, "test.Processor",
                GenerateTestsConfig.TestProfileConfig.defaults(), new SecurityRolesResolver.SecurityRoles(List.of(),
                    List.of(), List.of(), false, TenantResolverOption.HEADER)))
            .toString();
    }

    /**
     * An entity exposed over GraphQL, built up one property at a time.
     *
     * @param directive  the GraphQL scope.
     * @param properties the entity's properties.
     * @param operations the operations the core enables.
     * @param operators  the operators the anchor field exposes.
     */
    private record Fixture(
        GraphQlDirective directive, List<PropertyDescriptor> properties, CrudOperationSet operations,
        Set<String> operators) {

        /**
         * Defensively copies the properties.
         *
         * @param directive  the GraphQL scope.
         * @param properties the entity's properties.
         * @param operations the operations the core enables.
         * @param operators  the operators the anchor field exposes.
         */
        Fixture {

            properties = List.copyOf(properties);
            operators = Set.copyOf(operators);
        }

        Fixture(
            final GraphQlDirective directive, final List<PropertyDescriptor> properties,
            final CrudOperationSet operations) {

            this(directive, properties, operations, EQ_AND_STARTS_WITH);
        }

        Fixture exposing(final Set<String> exposed) {

            return new Fixture(directive, properties, operations, exposed);
        }

        Fixture with(final PropertyDescriptor property) {

            final List<PropertyDescriptor> extended = new ArrayList<>(List.of(property));
            extended.addAll(properties);
            return new Fixture(directive, extended, operations, operators);
        }

        EntityMetadata metadata() {

            return EntityMetadata.builder()
                .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                    ClassName.get(PACKAGE_NAME, ENTITY_NAME + "Entity"))
                .idTypeInfo(UUID_TYPE, UUID_TYPE)
                .propertyCatalog(properties, List.of())
                .api(operations, "/orders")
                .persistence("orders", SourceKind.RECORD, PersistenceFlags.NONE,
                    new InheritanceInfo("NONE", "dtype", ""), PersistenceConfig.EMPTY)
                .adapterPlan(new AdapterPlan(EnumSet.of(InputAdapterKind.GRAPHQL), EnumSet.of(OutputAdapterKind.JPA),
                    EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null, null, null, null,
                    null, null, directive))
                .build();
        }
    }
}

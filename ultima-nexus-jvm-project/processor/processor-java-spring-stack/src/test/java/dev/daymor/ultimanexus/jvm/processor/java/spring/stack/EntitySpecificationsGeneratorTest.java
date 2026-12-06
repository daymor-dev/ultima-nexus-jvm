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

import java.util.List;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryableProperty;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link EntitySpecificationsGenerator} verifying
 * the {@code {Entity}Specifications} utility-class emission shape.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EntitySpecificationsGeneratorTest {

    /** Sample package the entity lives in. */
    private static final String PACKAGE = "com.example.company";

    /** Sample entity simple name. */
    private static final String ENTITY = "Company";

    /** Canonical processor name. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** Sample property name reused across tests. */
    private static final String NAME = "name";

    /** Sample STARTS_WITH operator label reused across tests. */
    private static final String STARTS_WITH = "STARTS_WITH";

    @Test
    void shouldThrowWhenFilterDisabled() {

        final EntitySpecificationsGenerator gen
            = new EntitySpecificationsGenerator(QueryConfig.disabled(), PROCESSOR_NAME);

        assertThatThrownBy(gen::generate).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void shouldEmitUtilityClassWithStaticFactoryPerOperator() {

        final QueryableProperty nameProp
            = new QueryableProperty(NAME, ClassName.get(String.class), false, Set.of("EQ", "LIKE", STARTS_WITH));
        final QueryConfig config = QueryConfig.of(PACKAGE, ENTITY, List.of(nameProp));

        final String code = new EntitySpecificationsGenerator(config, PROCESSOR_NAME).generate().toString();

        assertThat(code).contains("public final class CompanySpecifications");
        assertThat(code).contains("// Not instantiable");
        assertThat(code).contains("public static Specification<CompanyEntity> nameEq(final String value)");
        assertThat(code).contains("public static Specification<CompanyEntity> nameLike(final String value)");
        assertThat(code).contains("public static Specification<CompanyEntity> nameStartsWith(final String value)");
        assertThat(code).contains("CriterionPredicateFactory.render(criterion, root, query, builder)");
        assertThat(code).contains("FilterCriterion.of(\"name\", Operator.EQ, value)");
    }

    @Test
    void shouldEmitCollectionParameterForInOperator() {

        final QueryableProperty statusProp
            = new QueryableProperty("status", ClassName.get(PACKAGE, "CompanyStatus"), false, Set.of("IN"));
        final QueryConfig config = QueryConfig.of(PACKAGE, ENTITY, List.of(statusProp));

        final String code = new EntitySpecificationsGenerator(config, PROCESSOR_NAME).generate().toString();

        assertThat(code)
            .contains("public static Specification<CompanyEntity> statusIn(final Collection<CompanyStatus>");
        assertThat(code).contains("FilterCriterion.in(\"status\", Operator.IN");
    }

    @Test
    void shouldEmitTwoArgFactoryForBetweenOperator() {

        final QueryableProperty createdAt
            = new QueryableProperty("createdAt", ClassName.get("java.time", "Instant"), false, Set.of("BETWEEN"));
        final QueryConfig config = QueryConfig.of(PACKAGE, ENTITY, List.of(createdAt));

        final String code = new EntitySpecificationsGenerator(config, PROCESSOR_NAME).generate().toString();

        assertThat(code).contains("public static Specification<CompanyEntity> createdAtBetween(final Instant low,");
        assertThat(code).contains("final Instant high");
        assertThat(code).contains("FilterCriterion.of(\"createdAt\", Operator.BETWEEN, low, high)");
    }

    @Test
    void shouldEmitNoArgFactoryForNullaryOperators() {

        final QueryableProperty nameProp
            = new QueryableProperty(NAME, ClassName.get(String.class), true, Set.of("IS_NULL", "IS_NOT_NULL"));
        final QueryConfig config = QueryConfig.of(PACKAGE, ENTITY, List.of(nameProp));

        final String code = new EntitySpecificationsGenerator(config, PROCESSOR_NAME).generate().toString();

        assertThat(code).contains("public static Specification<CompanyEntity> nameIsNull()");
        assertThat(code).contains("public static Specification<CompanyEntity> nameIsNotNull()");
        assertThat(code).contains("FilterCriterion.of(\"name\", Operator.IS_NULL)");
    }

    @Test
    void shouldFlattenRelationshipPathsToCamelCaseMethodNames() {

        final QueryableProperty companyName
            = new QueryableProperty("company.name", ClassName.get(String.class), false, Set.of(STARTS_WITH));
        final QueryConfig config = QueryConfig.of(PACKAGE, "Department", List.of(companyName));

        final String code = new EntitySpecificationsGenerator(config, PROCESSOR_NAME).generate().toString();

        assertThat(code).contains("companyNameStartsWith(final String value)");
        assertThat(code).contains("FilterCriterion.of(\"company.name\", Operator.STARTS_WITH, value)");
    }
}

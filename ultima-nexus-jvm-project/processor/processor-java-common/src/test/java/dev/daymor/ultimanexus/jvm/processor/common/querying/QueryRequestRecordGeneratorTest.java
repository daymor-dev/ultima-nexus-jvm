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

package dev.daymor.ultimanexus.jvm.processor.common.querying;

import java.util.List;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link QueryRequestRecordGenerator} verifying
 * the typed {@code {Entity}FilterRequest} record emission shape.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class QueryRequestRecordGeneratorTest {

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

    /** Sample LIKE operator label reused across tests. */
    private static final String LIKE = "LIKE";

    /** Sample I_EQ operator label reused across tests. */
    private static final String I_EQ = "I_EQ";

    /** Sample I_LIKE operator label reused across tests. */
    private static final String I_LIKE = "I_LIKE";

    /** Sample I_STARTS_WITH operator label reused across tests. */
    private static final String I_STARTS_WITH = "I_STARTS_WITH";

    /** Sample I_ENDS_WITH operator label reused across tests. */
    private static final String I_ENDS_WITH = "I_ENDS_WITH";

    /** Sample I_CONTAINS operator label reused across tests. */
    private static final String I_CONTAINS = "I_CONTAINS";

    /** Sample NOT_LIKE operator label reused across tests. */
    private static final String NOT_LIKE = "NOT_LIKE";

    /** Sample NOT_CONTAINS operator label reused across tests. */
    private static final String NOT_CONTAINS = "NOT_CONTAINS";

    /** Sample NOT_IN operator label reused across tests. */
    private static final String NOT_IN = "NOT_IN";

    /** Sample CONTAINS operator label reused across tests. */
    private static final String CONTAINS = "CONTAINS";

    /** Simple name of {@code java.time.Instant} reused across between-shape tests. */
    private static final String INSTANT_SIMPLE_NAME = "Instant";

    /** Package name of {@code java.time.Instant} reused across between-shape tests. */
    private static final String INSTANT_PACKAGE = "java.time";

    /** Property name reused across between-shape tests. */
    private static final String CREATED_AT = "createdAt";

    @Test
    void shouldThrowWhenFilterDisabled() {

        final QueryRequestRecordGenerator gen = new QueryRequestRecordGenerator(QueryConfig.disabled(), PROCESSOR_NAME);

        assertThatThrownBy(gen::renderSource).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void shouldEmitTypedRecordImplementingTypedFilterRequest() {

        final QueryableProperty nameProp
            = new QueryableProperty(NAME, ClassName.get(String.class), false, Set.of("EQ", LIKE, STARTS_WITH));
        final QueryConfig config = QueryConfig.of(PACKAGE, ENTITY, List.of(nameProp));

        final String code = new QueryRequestRecordGenerator(config, PROCESSOR_NAME).renderSource();

        assertThat(code).contains("public record CompanyFilterRequest");
        assertThat(code).contains("implements TypedFilterRequest");
        assertThat(code).contains("@Generated");
        assertThat(code).contains("String nameEq");
        assertThat(code).contains("String nameLike");
        assertThat(code).contains("String nameStartsWith");
        assertThat(code).contains("public FilterRequest toFilterRequest()");
        assertThat(code).contains("FilterCriterion.of(\"name\", Operator.EQ, nameEq)");
    }

    @Test
    void shouldEmitStaticEmptyFactoryConstructingAnAllNullRequest() {

        final QueryableProperty nameProp
            = new QueryableProperty(NAME, ClassName.get(String.class), false, Set.of("EQ", LIKE, STARTS_WITH));
        final QueryConfig config = QueryConfig.of(PACKAGE, ENTITY, List.of(nameProp));

        final String code = new QueryRequestRecordGenerator(config, PROCESSOR_NAME).renderSource();

        assertThat(code).contains("public static CompanyFilterRequest empty()");
        assertThat(code).contains("return new CompanyFilterRequest(null, null, null, null)");
    }

    @Test
    void shouldEmitListComponentForInOperator() {

        final QueryableProperty statusProp
            = new QueryableProperty("status", ClassName.get(PACKAGE, "CompanyStatus"), false, Set.of("IN"));
        final QueryConfig config = QueryConfig.of(PACKAGE, ENTITY, List.of(statusProp));

        final String code = new QueryRequestRecordGenerator(config, PROCESSOR_NAME).renderSource();

        assertThat(code).contains("List<CompanyStatus> statusIn");
        assertThat(code).contains("FilterCriterion.in(\"status\", Operator.IN");
    }

    @Test
    void shouldEmitTwoComponentsForBetweenOperator() {

        final QueryableProperty createdAt = new QueryableProperty(CREATED_AT,
            ClassName.get(INSTANT_PACKAGE, INSTANT_SIMPLE_NAME), false, Set.of("BETWEEN"));
        final QueryConfig config = QueryConfig.of(PACKAGE, ENTITY, List.of(createdAt));

        final String code = new QueryRequestRecordGenerator(config, PROCESSOR_NAME).renderSource();

        assertThat(code).contains("Instant createdAtBetweenStart");
        assertThat(code).contains("Instant createdAtBetweenEnd");
        assertThat(code).contains(
            "FilterCriterion.of(\"createdAt\", Operator.BETWEEN, createdAtBetweenStart, " + "createdAtBetweenEnd)");
    }

    @Test
    void shouldFlattenRelationshipPathsToCamelCaseComponentNames() {

        final QueryableProperty companyName
            = new QueryableProperty("company.name", ClassName.get(String.class), false, Set.of("EQ", STARTS_WITH));
        final QueryConfig config = QueryConfig.of(PACKAGE, "Department", List.of(companyName));

        final String code = new QueryRequestRecordGenerator(config, PROCESSOR_NAME).renderSource();

        assertThat(code).contains("String companyNameEq");
        assertThat(code).contains("String companyNameStartsWith");
        assertThat(code).contains("FilterCriterion.of(\"company.name\", Operator.EQ, companyNameEq)");
    }

    @Test
    void shouldEmitBooleanComponentForNullaryOperators() {

        final QueryableProperty nameProp
            = new QueryableProperty(NAME, TypeName.get(String.class), true, Set.of("IS_NULL", "IS_NOT_NULL"));
        final QueryConfig config = QueryConfig.of(PACKAGE, ENTITY, List.of(nameProp));

        final String code = new QueryRequestRecordGenerator(config, PROCESSOR_NAME).renderSource();

        assertThat(code).contains("Boolean nameIsNull");
        assertThat(code).contains("Boolean nameIsNotNull");
        assertThat(code).contains("FilterCriterion.of(\"name\", Operator.IS_NULL)");
        assertThat(code).contains("FilterCriterion.of(\"name\", Operator.IS_NOT_NULL)");
    }

    @Test
    void shouldEmitMemberOfAndContainsAllForElementCollection() {

        final QueryableProperty tagsProp = new QueryableProperty("tags", ClassName.get(String.class), false,
            Set.of("MEMBER_OF", "CONTAINS_ALL", "SIZE_EQ", "IS_EMPTY"),
            QueryableProperty.ShapeKind.COLLECTION_ATTRIBUTE);
        final QueryConfig config = QueryConfig.of(PACKAGE, ENTITY, List.of(tagsProp));

        final String code = new QueryRequestRecordGenerator(config, PROCESSOR_NAME).renderSource();

        assertThat(code).contains("String tagsMemberOf");
        assertThat(code).contains("List<String> tagsContainsAll");
        assertThat(code).contains("Integer tagsSizeEq");
        assertThat(code).contains("Boolean tagsIsEmpty");
        assertThat(code).contains("FilterCriterion.of(\"tags\", Operator.MEMBER_OF, tagsMemberOf)");
        assertThat(code).contains("FilterCriterion.in(\"tags\", Operator.CONTAINS_ALL");
        assertThat(code).contains("FilterCriterion.of(\"tags\", Operator.SIZE_EQ, tagsSizeEq)");
        assertThat(code).contains("FilterCriterion.of(\"tags\", Operator.IS_EMPTY)");
    }

    @Test
    void shouldEmitTopLevelOrFlagComponentAndPropagateToFilterRequest() {

        final QueryableProperty nameProp
            = new QueryableProperty(NAME, ClassName.get(String.class), false, Set.of("EQ"));
        final QueryConfig config = QueryConfig.of(PACKAGE, ENTITY, List.of(nameProp));

        final String code = new QueryRequestRecordGenerator(config, PROCESSOR_NAME).renderSource();

        assertThat(code).contains("Boolean or");
        assertThat(code).contains("return FilterRequest.of(criteria, Boolean.TRUE.equals(or));");
    }

    @Test
    void shouldEmitStringContainsAsSubstringOperator() {

        final QueryableProperty nameProp
            = new QueryableProperty(NAME, ClassName.get(String.class), false, Set.of(CONTAINS));
        final QueryConfig config = QueryConfig.of(PACKAGE, ENTITY, List.of(nameProp));

        final String code = new QueryRequestRecordGenerator(config, PROCESSOR_NAME).renderSource();

        assertThat(code).contains("String nameContains");
        assertThat(code).contains("FilterCriterion.of(\"name\", Operator.CONTAINS, nameContains)");
    }

    @Test
    void shouldEmitCaseInsensitiveOperatorComponents() {

        final QueryableProperty nameProp = new QueryableProperty(NAME, ClassName.get(String.class), false,
            Set.of(I_EQ, I_LIKE, I_STARTS_WITH, I_ENDS_WITH, I_CONTAINS));
        final QueryConfig config = QueryConfig.of(PACKAGE, ENTITY, List.of(nameProp));

        final String code = new QueryRequestRecordGenerator(config, PROCESSOR_NAME).renderSource();

        assertThat(code).contains("String nameIEq");
        assertThat(code).contains("String nameILike");
        assertThat(code).contains("String nameIStartsWith");
        assertThat(code).contains("String nameIEndsWith");
        assertThat(code).contains("String nameIContains");
        assertThat(code).contains("FilterCriterion.of(\"name\", Operator.I_EQ, nameIEq)");
        assertThat(code).contains("FilterCriterion.of(\"name\", Operator.I_CONTAINS, nameIContains)");
    }

    @Test
    void shouldEmitNotPrefixedNegationOperatorComponents() {

        final QueryableProperty nameProp
            = new QueryableProperty(NAME, ClassName.get(String.class), false, Set.of(NOT_LIKE, NOT_CONTAINS, NOT_IN));
        final QueryConfig config = QueryConfig.of(PACKAGE, ENTITY, List.of(nameProp));

        final String code = new QueryRequestRecordGenerator(config, PROCESSOR_NAME).renderSource();

        assertThat(code).contains("String nameNotLike");
        assertThat(code).contains("String nameNotContains");
        assertThat(code).contains("List<String> nameNotIn");
        assertThat(code).contains("FilterCriterion.of(\"name\", Operator.NOT_LIKE, nameNotLike)");
        assertThat(code).contains("FilterCriterion.of(\"name\", Operator.NOT_CONTAINS, nameNotContains)");
        assertThat(code).contains("FilterCriterion.in(\"name\", Operator.NOT_IN");
    }

    @Test
    void shouldEmitTwoComponentsForNotBetweenOperator() {

        final QueryableProperty createdAt = new QueryableProperty(CREATED_AT,
            ClassName.get(INSTANT_PACKAGE, INSTANT_SIMPLE_NAME), false, Set.of("NOT_BETWEEN"));
        final QueryConfig config = QueryConfig.of(PACKAGE, ENTITY, List.of(createdAt));

        final String code = new QueryRequestRecordGenerator(config, PROCESSOR_NAME).renderSource();

        assertThat(code).contains("Instant createdAtNotBetweenStart");
        assertThat(code).contains("Instant createdAtNotBetweenEnd");
        assertThat(code).contains("FilterCriterion.of(\"createdAt\", Operator.NOT_BETWEEN, "
            + "createdAtNotBetweenStart, createdAtNotBetweenEnd)");
    }
}

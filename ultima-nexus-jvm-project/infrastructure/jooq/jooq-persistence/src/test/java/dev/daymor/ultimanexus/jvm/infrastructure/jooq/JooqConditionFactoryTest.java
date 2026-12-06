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

package dev.daymor.ultimanexus.jvm.infrastructure.jooq;

import java.util.List;
import java.util.UUID;

import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.SQLDialect;
import org.jooq.Table;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link JooqConditionFactory}, rendering each translated
 * {@link Condition} to SQL through a parsing {@link DSLContext} so the
 * generated predicate is asserted by its rendered form rather than by jOOQ
 * internals.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JooqConditionFactoryTest {

    /** A non-executing jOOQ context used only to render conditions to SQL. */
    private static final DSLContext DSL_CONTEXT = DSL.using(SQLDialect.POSTGRES);

    /** A table with the columns the criteria reference, parsed from DDL so {@code field(name)} resolves. */
    private static final Table<?> ACCOUNT
        = DSL_CONTEXT.meta("create table account (id uuid, reference varchar, branch_id uuid)").getTables().get(0);

    /** The reference field name shared across criteria. */
    private static final String REFERENCE = "reference";

    private static String renderedSql(final Condition condition) {

        return DSL_CONTEXT.renderInlined(condition);
    }

    @Test
    void shouldMatchEveryRowWhenFilterEmpty() {

        final Condition condition = JooqConditionFactory.toCondition(ACCOUNT, FilterRequest.empty());

        assertThat(renderedSql(condition)).isEqualTo("true");
    }

    @Test
    void shouldRenderEqualsWhenEqOperatorGiven() {

        final FilterRequest filter = FilterRequest.of(FilterCriterion.of(REFERENCE, Operator.EQ, "REF-1"));

        final Condition condition = JooqConditionFactory.toCondition(ACCOUNT, filter);

        assertThat(renderedSql(condition)).isEqualTo("account.reference = 'REF-1'");
    }

    @Test
    void shouldRenderContainsWhenContainsOperatorGiven() {

        final FilterRequest filter = FilterRequest.of(FilterCriterion.of(REFERENCE, Operator.CONTAINS, "RE"));

        final Condition condition = JooqConditionFactory.toCondition(ACCOUNT, filter);

        assertThat(renderedSql(condition)).contains("account.reference like").contains("'RE'");
    }

    @Test
    void shouldRenderInWhenInOperatorGiven() {

        final FilterRequest filter = FilterRequest.of(FilterCriterion.in(REFERENCE, Operator.IN, List.of("A", "B")));

        final Condition condition = JooqConditionFactory.toCondition(ACCOUNT, filter);

        assertThat(renderedSql(condition)).isEqualTo("account.reference in ('A', 'B')");
    }

    @Test
    void shouldRenderIsNullWhenIsNullOperatorGiven() {

        final FilterRequest filter = FilterRequest.of(FilterCriterion.of(REFERENCE, Operator.IS_NULL));

        final Condition condition = JooqConditionFactory.toCondition(ACCOUNT, filter);

        assertThat(renderedSql(condition)).isEqualTo("account.reference is null");
    }

    @Test
    void shouldCombineWithOrWhenRequestIsOrCombined() {

        final FilterRequest filter = FilterRequest.any(FilterCriterion.of(REFERENCE, Operator.EQ, "A"),
            FilterCriterion.of(REFERENCE, Operator.EQ, "B"));

        final Condition condition = JooqConditionFactory.toCondition(ACCOUNT, filter);

        assertThat(renderedSql(condition)).contains(" or ");
    }

    // The generated filter names a to-one as `branch.id`, which the table holds as its foreign-key column.
    @Test
    void shouldFilterTheForeignKeyColumnWhenTheFilterNamesToOneIdentifier() {

        final UUID north = UUID.fromString("7b804c18-fd24-4a72-b7b3-a8476ea1d629");
        final FilterRequest filter = FilterRequest.of(FilterCriterion.in("branch.id", Operator.IN, List.of(north)));

        final Condition condition = JooqConditionFactory.toCondition(ACCOUNT, filter);

        assertThat(renderedSql(condition)).startsWith("account.branch_id in (").contains(north.toString());
    }

    @Test
    void shouldRefuseNestedPathDeeperThanToOneIdentifier() {

        final String deeper = "branch.name";
        final FilterRequest filter = FilterRequest.of(FilterCriterion.of(deeper, Operator.EQ, "North"));

        assertThatThrownBy(() -> JooqConditionFactory.toCondition(ACCOUNT, filter))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining(deeper);
    }

    @Test
    void shouldRejectCollectionOperatorWhenUnsupportedByFlatTable() {

        final FilterRequest filter = FilterRequest.of(FilterCriterion.of(REFERENCE, Operator.SIZE_EQ, 1));

        assertThatThrownBy(() -> JooqConditionFactory.toCondition(ACCOUNT, filter))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("SIZE_EQ");
    }
}

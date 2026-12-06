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

package dev.daymor.ultimanexus.jvm.infrastructure.jdbc;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.relational.core.mapping.RelationalPersistentEntity;
import org.springframework.data.relational.core.mapping.RelationalPersistentProperty;
import org.springframework.data.relational.core.sql.SqlIdentifier;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willReturn;

/**
 * Unit tests for {@link JdbcFilterSql}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class JdbcFilterSqlTest {

    /** The mapped property name filters address. */
    private static final String NAME_PROPERTY = "name";

    /** The column {@link #NAME_PROPERTY} maps to. */
    private static final String NAME_COLUMN = "berth_name";

    /** The value bound by the equality tests. */
    private static final String NAME_VALUE = "north-quay";

    /** A value shaped like SQL, proving values are bound rather than inlined. */
    private static final String INJECTION_VALUE = "'; DROP TABLE berth; --";

    /** A field naming no mapped property. */
    private static final String UNMAPPED_FIELD = "unmapped";

    /** The mapped property holding a row's owner. */
    private static final String OWNER_PROPERTY = "owner";

    /** The mapped property holding the published flag. */
    private static final String PUBLISHED_PROPERTY = "shared";

    /** The subject an owned scope is resolved for. */
    private static final String ALICE = "alice";

    /** The placeholder the visibility restriction is bound under. */
    private static final String VISIBLE_PLACEHOLDER = "visibleState";

    /** The placeholder the scope's owner is bound under. */
    private static final String OWNER_PLACEHOLDER = "scopeOwner";

    /** The mapped entity supplying column names. */
    @Mock
    private RelationalPersistentEntity<?> entity;

    /** The mapped name property filters resolve against. */
    @Mock
    private RelationalPersistentProperty nameProperty;

    /** The mapped soft-delete flag property. */
    @Mock
    private RelationalPersistentProperty deletedProperty;

    /** The mapped owner property an owned aggregate is narrowed on. */
    @Mock
    private RelationalPersistentProperty ownerProperty;

    /** The mapped published-flag property a publishing scope also reads. */
    @Mock
    private RelationalPersistentProperty publishedProperty;

    @Test
    void shouldFilterOnTheForeignKeyColumnWhenThePathNamesToOneIdentifier() {

        willReturn(nameProperty).given(entity).getPersistentProperty("dock");
        given(nameProperty.getColumnName()).willReturn(SqlIdentifier.unquoted("dock_id"));

        final JdbcFilterSql rendered
            = JdbcFilterSql.render(entity, FilterRequest.of(FilterCriterion.of("dock.id", Operator.EQ, "d1")));

        assertThat(rendered.whereClause()).isEqualTo("\"dock_id\" = :p0");
    }

    @Test
    void shouldRequireVisibleRowsAloneWhenFilterIsEmptyAndRowsAreConfined() {

        givenDeletedColumn();

        final JdbcFilterSql rendered = JdbcFilterSql.render(entity, FilterRequest.empty()).visibleOnly(entity);

        assertThat(rendered.whereClause()).isEqualTo("\"deleted\" = :" + VISIBLE_PLACEHOLDER);
        assertThat(rendered.parameters()).containsExactly(Map.entry(VISIBLE_PLACEHOLDER, Boolean.FALSE));
    }

    @Test
    void shouldParenthesiseDisjunctionWhenRowsAreConfinedToVisible() {

        givenNameColumn();
        givenDeletedColumn();
        final FilterRequest widened = FilterRequest.of(List.of(FilterCriterion.of(NAME_PROPERTY, Operator.EQ, "a"),
            FilterCriterion.of(NAME_PROPERTY, Operator.EQ, "b")), true);

        final JdbcFilterSql rendered = JdbcFilterSql.render(entity, widened).visibleOnly(entity);

        assertThat(rendered.whereClause())
            .as("a row matching the first term must not escape the visibility restriction")
            .isEqualTo("(\"berth_name\" = :p0 OR \"berth_name\" = :p1) AND \"deleted\" = :" + VISIBLE_PLACEHOLDER);
        assertThat(rendered.parameters()).containsEntry("p0", "a").containsEntry(VISIBLE_PLACEHOLDER, Boolean.FALSE);
    }

    @Test
    void shouldReturnEmptyClauseWhenFilterIsEmpty() {

        final JdbcFilterSql rendered = JdbcFilterSql.render(entity, FilterRequest.empty());

        assertThat(rendered.whereClause()).isEmpty();
        assertThat(rendered.parameters()).isEmpty();
    }

    @Test
    void shouldBindValueAsNamedParameterWhenRenderingEquality() {

        givenNameColumn();

        final JdbcFilterSql rendered = render(Operator.EQ, NAME_VALUE);

        assertThat(rendered.whereClause()).isEqualTo("\"berth_name\" = :p0");
        assertThat(rendered.parameters()).containsExactly(Map.entry("p0", NAME_VALUE));
    }

    @Test
    void shouldNeverInlineValueTextWhenValueLooksLikeSql() {

        givenNameColumn();

        final JdbcFilterSql rendered = render(Operator.EQ, INJECTION_VALUE);

        assertThat(rendered.whereClause()).as("value never reaches the statement").doesNotContain("DROP TABLE");
        assertThat(rendered.parameters()).containsValue(INJECTION_VALUE);
    }

    @Test
    void shouldApplyWildcardsFromOperatorWhenRenderingContains() {

        givenNameColumn();

        final JdbcFilterSql rendered = render(Operator.CONTAINS, "quay");

        assertThat(rendered.whereClause()).isEqualTo("\"berth_name\" LIKE :p0");
        assertThat(rendered.parameters()).containsValue("%quay%");
    }

    @Test
    void shouldFoldBothSidesWhenRenderingCaseInsensitiveEquality() {

        givenNameColumn();

        final JdbcFilterSql rendered = render(Operator.I_EQ, "North-Quay");

        assertThat(rendered.whereClause()).isEqualTo("LOWER(\"berth_name\") = LOWER(:p0)");
    }

    @Test
    void shouldRenderNullCheckWithoutParameterWhenOperatorIsNullary() {

        givenNameColumn();

        final JdbcFilterSql rendered = JdbcFilterSql.render(entity,
            FilterRequest.of(new FilterCriterion(NAME_PROPERTY, Operator.IS_NULL, List.of())));

        assertThat(rendered.whereClause()).isEqualTo("\"berth_name\" IS NULL");
        assertThat(rendered.parameters()).isEmpty();
    }

    @Test
    void shouldRejectFieldWhenItNamesNoMappedProperty() {

        given(entity.getPersistentProperty(UNMAPPED_FIELD)).willReturn(null);

        assertThatThrownBy(
            () -> JdbcFilterSql.render(entity, FilterRequest.of(FilterCriterion.of(UNMAPPED_FIELD, Operator.EQ, "x"))))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining(UNMAPPED_FIELD);
    }

    // Rendered without the outer parentheses the owner predicate would bind to the last disjunct only,
    // and every row matching the first name would be aggregated whoever owned it.
    @Test
    void shouldKeepTheOwnerPredicateOutsideTheFilterDisjunction() {

        givenNameColumn();
        givenOwnerColumn();
        final FilterRequest widened = FilterRequest.of(List.of(FilterCriterion.of(NAME_PROPERTY, Operator.EQ, "a"),
            FilterCriterion.of(NAME_PROPERTY, Operator.EQ, "b")), true);

        final JdbcFilterSql rendered = JdbcFilterSql.render(entity, widened)
            .ownedBy(entity, OwnershipScope.ownedOnly(ALICE), OWNER_PROPERTY, "");

        assertThat(rendered.whereClause())
            .isEqualTo("(\"berth_name\" = :p0 OR \"berth_name\" = :p1) AND (\"owner\" = :scopeOwner)");
        assertThat(rendered.parameters()).containsEntry(OWNER_PLACEHOLDER, ALICE).containsEntry("p0", "a");
    }

    @Test
    void shouldAdmitTheSharedRowsAsOneGroupWhenTheScopeReadsThem() {

        givenOwnerColumn();

        final JdbcFilterSql rendered = JdbcFilterSql.render(entity, FilterRequest.empty())
            .ownedBy(entity, OwnershipScope.ownedAndShared(ALICE), OWNER_PROPERTY, "");

        assertThat(rendered.whereClause()).isEqualTo("(\"owner\" = :scopeOwner OR \"owner\" IS NULL)");
        assertThat(rendered.parameters()).containsExactly(Map.entry(OWNER_PLACEHOLDER, ALICE));
    }

    @Test
    void shouldAdmitThePublishedRowsAsOneGroupWhenTheScopeReadsThem() {

        givenOwnerColumn();
        willReturn(publishedProperty).given(entity).getPersistentProperty(PUBLISHED_PROPERTY);
        given(publishedProperty.getColumnName()).willReturn(SqlIdentifier.unquoted(PUBLISHED_PROPERTY));

        final JdbcFilterSql rendered = JdbcFilterSql.render(entity, FilterRequest.empty())
            .ownedBy(entity, OwnershipScope.ownedOnly(ALICE).withPublished(), OWNER_PROPERTY, PUBLISHED_PROPERTY);

        assertThat(rendered.whereClause()).isEqualTo("(\"owner\" = :scopeOwner OR \"shared\" = TRUE)");
    }

    @Test
    void shouldNotReadThePublishedFlagWhenTheScopeIsWritable() {

        givenOwnerColumn();

        final JdbcFilterSql rendered = JdbcFilterSql.render(entity, FilterRequest.empty())
            .ownedBy(entity, OwnershipScope.ownedOnly(ALICE).withPublished().writable(), OWNER_PROPERTY,
                PUBLISHED_PROPERTY);

        assertThat(rendered.whereClause()).isEqualTo("(\"owner\" = :scopeOwner)");
    }

    @Test
    void shouldMatchNoRowWhenTheScopeIsClosed() {

        givenOwnerColumn();

        final JdbcFilterSql rendered = JdbcFilterSql.render(entity, FilterRequest.empty())
            .ownedBy(entity, OwnershipScope.closed(), OWNER_PROPERTY, "");

        assertThat(rendered.whereClause()).isEqualTo("(\"owner\" IS NULL AND \"owner\" IS NOT NULL)");
        assertThat(rendered.parameters()).isEmpty();
    }

    private void givenOwnerColumn() {

        willReturn(ownerProperty).given(entity).getPersistentProperty(OWNER_PROPERTY);
        given(ownerProperty.getColumnName()).willReturn(SqlIdentifier.unquoted(OWNER_PROPERTY));
    }

    private JdbcFilterSql render(final Operator operator, final Object value) {

        return JdbcFilterSql.render(entity, FilterRequest.of(FilterCriterion.of(NAME_PROPERTY, operator, value)));
    }

    private void givenDeletedColumn() {

        willReturn(deletedProperty).given(entity).getPersistentProperty(JdbcSoftDelete.DELETED);
        given(deletedProperty.getColumnName()).willReturn(SqlIdentifier.unquoted(JdbcSoftDelete.DELETED));
    }

    private void givenNameColumn() {

        willReturn(nameProperty).given(entity).getPersistentProperty(NAME_PROPERTY);
        given(nameProperty.getColumnName()).willReturn(SqlIdentifier.unquoted(NAME_COLUMN));
    }
}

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

package dev.daymor.ultimanexus.jvm.infrastructure.relational;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.query.CriteriaDefinition.Comparator;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link RelationalCriteriaFactory}, asserting each translated
 * {@link Criteria} by its rendered string form.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RelationalCriteriaFactoryTest {

    /** The full-text field name. */
    private static final String SEARCH_VECTOR = "searchVector";

    /** The full-text term. */
    private static final String SEARCH_TERM = "term";

    /** The reference field name shared across criteria. */
    private static final String REFERENCE = "reference";

    /** The amount field name shared across ordering criteria. */
    private static final String AMOUNT = "amount";

    /** A reference value reused across equality criteria. */
    private static final String REF_VALUE = "REF-1";

    /** A path two hops deep, which a row cannot answer from its own columns. */
    private static final String DEEP_PATH = "album.artist.id";

    /** The rendered equality criterion reused across assertions. */
    private static final String RENDERED_EQ = "reference = 'REF-1'";

    @Test
    void shouldMatchEveryRowWhenFilterEmpty() {

        final Criteria criteria = RelationalCriteriaFactory.toCriteria(FilterRequest.empty());

        assertThat(criteria.isEmpty()).isTrue();
    }

    @Test
    void shouldRenderEqualsWhenEqOperatorGiven() {

        final FilterRequest filter = FilterRequest.of(FilterCriterion.of(REFERENCE, Operator.EQ, REF_VALUE));

        final Criteria criteria = RelationalCriteriaFactory.toCriteria(filter);

        assertThat(criteria.toString()).isEqualTo(RENDERED_EQ);
    }

    @Test
    void shouldQueryTheForeignKeyColumnWhenFilteringTheRelationshipById() {

        final FilterRequest filter = FilterRequest.of(FilterCriterion.of("playlistEntry.id", Operator.EQ, REF_VALUE));

        final Criteria criteria = RelationalCriteriaFactory.toCriteria(filter);

        // The generated filter names the relationship as a path; the row holds it as a column.
        assertThat(criteria.toString()).isEqualTo("playlist_entry_id = '" + REF_VALUE + "'");
    }

    @Test
    void shouldRefuseTheNestedPathBeyondTheRelatedIdRatherThanRenderItIntoSql() {

        final FilterRequest filter = FilterRequest.of(FilterCriterion.of(DEEP_PATH, Operator.EQ, REF_VALUE));

        assertThatThrownBy(() -> RelationalCriteriaFactory.toCriteria(filter))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining(DEEP_PATH)
            .hasMessageContaining("<relationship>.id");
    }

    @Test
    void shouldRenderGreaterThanOrEqualsWhenGteOperatorGiven() {

        final FilterRequest filter = FilterRequest.of(FilterCriterion.of(AMOUNT, Operator.GTE, 100));

        final Criteria criteria = RelationalCriteriaFactory.toCriteria(filter);

        assertThat(criteria.toString()).isEqualTo("amount >= 100");
    }

    @Test
    void shouldRenderContainsLikePatternWhenContainsOperatorGiven() {

        final FilterRequest filter = FilterRequest.of(FilterCriterion.of(REFERENCE, Operator.CONTAINS, "RE"));

        final Criteria criteria = RelationalCriteriaFactory.toCriteria(filter);

        assertThat(criteria.toString()).isEqualTo("reference LIKE '%RE%'");
    }

    @Test
    void shouldDecomposeBetweenIntoRangeWhenBetweenOperatorGiven() {

        final FilterRequest filter = FilterRequest.of(FilterCriterion.of(AMOUNT, Operator.BETWEEN, 10, 20));

        final Criteria criteria = RelationalCriteriaFactory.toCriteria(filter);

        assertThat(criteria.toString()).contains("amount >= 10").contains("AND").contains("amount <= 20");
    }

    @Test
    void shouldRenderInWhenInOperatorGiven() {

        final FilterRequest filter = FilterRequest.of(FilterCriterion.in(REFERENCE, Operator.IN, List.of("A", "B")));

        final Criteria criteria = RelationalCriteriaFactory.toCriteria(filter);

        assertThat(criteria.toString()).contains("reference IN");
    }

    @Test
    void shouldCombineWithAndWhenMultipleCriteriaGiven() {

        final FilterRequest filter = FilterRequest.of(
            List.of(FilterCriterion.of(REFERENCE, Operator.EQ, REF_VALUE), FilterCriterion.of(AMOUNT, Operator.GT, 5)));

        final Criteria criteria = RelationalCriteriaFactory.toCriteria(filter);

        assertThat(criteria.toString()).contains(RENDERED_EQ).contains("AND").contains("amount > 5");
    }

    @Test
    void shouldFoldBothSidesWhenOperatorIsCaseInsensitive() {

        final FilterRequest filter = FilterRequest.of(FilterCriterion.of(REFERENCE, Operator.I_EQ, "ref-1"));

        final Criteria criteria = RelationalCriteriaFactory.toCriteria(filter);

        assertThat(criteria.isIgnoreCase()).as("case-insensitive equality folds both sides").isTrue();
    }

    @Test
    void shouldTranslateNegatedLikeWhenOperatorIsNotLike() {

        final FilterRequest filter = FilterRequest.of(FilterCriterion.of(REFERENCE, Operator.NOT_LIKE, "X%"));

        final Criteria criteria = RelationalCriteriaFactory.toCriteria(filter);

        assertThat(criteria.getComparator()).as("NOT LIKE comparator").isEqualTo(Comparator.NOT_LIKE);
    }

    @Test
    void shouldApplyOperatorWildcardsWhenOperatorIsContains() {

        final FilterRequest filter = FilterRequest.of(FilterCriterion.of(REFERENCE, Operator.CONTAINS, "ref"));

        final Criteria criteria = RelationalCriteriaFactory.toCriteria(filter);

        assertThat(criteria.getValue()).as("wildcards come from the operator").isEqualTo("%ref%");
    }

    @Test
    void shouldRejectMatchesCriterionWhenBuildingPredicates() {

        final FilterRequest filter = FilterRequest.of(FilterCriterion.of(SEARCH_VECTOR, Operator.MATCHES, SEARCH_TERM));

        assertThatThrownBy(() -> RelationalCriteriaFactory.toCriteria(filter))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Full-text search")
            .hasMessageContaining(SEARCH_VECTOR);
    }

    @Test
    void shouldLeaveMatchesCriterionOutWhenResolvedSeparately() {

        final FilterRequest filter = FilterRequest.of(FilterCriterion.of(SEARCH_VECTOR, Operator.MATCHES, SEARCH_TERM),
            FilterCriterion.of(REFERENCE, Operator.EQ, REF_VALUE));

        final Criteria criteria = RelationalCriteriaFactory.toCriteriaWithoutFullText(filter);

        assertThat(criteria.toString()).isEqualTo(RENDERED_EQ);
    }
}

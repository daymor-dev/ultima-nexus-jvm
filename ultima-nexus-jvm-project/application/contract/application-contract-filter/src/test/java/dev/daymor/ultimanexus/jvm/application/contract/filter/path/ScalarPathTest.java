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

package dev.daymor.ultimanexus.jvm.application.contract.filter.path;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ScalarPath} factory and operator methods —
 * covers criterion construction, dotted-path prefixing, and the
 * full operator surface (typed comparisons, string patterns,
 * case-insensitive variants, set membership, nullness, FTS).
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ScalarPathTest {

    /** Sample dotted path used throughout the tests. */
    private static final String NAME_PATH = "name";

    /** Sample multi-segment dotted path. */
    private static final String COMPANY_NAME = "company.name";

    /** Sample value for typed operators. */
    private static final String ACME = "Acme";

    /** Sample case-insensitive substring value. */
    private static final String ACME_LOWER = "acme";

    /** Sample LIKE pattern. */
    private static final String ACME_PATTERN = "Acme%";

    /** Sample membership candidate. */
    private static final String STATUS_ACTIVE = "ACTIVE";

    /** Sample membership candidate. */
    private static final String STATUS_PENDING = "PENDING";

    /** Sample full-text-search vector property name. */
    private static final String SEARCH_VECTOR = "searchVector";

    /** Sample full-text-search query term. */
    private static final String SEARCH_TERM = "rocket";

    /** Lower bound for {@code BETWEEN} test. */
    private static final int RANGE_LOW = 18;

    /** Upper bound for {@code BETWEEN} test. */
    private static final int RANGE_HIGH = 65;

    @Test
    void shouldBuildScalarPathWhenOfFactoryCalled() {

        final ScalarPath<String> path = ScalarPath.of(NAME_PATH);

        assertThat(path.path()).isEqualTo(NAME_PATH);
    }

    @Test
    void shouldRejectBlankPath() {

        assertThatThrownBy(() -> ScalarPath.of("  ")).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("blank");
    }

    @Test
    void shouldPrependPrefixViaPrefixedWith() {

        final ScalarPath<String> prefixed = ScalarPath.<String>of(NAME_PATH).prefixedWith("company");

        assertThat(prefixed.path()).isEqualTo(COMPANY_NAME);
    }

    @Test
    void shouldBuildEqLeafFromTypedValue() {

        final FilterPredicate predicate = ScalarPath.<String>of(NAME_PATH).eq(ACME);

        assertCriterion(predicate, NAME_PATH, Operator.EQ, ACME);
    }

    @Test
    void shouldBuildEqLeafFromNullValue() {

        final FilterPredicate predicate = ScalarPath.<String>of(NAME_PATH).eq(null);

        assertThat(predicate).isInstanceOf(FilterPredicate.Leaf.class);
        final FilterCriterion criterion = ((FilterPredicate.Leaf) predicate).criterion();
        assertThat(criterion.values()).containsExactly((Object) null);
    }

    @Test
    void shouldBuildBetweenLeafFromTwoValues() {

        final FilterPredicate predicate = ScalarPath.<Integer>of("age").between(RANGE_LOW, RANGE_HIGH);

        assertThat(predicate).isInstanceOf(FilterPredicate.Leaf.class);
        final FilterCriterion criterion = ((FilterPredicate.Leaf) predicate).criterion();
        assertThat(criterion.operator()).isEqualTo(Operator.BETWEEN);
        assertThat(criterion.values()).containsExactly(RANGE_LOW, RANGE_HIGH);
    }

    @Test
    void shouldBuildInLeafFromList() {

        final FilterPredicate predicate = ScalarPath.<String>of("status").in(List.of(STATUS_ACTIVE, STATUS_PENDING));

        assertThat(predicate).isInstanceOf(FilterPredicate.Leaf.class);
        final FilterCriterion criterion = ((FilterPredicate.Leaf) predicate).criterion();
        assertThat(criterion.operator()).isEqualTo(Operator.IN);
        assertThat(criterion.values()).containsExactly(STATUS_ACTIVE, STATUS_PENDING);
    }

    @Test
    void shouldBuildLikeLeafFromStringValue() {

        final FilterPredicate predicate = ScalarPath.<String>of(NAME_PATH).like(ACME_PATTERN);

        assertCriterion(predicate, NAME_PATH, Operator.LIKE, ACME_PATTERN);
    }

    @Test
    void shouldBuildContainsLeafForSubstringMatch() {

        final FilterPredicate predicate = ScalarPath.<String>of(NAME_PATH).contains("cm");

        assertCriterion(predicate, NAME_PATH, Operator.CONTAINS, "cm");
    }

    @Test
    void shouldBuildIcontainsLeafForCaseInsensitiveSubstringMatch() {

        final FilterPredicate predicate = ScalarPath.<String>of(NAME_PATH).iContains(ACME_LOWER);

        assertCriterion(predicate, NAME_PATH, Operator.I_CONTAINS, ACME_LOWER);
    }

    @Test
    void shouldBuildIsNullLeafForNullnessCheck() {

        final FilterPredicate predicate = ScalarPath.<String>of("deletedAt").isNull();

        assertThat(predicate).isInstanceOf(FilterPredicate.Leaf.class);
        final FilterCriterion criterion = ((FilterPredicate.Leaf) predicate).criterion();
        assertThat(criterion.operator()).isEqualTo(Operator.IS_NULL);
        assertThat(criterion.values()).isEmpty();
    }

    @Test
    void shouldBuildMatchesLeafForFullTextSearch() {

        final FilterPredicate predicate = ScalarPath.<String>of(SEARCH_VECTOR).matches(SEARCH_TERM);

        assertCriterion(predicate, SEARCH_VECTOR, Operator.MATCHES, SEARCH_TERM);
    }

    private static void assertCriterion(
        final FilterPredicate predicate, final String expectedPath, final Operator expectedOperator,
        final Object expectedValue) {

        assertThat(predicate).isInstanceOf(FilterPredicate.Leaf.class);
        final FilterCriterion criterion = ((FilterPredicate.Leaf) predicate).criterion();
        assertThat(criterion.field()).isEqualTo(expectedPath);
        assertThat(criterion.operator()).isEqualTo(expectedOperator);
        assertThat(criterion.values()).containsExactly(expectedValue);
    }
}

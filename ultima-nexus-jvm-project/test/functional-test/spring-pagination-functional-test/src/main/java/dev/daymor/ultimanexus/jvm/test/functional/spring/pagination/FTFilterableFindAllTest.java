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

package dev.daymor.ultimanexus.jvm.test.functional.spring.pagination;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

/**
 * Functional test interface for the auto-derived {@code String}
 * filter operators emitted on the {@code findAll} endpoint by
 * {@code @Queryable(filterable = true)}.
 *
 * <p>
 * The framework derives a type-driven operator family per filterable
 * property. A {@code String} property always yields exact-match
 * ({@code <field>Eq}), inequality ({@code <field>Neq}), prefix-match
 * ({@code <field>StartsWith}) and membership ({@code <field>In})
 * components, so those four operators are reachable on every
 * filterable entity that exposes at least one plain {@code String}
 * field. This interface verifies each of them resolves through the
 * generated typed-record filter chain to the underlying predicate and
 * returns the expected matching-row count.
 * </p>
 *
 * <p>
 * This interface carries the exact-match operator and the unknown-parameter
 * case, which every filterable entity serves. Each further operator is its own
 * suite ({@link FTFilterableNeqTest}, {@link FTFilterableStartsWithTest},
 * {@link FTFilterableInTest}, {@link FTFilterableCaseInsensitiveContainsTest},
 * {@link FTFilterableNotContainsTest}) and so is the standalone count surface
 * ({@link FTFilterableCountTest}); the generator mixes each in only when the
 * chosen field exposes the operator or the stack serves the count, so no test
 * here skips at run time.
 * </p>
 *
 * <p>
 * The match count is read from the {@code totalElementsOrNull} the
 * server returns under {@code ?total=true}. The JSON path differs by
 * collection wire shape — {@code $.totalElementsOrNull} on a raw page
 * and {@code $.page.totalElements} on a HAL {@code PagedModel} — so
 * the concrete test supplies the correct path through the scenario;
 * the operator assertions are otherwise wire-shape agnostic.
 * </p>
 *
 * <p>
 * Compose this interface in a concrete FT class alongside
 * {@link FTFindAllTest} (or its siblings) and implement the two hooks
 * below: one seeding a deterministic dataset spanning the operator
 * anchor points, and one returning the matching {@link FilterScenario}.
 * </p>
 *
 * {@snippet :
 * import java.util.List;
 *
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class EmployeeFT implements FTFilterableFindAllTest {
 *
 *     @Override
 *     public String getBasePath() {
 *
 *         return "/employees";
 *     }
 *
 *     @Override
 *     public void seedFilterDataset() {
 *
 *         // persist "John", "Johnny", "Jane" rows
 *     }
 *
 *     @Override
 *     public FilterScenario filterScenario() {
 *
 *         return new FilterScenario(
 *             new FilterAnchors("firstName", "Jane", "John", List.of("John", "Jane"), "$.totalElementsOrNull"),
 *             new FilterCounts(1L, 2L, 2L, 2L, 3L));
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTFindAllTest
 * @see    FTTestBase
 * @since  0.9.0
 */
public interface FTFilterableFindAllTest extends FTTestBase {

    /** Sub-path appended to {@link #getBasePath()} for the filtered count endpoint. */
    String COUNT_SUB_PATH = "/count";

    /** Query-string fragment opting into total-element counting. */
    String QUERY_TOTAL_TRUE = "total=true";

    /** Number of rows {@link #seedFilterDataset()} persists (the unfiltered-count expectation). */
    long SEEDED_ROW_COUNT = 3L;

    /** Component-name suffix for the exact-match operator. */
    String EQ_SUFFIX = "Eq";

    /** Component-name suffix for the inequality operator. */
    String NEQ_SUFFIX = "Neq";

    /** Component-name suffix for the prefix-match operator. */
    String STARTS_WITH_SUFFIX = "StartsWith";

    /** Component-name suffix for the membership operator. */
    String IN_SUFFIX = "In";

    /** Component-name suffix for the case-insensitive contains operator. */
    String I_CONTAINS_SUFFIX = "IContains";

    /** Component-name suffix for the negating (not-contains) operator. */
    String NOT_CONTAINS_SUFFIX = "NotContains";

    /** Wire flag combining criteria with a boolean disjunction instead of the default conjunction. */
    String OR_FLAG_TRUE = "or=true";

    /** A query-parameter name that matches no filter component — the unknown-parameter case. */
    String UNKNOWN_COMPONENT = "nonExistentFilterComponent";

    /**
     * Persists a deterministic dataset spanning the operator anchor
     * points: at least one row whose {@code String} field equals
     * {@link FilterScenario#eqValue()}, one whose field starts with
     * {@link FilterScenario#prefixValue()}, and one outside both so
     * the inequality operator has a non-trivial complement. Every
     * count declared on the scenario must match a non-empty subset of
     * this dataset.
     */
    void seedFilterDataset();

    /**
     * Returns the seeded dataset's filter field, anchor values and
     * expected per-operator match counts.
     *
     * @return The filter scenario for the seeded dataset.
     */
    FilterScenario filterScenario();

    @Test
    @DisplayName("GET ?<field>Eq=<value> returns only exact matches")
    default void shouldReachEqOperatorWhenFilterApplied() {

        seedFilterDataset();
        final FilterScenario scenario = filterScenario();
        FilterTotals.assertTotal(this, scenario, scenario.filterField() + EQ_SUFFIX + "=" + scenario.eqValue(),
            scenario.eqMatchCount());
    }

    @Test
    @DisplayName("GET ?<unknownComponent>= is ignored — the typed record is the allowlist")
    default void shouldIgnoreUnknownFilterComponentSilently() {

        seedFilterDataset();
        FilterTotals.assertTotal(this, filterScenario(), UNKNOWN_COMPONENT + "=ignored", SEEDED_ROW_COUNT);
    }

    /**
     * The seeded dataset's filter field, anchor values and the
     * wire-shape-specific total-count JSON path.
     *
     * @param filterField   The plain-{@code String} filter field name
     *                      (the component prefix — for example
     *                      {@code "firstName"}).
     * @param eqValue       A value present on exactly
     *                      {@link FilterCounts#eq()} seeded rows, used
     *                      by both {@code Eq} and (as its complement)
     *                      {@code Neq}.
     * @param prefixValue   A prefix matching exactly
     *                      {@link FilterCounts#startsWith()} seeded
     *                      rows.
     * @param inValues      The membership values matching exactly
     *                      {@link FilterCounts#in()} rows; joined with
     *                      commas on the wire.
     * @param totalJsonPath The JSON path to the total-element count
     *                      under {@code ?total=true} —
     *                      {@code "$.totalElementsOrNull"} for a raw
     *                      page, {@code "$.page.totalElements"} for a
     *                      HAL {@code PagedModel}.
     */
    record FilterAnchors(
        String filterField, String eqValue, String prefixValue, List<String> inValues, String totalJsonPath) {

        /**
         * Defensively copies the membership values.
         *
         * @param filterField   the filter field name
         * @param eqValue       the equality anchor value
         * @param prefixValue   the prefix anchor value
         * @param inValues      the membership values
         * @param totalJsonPath the total-count JSON path
         */
        public FilterAnchors {

            inValues = List.copyOf(inValues);
        }
    }

    /**
     * The expected per-operator matching-row counts for the seeded
     * dataset.
     *
     * @param eq         Rows whose field equals the equality value.
     * @param neq        Rows whose field does not equal it.
     * @param startsWith Rows whose field starts with the prefix value.
     * @param in         Rows whose field is one of the membership
     *                   values.
     * @param orUnion    Rows matching {@code Eq} OR {@code StartsWith}
     *                   when the two criteria are combined with the
     *                   {@code or=true} flag (the disjunction of the two
     *                   anchor predicates).
     */
    record FilterCounts(long eq, long neq, long startsWith, long in, long orUnion) {}

    /**
     * Bundles the dataset {@linkplain FilterAnchors anchors} and the
     * expected {@linkplain FilterCounts counts}. Helper accessors keep
     * the test call sites single-dot ({@code scenario.eqValue()}
     * rather than {@code scenario.anchors().eqValue()}).
     *
     * @param anchors The filter field, anchor values and total-count
     *                path.
     * @param counts  The expected per-operator match counts.
     */
    record FilterScenario(FilterAnchors anchors, FilterCounts counts) {

        /**
         * Returns the filter field name.
         *
         * @return The filter field name.
         */
        public String filterField() {

            return anchors.filterField();
        }

        /**
         * Returns the equality / inequality anchor value.
         *
         * @return The equality anchor value.
         */
        public String eqValue() {

            return anchors.eqValue();
        }

        /**
         * Returns the prefix anchor value.
         *
         * @return The prefix anchor value.
         */
        public String prefixValue() {

            return anchors.prefixValue();
        }

        /**
         * Returns the membership anchor values.
         *
         * @return The membership anchor values.
         */
        public List<String> inValues() {

            return anchors.inValues();
        }

        /**
         * Returns the total-count JSON path.
         *
         * @return The total-count JSON path.
         */
        public String totalJsonPath() {

            return anchors.totalJsonPath();
        }

        /**
         * Returns the expected {@code Eq} match count.
         *
         * @return The equality match count.
         */
        public long eqMatchCount() {

            return counts.eq();
        }

        /**
         * Returns the expected {@code Neq} match count.
         *
         * @return The inequality match count.
         */
        public long neqMatchCount() {

            return counts.neq();
        }

        /**
         * Returns the expected {@code StartsWith} match count.
         *
         * @return The prefix match count.
         */
        public long startsWithMatchCount() {

            return counts.startsWith();
        }

        /**
         * Returns the expected {@code In} match count.
         *
         * @return The membership match count.
         */
        public long inMatchCount() {

            return counts.in();
        }

        /**
         * Returns the expected match count for the {@code Eq}-OR-{@code StartsWith}
         * disjunction combined with the {@code or=true} flag.
         *
         * @return The disjunction match count.
         */
        public long orMatchCount() {

            return counts.orUnion();
        }
    }
}

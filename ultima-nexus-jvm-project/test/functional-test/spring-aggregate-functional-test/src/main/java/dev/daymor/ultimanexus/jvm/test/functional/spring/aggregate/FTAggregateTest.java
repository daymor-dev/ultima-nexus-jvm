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

package dev.daymor.ultimanexus.jvm.test.functional.spring.aggregate;

import java.util.List;

import org.assertj.core.api.Assertions;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

/**
 * Functional test interface for the aggregate endpoint emitted on
 * the {@code findAll} surface by {@code @Queryable(aggregate = true)}.
 *
 * <p>
 * The endpoint is {@code GET {basePath}/aggregate}. A field-less
 * {@code ?aggregate=count()} projects the scalar row count and
 * returns a single result row carrying the {@code count} key; adding
 * {@code &groupBy=<field>} over a {@code @Groupable} column returns
 * one result row per distinct group value, each carrying its own
 * {@code count}. The same typed filter parameters that scope
 * {@code findAll} / {@code count} also scope the aggregate, so a
 * filtered call narrows the buckets to the matching subset; that
 * composition is {@link FTAggregateFilterCompositionTest}, mixed in only
 * for an entity that exposes a filterable scalar.
 * </p>
 *
 * <p>
 * Compose this interface in a concrete FT class alongside the read
 * suite and implement the two hooks: one seeding a deterministic
 * dataset spanning at least two distinct group values, and one
 * returning the matching {@link AggregateScenario}. The response wire
 * shape is a JSON array of named-value rows, so the assertions read
 * the {@code count} entry through JSON paths rather than a
 * wire-shape-specific envelope.
 * </p>
 *
 * <p>
 * A projection that does not parse, or a group-by path outside the
 * {@code @Groupable} allowlist, is invalid input: the suite asserts it is
 * answered with {@code 400} and a problem detail rather than a server error.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class CompanyFT implements FTAggregateTest {
 *
 *     @Override
 *     public String getBasePath() {
 *
 *         return "/companies";
 *     }
 *
 *     @Override
 *     public void seedAggregateDataset() {
 *
 *         // persist 3 ACTIVE + 1 INACTIVE rows
 *     }
 *
 *     @Override
 *     public AggregateScenario aggregateScenario() {
 *
 *         return new AggregateScenario("status", 4L, 2L, "nameStartsWith=Acme", 3L);
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTTestBase
 * @since  0.9.0
 */
public interface FTAggregateTest extends FTTestBase {

    /** Sub-path appended to {@link #getBasePath()} for the aggregate endpoint. */
    String AGGREGATE_SUB_PATH = "/aggregate";

    /** Query-string fragment selecting the field-less scalar {@code count()} projection. */
    String QUERY_SCALAR_COUNT = "aggregate=count()";

    /** Query-string parameter name selecting the group-by column. */
    String QUERY_GROUP_BY = "&groupBy=";

    /** JSON path to the number of result rows. */
    String JSON_ROW_COUNT = "$.length()";

    /** JSON path to the {@code count} of the single scalar result row. */
    String JSON_SCALAR_COUNT = "$[0].count";

    /** JSON path to the {@code count} of every group bucket as an array. */
    String JSON_BUCKET_COUNTS = "$[*].count";

    /** Query-string fragment carrying a projection missing its call parentheses. */
    String QUERY_MALFORMED_PROJECTION = "aggregate=count";

    /** A group-by path no entity declares {@code @Groupable}. */
    String UNDECLARED_GROUP_BY = "undeclaredGroupingField";

    /** JSON path to the problem detail's status member. */
    String JSON_PROBLEM_STATUS = "$.status";

    /** The status a request outside the aggregate allowlist is answered with. */
    int BAD_REQUEST = 400;

    /**
     * Persists a deterministic dataset spanning at least two distinct
     * values of the {@linkplain AggregateScenario#groupByField()
     * group-by field}. The total row count and the distinct-group
     * count declared on the scenario must match this dataset, and the
     * {@linkplain AggregateScenario#filterQueryFragment() filter
     * fragment} (when present) must select exactly the
     * {@linkplain AggregateScenario#filteredTotalCount() filtered
     * total} of those rows.
     */
    void seedAggregateDataset();

    /**
     * Returns the seeded dataset's group-by field, expected counts and
     * optional filter-composition anchors.
     *
     * @return The aggregate scenario for the seeded dataset.
     */
    AggregateScenario aggregateScenario();

    @Test
    @DisplayName("GET /aggregate?aggregate=count() returns one row with the total count")
    default void shouldReturnTotalRowCountWhenScalarCountRequested() {

        seedAggregateDataset();
        final AggregateScenario scenario = aggregateScenario();
        requestClient().get()
            .uri(AggregateQueries.uri(this, QUERY_SCALAR_COUNT))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_ROW_COUNT)
            .isEqualTo(1)
            .jsonPath(JSON_SCALAR_COUNT)
            .isEqualTo(scenario.totalRowCount());
    }

    @Test
    @DisplayName("GET /aggregate?aggregate=count()&groupBy=<field> returns one row per distinct group value")
    default void shouldReturnOneRowPerGroupWhenGroupedByField() {

        seedAggregateDataset();
        final AggregateScenario scenario = aggregateScenario();
        requestClient().get()
            .uri(AggregateQueries.uri(this, QUERY_SCALAR_COUNT + QUERY_GROUP_BY + scenario.groupByField()))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_ROW_COUNT)
            .isEqualTo(scenario.distinctGroupCount())
            .jsonPath(JSON_BUCKET_COUNTS)
            .value((List<Integer> counts) -> Assertions.assertThat(AggregateQueries.sumOf(counts))
                .isEqualTo(scenario.totalRowCount()));
    }

    @Test
    @DisplayName("GET /aggregate with a malformed projection answers 400 with a problem detail")
    default void shouldAnswerBadRequestWhenProjectionIsMalformed() {

        requestClient().get()
            .uri(AggregateQueries.uri(this, QUERY_MALFORMED_PROJECTION))
            .exchange()
            .expectStatus()
            .isBadRequest()
            .expectBody()
            .jsonPath(JSON_PROBLEM_STATUS)
            .isEqualTo(BAD_REQUEST);
    }

    @Test
    @DisplayName("GET /aggregate grouping by a field outside the allowlist answers 400 with a problem detail")
    default void shouldAnswerBadRequestWhenGroupByFieldIsNotGroupable() {

        requestClient().get()
            .uri(AggregateQueries.uri(this, QUERY_SCALAR_COUNT + QUERY_GROUP_BY + UNDECLARED_GROUP_BY))
            .exchange()
            .expectStatus()
            .isBadRequest()
            .expectBody()
            .jsonPath(JSON_PROBLEM_STATUS)
            .isEqualTo(BAD_REQUEST);
    }

    /**
     * The seeded dataset's group-by field, expected counts and
     * optional filter-composition anchors.
     *
     * @param groupByField        The {@code @Groupable} column name to
     *                            group by (a top-level scalar — for
     *                            example {@code "status"}).
     * @param totalRowCount       The total number of seeded rows — the
     *                            scalar {@code count()} expectation and
     *                            the sum of the group buckets.
     * @param distinctGroupCount  The number of distinct
     *                            {@code groupByField} values across the
     *                            seeded dataset — the expected bucket
     *                            count under {@code ?groupBy}.
     * @param filterQueryFragment A typed filter query fragment (for
     *                            example {@code "nameStartsWith=Acme"})
     *                            that the composition test appends, or
     *                            {@code null} when the entity exposes no
     *                            filterable scalar to compose with.
     * @param filteredTotalCount  The sum of the group buckets once the
     *                            {@code filterQueryFragment} is applied.
     */
    record AggregateScenario(
        String groupByField, long totalRowCount, long distinctGroupCount, @Nullable String filterQueryFragment,
        long filteredTotalCount) {}
}

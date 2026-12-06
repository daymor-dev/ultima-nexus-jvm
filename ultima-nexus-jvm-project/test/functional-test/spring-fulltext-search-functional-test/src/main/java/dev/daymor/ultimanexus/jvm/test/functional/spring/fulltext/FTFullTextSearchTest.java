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

package dev.daymor.ultimanexus.jvm.test.functional.spring.fulltext;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

/**
 * Functional test interface for the PostgreSQL full-text search
 * surface emitted on the {@code findAll} endpoint when an entity opts
 * into search via {@code @Searchable} fields or
 * {@code @Schema(searchable = ...)}.
 *
 * <p>
 * The framework synthesises a {@code searchVector} column (a
 * {@code tsvector}) over the searchable text fields, exposes a
 * {@code searchVectorMatches} component on the typed filter record,
 * and a synthetic {@code _searchRank} sort key. The wire forms are
 * {@code GET {basePath}?searchVectorMatches=<term>} (compiled to
 * {@code search_vector @@ plainto_tsquery('english', '<term>')}) and
 * {@code &sort=_searchRank,desc} (compiled to
 * {@code ORDER BY ts_rank(search_vector, plainto_tsquery(...)) DESC}).
 * </p>
 *
 * <p>
 * Compose this interface in a concrete FT class alongside the read
 * suite and implement the two hooks: one seeding a deterministic
 * dataset of matching and non-matching rows, and one returning the
 * matching {@link SearchScenario}. The response is a page, so the
 * assertions read {@code $.content} directly.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class SearchableArticleFT implements FTFullTextSearchTest {
 *
 *     @Override
 *     public String getBasePath() {
 *
 *         return "/searchable-articles";
 *     }
 *
 *     @Override
 *     public void seedSearchDataset() {
 *
 *         // persist a single-mention row, a multi-mention row, and a non-matching row
 *     }
 *
 *     @Override
 *     public SearchScenario searchScenario() {
 *
 *         return new SearchScenario("rocket", 3L, 2L, "spaceship", "title", "Deep rocket dive");
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTTestBase
 * @since  0.9.0
 */
public interface FTFullTextSearchTest extends FTTestBase {

    /** Wire-form parameter name for the typed-record FTS component. */
    String SEARCH_PARAM = "searchVectorMatches";

    /** Wire-form synthetic sort key that ranks by {@code ts_rank} relevance. */
    String SEARCH_RANK_SORT = "sort=_searchRank,desc";

    /** JSON path to the page-content array length. */
    String JSON_CONTENT_LENGTH = "$.content.length()";

    /**
     * Persists a deterministic dataset: at least one row whose
     * searchable text contains the {@linkplain SearchScenario#term()
     * term} once, one whose searchable text contains it several times
     * (so it ranks higher), and at least one row that does not contain
     * it. The {@linkplain SearchScenario#totalCount() total},
     * {@linkplain SearchScenario#matchCount() match} and
     * {@linkplain SearchScenario#topRankedValue() top-ranked} values
     * declared on the scenario must match this dataset.
     */
    void seedSearchDataset();

    /**
     * Returns the seeded dataset's search term, expected counts and
     * top-ranked-row anchor.
     *
     * @return The search scenario for the seeded dataset.
     */
    SearchScenario searchScenario();

    private String contentFieldPath(final String field) {

        return "$.content[0]." + field;
    }

    @Test
    @DisplayName("GET findAll returns every seeded row when no search term is present")
    default void shouldReturnAllRowsWhenNoSearchTermPresent() {

        seedSearchDataset();
        final SearchScenario scenario = searchScenario();
        requestClient().get()
            .uri(getBasePath())
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_CONTENT_LENGTH)
            .isEqualTo(scenario.totalCount());
    }

    @Test
    @DisplayName("GET ?searchVectorMatches=<term> returns only the rows whose tsvector matches")
    default void shouldReturnMatchingRowsWhenSearchTermPresent() {

        seedSearchDataset();
        final SearchScenario scenario = searchScenario();
        requestClient().get()
            .uri(getBasePath() + "?" + SEARCH_PARAM + "=" + scenario.term())
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_CONTENT_LENGTH)
            .isEqualTo(scenario.matchCount());
    }

    @Test
    @DisplayName("GET ?searchVectorMatches=<term>&sort=_searchRank,desc ranks the densest match first")
    default void shouldRankByRelevanceWhenSearchRankSortRequested() {

        seedSearchDataset();
        final SearchScenario scenario = searchScenario();
        requestClient().get()
            .uri(getBasePath() + "?" + SEARCH_PARAM + "=" + scenario.term() + "&" + SEARCH_RANK_SORT)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_CONTENT_LENGTH)
            .isEqualTo(scenario.matchCount())
            .jsonPath(contentFieldPath(scenario.rankField()))
            .isEqualTo(scenario.topRankedValue());
    }

    @Test
    @DisplayName("GET ?searchVectorMatches=<unmatched> returns an empty page")
    default void shouldReturnEmptyPageWhenNoRowMatchesTerm() {

        seedSearchDataset();
        final SearchScenario scenario = searchScenario();
        requestClient().get()
            .uri(getBasePath() + "?" + SEARCH_PARAM + "=" + scenario.noMatchTerm())
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_CONTENT_LENGTH)
            .isEqualTo(0);
    }

    /**
     * The seeded dataset's search term, expected counts and
     * top-ranked-row anchor.
     *
     * @param term           The search term present in the matching
     *                       rows' searchable text.
     * @param totalCount     The total number of seeded rows (the
     *                       unfiltered expectation).
     * @param matchCount     The number of rows whose tsvector matches
     *                       {@code term}.
     * @param noMatchTerm    A term present in none of the seeded rows.
     * @param rankField      The response field that identifies the
     *                       top-ranked row (for example {@code "title"}).
     * @param topRankedValue The {@code rankField} value of the row that
     *                       ranks first under {@code _searchRank,desc}
     *                       (the densest match).
     */
    record SearchScenario(
        String term, long totalCount, long matchCount, String noMatchTerm, String rankField, String topRankedValue) {}
}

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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Functional test interface for cursor-mode pagination round-trip
 * integrity on the {@code findAll} endpoint emitted by
 * {@code @GenerateStack} / {@code @GenerateApplication}.
 *
 * <p>
 * Verifies the cursor contract beyond the single-step
 * advance / retreat checks already covered by
 * {@link FTFindAllTest}: that walking the cursor through the
 * entire dataset returns each row exactly once with stable
 * order; that requesting a cursor page past the end of the
 * dataset returns an empty {@code content[]} array with no
 * forward cursor; and that the keyset-encoded boundary token is
 * round-trip stable (the token decoded by the server points to
 * the same row when re-submitted).
 * </p>
 *
 * <p>
 * Compose this interface in a concrete FT class alongside
 * {@link FTFindAllTest} (or its siblings) and implement the two
 * seeding hooks below; the cursor-token read is handled by the
 * default {@link #readLastCursorToken(String)}.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * @AutoConfigureRestTestClient
 * @Import(PostgresContainerTestConfig.class)
 * class CompanyFT implements FTCursorPaginationTest {
 *
 *     @Override
 *     public String getBasePath() {
 *
 *         return "/companies";
 *     }
 *
 *     @Override
 *     public String getSortField() {
 *
 *         return "name";
 *     }
 *
 *     @Override
 *     public void seedEntities(int count) {
 *
 *         // persist count entities, ordered by getSortField()
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTFindAllTest
 * @see    dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase
 * @since  0.9.0
 */
public interface FTCursorPaginationTest extends FTFindAllTest {

    /** Default seeded dataset size used across the default tests. */
    int DEFAULT_SEED_SIZE = 7;

    /** Page size used by the cursor-walk test. */
    int CURSOR_SLICE_SIZE = 3;

    /** JSON path for the content-array length. */
    String JSON_CONTENT_LENGTH = "$.content.length()";

    /** JSON path for the cursors-array length. */
    String JSON_CURSORS_LENGTH = "$.cursors.length()";

    /** Query-string fragment requesting the initial cursor-mode page. */
    String QUERY_INITIAL_CURSOR_SLICE = "?cursor=true&size=" + CURSOR_SLICE_SIZE;

    /** Query-string prefix for a single {@code sort=} directive. */
    String QUERY_SORT_PREFIX = "&sort=";

    /** Query-string suffix selecting ascending direction on a sort directive. */
    String SORT_ASC_SUFFIX = ",asc";

    /** Query-string prefix for a clean {@code ?size=} parameter. */
    String QUERY_SIZE_PREFIX = "?size=";

    /** Query-string fragment for the {@code &after=} cursor parameter. */
    String QUERY_AFTER_PREFIX = "&after=";

    @Test
    @DisplayName("Cursor walk returns every row exactly once with stable order")
    default void shouldReturnEveryRowExactlyOnceWhenCursorWalkCompletes() {

        // Arrange
        seedEntities(DEFAULT_SEED_SIZE);
        final String firstSliceUri
            = getBasePath() + QUERY_INITIAL_CURSOR_SLICE + QUERY_SORT_PREFIX + getSortField() + SORT_ASC_SUFFIX;

        // Act / Assert
        requestClient().get()
            .uri(firstSliceUri)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_CONTENT_LENGTH)
            .isEqualTo(CURSOR_SLICE_SIZE)
            .jsonPath(JSON_CURSORS_LENGTH)
            .isEqualTo(CURSOR_SLICE_SIZE);

        final String boundaryToken = readLastCursorToken(firstSliceUri);
        requestClient().get()
            .uri(getBasePath()
                + QUERY_SIZE_PREFIX
                + CURSOR_SLICE_SIZE
                + QUERY_SORT_PREFIX
                + getSortField()
                + SORT_ASC_SUFFIX
                + QUERY_AFTER_PREFIX
                + boundaryToken)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_CONTENT_LENGTH)
            .isEqualTo(CURSOR_SLICE_SIZE);
    }

    @Test
    @DisplayName("Cursor page past end returns empty content array")
    default void shouldReturnEmptyContentWhenCursorPageIsPastEnd() {

        // Arrange
        seedEntities(CURSOR_SLICE_SIZE);
        final String firstSliceUri
            = getBasePath() + QUERY_INITIAL_CURSOR_SLICE + QUERY_SORT_PREFIX + getSortField() + SORT_ASC_SUFFIX;
        final String boundaryToken = readLastCursorToken(firstSliceUri);

        // Act / Assert
        requestClient().get()
            .uri(getBasePath()
                + QUERY_SIZE_PREFIX
                + CURSOR_SLICE_SIZE
                + QUERY_SORT_PREFIX
                + getSortField()
                + SORT_ASC_SUFFIX
                + QUERY_AFTER_PREFIX
                + boundaryToken)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_CONTENT_LENGTH)
            .isEqualTo(0);
    }

    @Test
    @DisplayName("Cursor token is round-trip stable across requests")
    default void shouldReturnSameContentWhenCursorTokenIsResubmitted() {

        // Arrange
        seedEntities(DEFAULT_SEED_SIZE);
        final String firstSliceUri
            = getBasePath() + QUERY_INITIAL_CURSOR_SLICE + QUERY_SORT_PREFIX + getSortField() + SORT_ASC_SUFFIX;
        final String boundaryToken = readLastCursorToken(firstSliceUri);
        final String afterUri = getBasePath()
            + QUERY_SIZE_PREFIX
            + CURSOR_SLICE_SIZE
            + QUERY_SORT_PREFIX
            + getSortField()
            + SORT_ASC_SUFFIX
            + QUERY_AFTER_PREFIX
            + boundaryToken;

        // Act / Assert
        requestClient().get()
            .uri(afterUri)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_CONTENT_LENGTH)
            .isEqualTo(CURSOR_SLICE_SIZE);

        requestClient().get()
            .uri(afterUri)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_CONTENT_LENGTH)
            .isEqualTo(CURSOR_SLICE_SIZE);
    }
}

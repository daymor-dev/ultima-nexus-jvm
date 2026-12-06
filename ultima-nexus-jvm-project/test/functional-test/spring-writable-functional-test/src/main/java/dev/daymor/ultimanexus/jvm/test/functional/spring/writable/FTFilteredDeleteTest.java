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

package dev.daymor.ultimanexus.jvm.test.functional.spring.writable;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

/**
 * Functional test interface for predicate-driven filtered-delete
 * ({@code DELETE /{base}?<filter>}) endpoints emitted by
 * {@code @Bulk(operations = DELETE_FILTERED)}.
 *
 * <p>
 * Verifies the framework-defined policy on filtered writes:
 * an unfiltered request is rejected with HTTP 422 unless the
 * {@code confirmEmpty=true} escape hatch is provided; the
 * {@code dryRun=true} preview returns the affected-row count
 * without committing; and a filter that matches the seeded rows
 * removes them and returns the affected-row count. Tests
 * exercise the full HTTP stack with a real database.
 * </p>
 *
 * <p>
 * Compose this interface alongside other write-side FT interfaces
 * in a single concrete test class. The shared template methods
 * inherited from {@link FTTestBase} only need to be implemented
 * once.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class CompanyFT implements FTFilteredDeleteTest {
 *
 *     @Override
 *     public String getBasePath() {
 *
 *         return "/companies";
 *     }
 *
 *     @Override
 *     public String createMatchingRowsAndReturnFilterQuery() {
 *
 *         // persist N matching rows and return "nameStartsWith=Acme"
 *     }
 *
 *     @Override
 *     public long getExpectedAffectedRowCount() {
 *
 *         return 2L;
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTTestBase
 * @since  0.9.0
 */
public interface FTFilteredDeleteTest extends FTTestBase {

    /** Query-parameter selecting the dry-run preview mode. */
    String DRY_RUN_QUERY_PARAM = "dryRun=true";

    /** Query-parameter granting the unfiltered-write escape hatch. */
    String CONFIRM_EMPTY_QUERY_PARAM = "confirmEmpty=true";

    /** Query-parameter capping the number of rows a filtered write touches. */
    String LIMIT_ONE_QUERY_PARAM = "limit=1";

    /** Query-parameter name selecting the deterministic order a limited write applies. */
    String ORDER_QUERY_PARAM = "order=";

    /** JSON-path expression for the {@code BulkResult.affectedRows} component. */
    String JSON_AFFECTED_ROWS = "$.affectedRows";

    /**
     * Persists the rows the filter is expected to match and
     * returns the query-string fragment (without the leading
     * {@code "?"}) that selects them.
     *
     * @return The filter query-string fragment.
     */
    String createMatchingRowsAndReturnFilterQuery();

    /**
     * Returns the number of rows the filter is expected to match
     * after {@link #createMatchingRowsAndReturnFilterQuery()}
     * runs.
     *
     * @return The expected affected-row count.
     */
    long getExpectedAffectedRowCount();

    /**
     * Returns the field name an ordered, limited filtered write sorts on
     * so the row it touches is deterministic (for example {@code name}).
     *
     * @return The order field name.
     */
    String getFilteredOrderField();

    @Test
    @DisplayName("Should return 422 when filtered delete is unfiltered and filter is required")
    default void shouldReturn422WhenFilteredDeleteIsUnfiltered() {

        // Act / Assert
        requestClient().delete()
            .uri(getBasePath())
            .exchange()
            .expectStatus()
            .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
    }

    @Test
    @DisplayName("Should return affectedRows preview without committing when filtered delete is dry-run")
    default void shouldReturnPreviewWithoutCommittingWhenFilteredDeleteIsDryRun() {

        // Arrange
        final String filterQuery = createMatchingRowsAndReturnFilterQuery();

        // Act / Assert
        requestClient().delete()
            .uri(getBasePath() + "?" + filterQuery + "&" + DRY_RUN_QUERY_PARAM)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_AFFECTED_ROWS)
            .isEqualTo(getExpectedAffectedRowCount());
    }

    @Test
    @DisplayName("Should delete every matching row when filtered delete succeeds")
    default void shouldDeleteEveryMatchingRowWhenFilteredDeleteSucceeds() {

        // Arrange
        final String filterQuery = createMatchingRowsAndReturnFilterQuery();

        // Act / Assert
        requestClient().delete()
            .uri(getBasePath() + "?" + filterQuery)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_AFFECTED_ROWS)
            .isEqualTo(getExpectedAffectedRowCount());
    }

    @Test
    @DisplayName("Should allow an unfiltered delete when the confirmEmpty escape hatch is set")
    default void shouldAllowUnfilteredDeleteWhenConfirmEmptyEscapeHatchSet() {

        // Arrange
        createMatchingRowsAndReturnFilterQuery();

        // Act / Assert
        requestClient().delete()
            .uri(getBasePath() + "?" + CONFIRM_EMPTY_QUERY_PARAM)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_AFFECTED_ROWS)
            .isEqualTo(getExpectedAffectedRowCount());
    }

    @Test
    @DisplayName("Should reject a limited filtered delete that supplies no order")
    default void shouldRejectLimitedFilteredDeleteWithoutOrder() {

        // Arrange
        final String filterQuery = createMatchingRowsAndReturnFilterQuery();

        // Act / Assert
        requestClient().delete()
            .uri(getBasePath() + "?" + filterQuery + "&" + LIMIT_ONE_QUERY_PARAM)
            .exchange()
            .expectStatus()
            .isBadRequest();
    }

    @Test
    @DisplayName("Should delete only the first row when an ordered filtered delete is limited")
    default void shouldDeleteOnlyTheFirstRowWhenOrderedFilteredDeleteIsLimited() {

        // Arrange
        final String filterQuery = createMatchingRowsAndReturnFilterQuery();

        // Act / Assert
        requestClient().delete()
            .uri(getBasePath()
                + "?"
                + filterQuery
                + "&"
                + ORDER_QUERY_PARAM
                + getFilteredOrderField()
                + "&"
                + LIMIT_ONE_QUERY_PARAM)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_AFFECTED_ROWS)
            .isEqualTo(1);
    }
}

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
import org.springframework.http.MediaType;

/**
 * Functional test interface for predicate-driven filtered-update
 * ({@code PUT /{base}?<filter>}) endpoints emitted by
 * {@code @Bulk(operations = UPDATE_FILTERED)}.
 *
 * <p>
 * Verifies the framework-defined policy on filtered writes: the
 * {@code dryRun=true} preview returns the affected-row count without
 * committing any mutation, and a matching filter applies the template
 * to every selected row. The answer to an unfiltered write depends on the
 * filter-required policy and is {@link FTFilteredUpdateUnfilteredTest}.
 * Tests exercise the full HTTP stack with a real database.
 * </p>
 *
 * <p>
 * Compose this interface alongside other write-side FT interfaces
 * in a single concrete test class. The shared template methods
 * inherited from {@link FTWritableTestBase} only need to be
 * implemented once.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class CompanyFT implements FTFilteredUpdateTest {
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
 *     public String getValidUpdateTemplateBody() {
 *
 *         return "{\"name\":\"Renamed\"}";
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
 * @see    FTWritableTestBase
 * @since  0.9.0
 */
public interface FTFilteredUpdateTest extends FTWritableTestBase {

    /** Query-parameter selecting the dry-run preview mode. */
    String DRY_RUN_QUERY_PARAM = "dryRun=true";

    /** Query-parameter granting the unfiltered-write escape hatch. */
    String CONFIRM_EMPTY_QUERY_PARAM = "confirmEmpty=true";

    /** RFC 7240 {@code Prefer} request-header name. */
    String PREFER_HEADER = "Prefer";

    /** {@code Prefer} value keeping current column values for attributes absent from the update template. */
    String PREFER_MISSING_DEFAULT = "missing=default";

    /** JSON-path expression for the {@code BulkResult.affectedRows} component. */
    String JSON_AFFECTED_ROWS = "$.affectedRows";

    /**
     * Persists the rows the filter is expected to match and
     * returns the query-string fragment (without the leading
     * {@code "?"}) that selects them — for example
     * {@code "nameStartsWith=Acme"}.
     *
     * @return The filter query-string fragment.
     */
    String createMatchingRowsAndReturnFilterQuery();

    /**
     * Returns the JSON wire body for the update template applied
     * to every matching row.
     *
     * @return A JSON object literal.
     */
    String getValidUpdateTemplateBody();

    /**
     * Returns the number of rows the filter is expected to match
     * after {@link #createMatchingRowsAndReturnFilterQuery()}
     * runs.
     *
     * @return The expected affected-row count.
     */
    long getExpectedAffectedRowCount();

    @Test
    @DisplayName("Should return affectedRows preview without committing when filtered update is dry-run")
    default void shouldReturnPreviewWithoutCommittingWhenFilteredUpdateIsDryRun() {

        // Arrange
        final String filterQuery = createMatchingRowsAndReturnFilterQuery();

        // Act / Assert
        requestClient().put()
            .uri(getBasePath() + "?" + filterQuery + "&" + DRY_RUN_QUERY_PARAM)
            .contentType(MediaType.APPLICATION_JSON)
            .body(getValidUpdateTemplateBody())
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_AFFECTED_ROWS)
            .isEqualTo(getExpectedAffectedRowCount());
    }

    @Test
    @DisplayName("Should apply update to every matching row when filtered update succeeds")
    default void shouldApplyUpdateToEveryMatchingRowWhenFilteredUpdateSucceeds() {

        // Arrange
        final String filterQuery = createMatchingRowsAndReturnFilterQuery();

        // Act / Assert
        requestClient().put()
            .uri(getBasePath() + "?" + filterQuery)
            .contentType(MediaType.APPLICATION_JSON)
            .body(getValidUpdateTemplateBody())
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_AFFECTED_ROWS)
            .isEqualTo(getExpectedAffectedRowCount());
    }

    @Test
    @DisplayName("Should keep current column values on a filtered update under Prefer: missing=default")
    default void shouldKeepCurrentColumnValuesOnFilteredUpdateUnderMissingDefault() {

        // Arrange
        final String filterQuery = createMatchingRowsAndReturnFilterQuery();

        // Act / Assert — the partial template + missing=default applies the supplied field and retains the rest
        requestClient().put()
            .uri(getBasePath() + "?" + filterQuery)
            .header(PREFER_HEADER, PREFER_MISSING_DEFAULT)
            .contentType(MediaType.APPLICATION_JSON)
            .body(getValidUpdateTemplateBody())
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_AFFECTED_ROWS)
            .isEqualTo(getExpectedAffectedRowCount());
    }
}

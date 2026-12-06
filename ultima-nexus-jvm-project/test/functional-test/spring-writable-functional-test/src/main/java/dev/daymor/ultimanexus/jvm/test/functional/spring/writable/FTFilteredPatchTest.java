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
 * Functional test interface for predicate-driven filtered-patch
 * ({@code PATCH /{base}?<filter>}) endpoints emitted by
 * {@code @Bulk(operations = PATCH_FILTERED)}.
 *
 * <p>
 * Verifies the framework-defined policy on filtered writes: the
 * {@code dryRun=true} preview returns the affected-row count without
 * committing, and the patch applies to every matching row under both
 * RFC 7396 Merge Patch and RFC 6902 JSON Patch wire formats. The
 * answer to an unfiltered write depends on the filter-required policy
 * and is {@link FTFilteredPatchUnfilteredTest}. Tests exercise the
 * full HTTP stack with a real database.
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
 * class CompanyFT implements FTFilteredPatchTest {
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
 *     public String getValidMergePatchBody() {
 *
 *         return "{\"name\":\"Renamed\"}";
 *     }
 *
 *     @Override
 *     public String getValidJsonPatchBody() {
 *
 *         return "[{\"op\":\"replace\",\"path\":\"/name\",\"value\":\"Renamed\"}]";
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
public interface FTFilteredPatchTest extends FTWritableTestBase {

    /** RFC 6902 JSON Patch wire-format media type. */
    String JSON_PATCH_MEDIA_TYPE = "application/json-patch+json";

    /** RFC 7396 JSON Merge Patch wire-format media type. */
    String MERGE_PATCH_MEDIA_TYPE = "application/merge-patch+json";

    /** Query-parameter selecting the dry-run preview mode. */
    String DRY_RUN_QUERY_PARAM = "dryRun=true";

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
     * Returns the JSON wire body for an RFC 7396 Merge Patch
     * applied to every matching row.
     *
     * @return A JSON object literal.
     */
    String getValidMergePatchBody();

    /**
     * Returns the JSON wire body for an RFC 6902 JSON Patch
     * applied to every matching row.
     *
     * @return A JSON array literal.
     */
    String getValidJsonPatchBody();

    /**
     * Returns the number of rows the filter is expected to match
     * after {@link #createMatchingRowsAndReturnFilterQuery()}
     * runs.
     *
     * @return The expected affected-row count.
     */
    long getExpectedAffectedRowCount();

    @Test
    @DisplayName("Should return affectedRows preview without committing when filtered patch is dry-run")
    default void shouldReturnPreviewWithoutCommittingWhenFilteredPatchIsDryRun() {

        // Arrange
        final String filterQuery = createMatchingRowsAndReturnFilterQuery();

        // Act / Assert
        requestClient().patch()
            .uri(getBasePath() + "?" + filterQuery + "&" + DRY_RUN_QUERY_PARAM)
            .contentType(MediaType.parseMediaType(MERGE_PATCH_MEDIA_TYPE))
            .body(getValidMergePatchBody())
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_AFFECTED_ROWS)
            .isEqualTo(getExpectedAffectedRowCount());
    }

    @Test
    @DisplayName("Should apply merge patch to every matching row when filtered patch succeeds")
    default void shouldApplyMergePatchToEveryMatchingRowWhenFilteredPatchSucceeds() {

        // Arrange
        final String filterQuery = createMatchingRowsAndReturnFilterQuery();

        // Act / Assert
        requestClient().patch()
            .uri(getBasePath() + "?" + filterQuery)
            .contentType(MediaType.parseMediaType(MERGE_PATCH_MEDIA_TYPE))
            .body(getValidMergePatchBody())
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_AFFECTED_ROWS)
            .isEqualTo(getExpectedAffectedRowCount());
    }

    @Test
    @DisplayName("Should apply JSON patch to every matching row when filtered patch succeeds")
    default void shouldApplyJsonPatchToEveryMatchingRowWhenFilteredPatchSucceeds() {

        // Arrange
        final String filterQuery = createMatchingRowsAndReturnFilterQuery();

        // Act / Assert
        requestClient().patch()
            .uri(getBasePath() + "?" + filterQuery)
            .contentType(MediaType.parseMediaType(JSON_PATCH_MEDIA_TYPE))
            .body(getValidJsonPatchBody())
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_AFFECTED_ROWS)
            .isEqualTo(getExpectedAffectedRowCount());
    }
}

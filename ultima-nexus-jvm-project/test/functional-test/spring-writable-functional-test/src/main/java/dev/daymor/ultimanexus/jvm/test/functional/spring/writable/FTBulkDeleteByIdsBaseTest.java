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
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

/**
 * Functional test contract shared by the body-driven bulk-delete
 * ({@code DELETE /{base}/bulk}) suites emitted for
 * {@code @Bulk(operations = DELETE_ALL_BY_ID)}.
 *
 * <p>
 * Verifies the success path (HTTP 200 with {@code successCount}
 * equal to the number of submitted ids) and the item-count safety
 * bound that rejects an over-cap request with HTTP 400. What an
 * unknown id means differs by entity, so it is asserted by the two
 * suites extending this one: {@link FTBulkDeleteByIdsTest} for an
 * entity whose rows anyone permitted may delete, and
 * {@link FTOwnedBulkDeleteByIdsTest} for one declaring row
 * ownership.
 * </p>
 *
 * {@snippet :
 * interface FTArchiveBulkDeleteTest extends FTBulkDeleteByIdsBaseTest {
 *
 *     @Test
 *     default void shouldRefuseArchivedIds() {
 *
 *         // assert against getBulkDeleteBodyWithUnknownIds()
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTBulkDeleteByIdsTest
 * @see    FTOwnedBulkDeleteByIdsTest
 * @since  0.9.0
 */
public interface FTBulkDeleteByIdsBaseTest extends FTTestBase {

    /** Sub-path appended to {@link #getBasePath()} for body-driven bulk endpoints. */
    String BULK_SUB_PATH = "/bulk";

    /** JSON-path expression for the {@code BulkResult.successCount} component. */
    String JSON_SUCCESS_COUNT = "$.successCount";

    /** JSON-path expression for the {@code BulkResult.failureCount} component. */
    String JSON_FAILURE_COUNT = "$.failureCount";

    /**
     * Persists the entities that will be deleted and returns the
     * JSON wire body for a fully valid bulk-delete request — an
     * {@code {"items":["<uuid>", ...]}} envelope whose elements
     * are the persisted ids serialised as strings.
     *
     * @return A JSON object literal in the bulk-delete envelope
     *         shape.
     */
    String createValidBulkDeleteBody();

    /**
     * Returns the JSON wire body for a bulk-delete request whose
     * {@code items[]} contains ids that do not exist in the
     * database.
     *
     * @return A JSON object literal in the bulk-delete envelope
     *         shape.
     */
    String getBulkDeleteBodyWithUnknownIds();

    /**
     * Returns the JSON wire body for a bulk-delete request whose
     * {@code items[].length} exceeds the configured
     * {@code MAX_AFFECTED_ROWS} safety bound.
     *
     * @return A JSON object literal in the bulk-delete envelope
     *         shape.
     */
    String getOversizedBulkDeleteBody();

    /**
     * Returns the expected number of valid items in the body
     * returned by {@link #createValidBulkDeleteBody()}.
     *
     * @return The expected element count.
     */
    int getExpectedValidItemCount();

    @Test
    @DisplayName("Should return 200 with successCount=N when bulk delete by ids succeeds")
    default void shouldReturn200WhenBulkDeleteAllIdsSucceed() {

        // Arrange
        final String body = createValidBulkDeleteBody();

        // Act / Assert
        requestClient().method(HttpMethod.DELETE)
            .uri(getBasePath() + BULK_SUB_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .body(body)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_SUCCESS_COUNT)
            .isEqualTo(getExpectedValidItemCount())
            .jsonPath(JSON_FAILURE_COUNT)
            .isEqualTo(0);
    }

    @Test
    @DisplayName("Should return 400 when bulk delete exceeds the per-request item-count safety bound")
    default void shouldReturn400WhenBulkDeleteExceedsItemCountBound() {

        // Act / Assert
        requestClient().method(HttpMethod.DELETE)
            .uri(getBasePath() + BULK_SUB_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .body(getOversizedBulkDeleteBody())
            .exchange()
            .expectStatus()
            .isBadRequest();
    }
}

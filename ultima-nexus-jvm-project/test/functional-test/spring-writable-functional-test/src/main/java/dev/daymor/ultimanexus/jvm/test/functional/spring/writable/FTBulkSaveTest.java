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
 * Functional test interface for body-driven bulk-save
 * ({@code POST /{base}/bulk}) endpoints emitted by
 * {@code @Bulk(operations = SAVE_ALL)}.
 *
 * <p>
 * Verifies the success path (HTTP 200 with
 * {@code successCount = N}, {@code failureCount = 0}). The
 * partial-failure path is {@link FTBulkSavePartialFailureTest}.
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
 * class CompanyFT implements FTBulkSaveTest {
 *
 *     @Override
 *     public String getBasePath() {
 *
 *         return "/companies";
 *     }
 *
 *     @Override
 *     public String getValidBulkSaveBody() {
 *
 *         return "{\"items\":[{\"name\":\"A\"},{\"name\":\"B\"}]}";
 *     }
 *
 *     @Override
 *     public int getExpectedValidItemCount() {
 *
 *         return 2;
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTWritableTestBase
 * @since  0.9.0
 */
public interface FTBulkSaveTest extends FTWritableTestBase {

    /** Sub-path appended to {@link #getBasePath()} for body-driven bulk endpoints. */
    String BULK_SUB_PATH = "/bulk";

    /** JSON-path expression for the {@code BulkResult.successCount} component. */
    String JSON_SUCCESS_COUNT = "$.successCount";

    /** JSON-path expression for the {@code BulkResult.failureCount} component. */
    String JSON_FAILURE_COUNT = "$.failureCount";

    /**
     * Returns the JSON wire body for a fully valid bulk-save
     * request — an {@code {"items":[...]}} envelope whose elements
     * are all valid input DTOs.
     *
     * @return A JSON object literal in the bulk-request envelope
     *         shape.
     */
    String getValidBulkSaveBody();

    /**
     * Returns the expected number of valid items in the body
     * returned by {@link #getValidBulkSaveBody()}.
     *
     * @return The expected element count.
     */
    int getExpectedValidItemCount();

    @Test
    @DisplayName("Should return 200 with successCount=N and failureCount=0 when bulk save succeeds")
    default void shouldReturn200WhenBulkSaveAllItemsSucceed() {

        // Act / Assert
        requestClient().post()
            .uri(getBasePath() + BULK_SUB_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .body(getValidBulkSaveBody())
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_SUCCESS_COUNT)
            .isEqualTo(getExpectedValidItemCount())
            .jsonPath(JSON_FAILURE_COUNT)
            .isEqualTo(0);
    }
}

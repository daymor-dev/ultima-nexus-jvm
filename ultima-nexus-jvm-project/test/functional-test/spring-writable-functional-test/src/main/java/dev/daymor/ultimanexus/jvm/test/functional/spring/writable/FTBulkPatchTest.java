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
 * Functional test interface for body-driven bulk-patch
 * ({@code PATCH /{base}/bulk}) endpoints emitted by
 * {@code @Bulk(operations = PATCH_ALL)}.
 *
 * <p>
 * Verifies the success path for both RFC 6902 JSON Patch and
 * RFC 7396 JSON Merge Patch wire formats applied to multiple
 * entities in a single batch. The lenient partial-failure
 * path (HTTP 207 Multi-Status) is {@link FTBulkPatchPartialFailureTest}. Tests exercise the full HTTP
 * stack with a real database.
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
 * class CompanyFT implements FTBulkPatchTest {
 *
 *     @Override
 *     public String getBasePath() {
 *
 *         return "/companies";
 *     }
 *
 *     @Override
 *     public String createValidBulkJsonPatchBody() {
 *
 *         // persist N entities and return {"targetIds":[...],"items":[<rfc6902>...]}
 *     }
 *
 *     @Override
 *     public String createValidBulkMergePatchBody() {
 *
 *         // persist N entities and return {"targetIds":[...],"items":[<rfc7396>...]}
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
public interface FTBulkPatchTest extends FTWritableTestBase {

    /** Sub-path appended to {@link #getBasePath()} for body-driven bulk endpoints. */
    String BULK_SUB_PATH = "/bulk";

    /** RFC 6902 JSON Patch wire-format media type. */
    String JSON_PATCH_MEDIA_TYPE = "application/json-patch+json";

    /** RFC 7396 JSON Merge Patch wire-format media type. */
    String MERGE_PATCH_MEDIA_TYPE = "application/merge-patch+json";

    /** JSON-path expression for the {@code BulkResult.successCount} component. */
    String JSON_SUCCESS_COUNT = "$.successCount";

    /** JSON-path expression for the {@code BulkResult.failureCount} component. */
    String JSON_FAILURE_COUNT = "$.failureCount";

    /**
     * Persists the entities that will be patched and returns the
     * JSON wire body for a fully valid bulk JSON-Patch request.
     *
     * @return A JSON object literal in the bulk-patch envelope
     *         shape carrying RFC 6902 patches.
     */
    String createValidBulkJsonPatchBody();

    /**
     * Persists the entities that will be patched and returns the
     * JSON wire body for a fully valid bulk Merge-Patch request.
     *
     * @return A JSON object literal in the bulk-patch envelope
     *         shape carrying RFC 7396 merge patches.
     */
    String createValidBulkMergePatchBody();

    /**
     * Returns the expected number of valid items in the bodies
     * returned by {@link #createValidBulkJsonPatchBody()} and
     * {@link #createValidBulkMergePatchBody()}.
     *
     * @return The expected element count.
     */
    int getExpectedValidItemCount();

    @Test
    @DisplayName("Should return 200 when bulk JSON Patch applied to all items succeeds")
    default void shouldReturn200WhenBulkJsonPatchAllItemsSucceed() {

        // Arrange
        final String body = createValidBulkJsonPatchBody();

        // Act / Assert
        requestClient().patch()
            .uri(getBasePath() + BULK_SUB_PATH)
            .contentType(MediaType.parseMediaType(JSON_PATCH_MEDIA_TYPE))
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
    @DisplayName("Should return 200 when bulk Merge Patch applied to all items succeeds")
    default void shouldReturn200WhenBulkMergePatchAllItemsSucceed() {

        // Arrange
        final String body = createValidBulkMergePatchBody();

        // Act / Assert
        requestClient().patch()
            .uri(getBasePath() + BULK_SUB_PATH)
            .contentType(MediaType.parseMediaType(MERGE_PATCH_MEDIA_TYPE))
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
}

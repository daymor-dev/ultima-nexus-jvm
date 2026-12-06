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
 * Functional test interface for body-driven bulk-delete
 * ({@code DELETE /{base}/bulk}) endpoints emitted by
 * {@code @Bulk(operations = DELETE_ALL_BY_ID)}.
 *
 * <p>
 * Verifies the success path (HTTP 200 with {@code successCount}
 * equal to the number of submitted ids), the skip-on-missing-id
 * semantics (a non-existent id is reported as a {@code SKIPPED}
 * per-item outcome — and because {@code SKIPPED} is a successful
 * disposition, it counts toward {@code successCount}, not
 * {@code failureCount}) and the item-count safety bound that
 * rejects an over-cap request with HTTP 400. Tests exercise the
 * full HTTP stack with a real database.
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
 * class CompanyFT implements FTBulkDeleteByIdsTest {
 *
 *     @Override
 *     public String getBasePath() {
 *
 *         return "/companies";
 *     }
 *
 *     @Override
 *     public String createValidBulkDeleteBody() {
 *
 *         // persist N entities and return {"items":["<uuid>", ...]}
 *     }
 *
 *     @Override
 *     public String getBulkDeleteBodyWithUnknownIds() {
 *
 *         return "{\"items\":[\"00000000-0000-0000-0000-000000000000\"]}";
 *     }
 *
 *     @Override
 *     public String getOversizedBulkDeleteBody() {
 *
 *         // return a body with more ids than MAX_AFFECTED_ROWS allows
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
 * @see    FTBulkDeleteByIdsBaseTest
 * @since  0.9.0
 */
public interface FTBulkDeleteByIdsTest extends FTBulkDeleteByIdsBaseTest {

    /**
     * Returns the number of unknown ids carried by the body returned
     * from {@link #getBulkDeleteBodyWithUnknownIds()}. Each unknown id
     * is reported as a {@code SKIPPED} per-item outcome, which counts
     * toward {@code successCount}, so the test asserts
     * {@code successCount} equals this value and {@code failureCount}
     * is {@code 0}.
     *
     * @return The number of unknown ids in the unknown-id body.
     */
    int getExpectedUnknownIdCount();

    @Test
    @DisplayName("Should mark non-existent ids as SKIPPED when bulk delete by ids contains unknown ids")
    default void shouldSkipNonExistentIdsWhenBulkDeleteContainsUnknownIds() {

        // Act / Assert — a missing id is a SKIPPED outcome, and SKIPPED is a successful disposition, so it
        // counts toward successCount (not failureCount).
        requestClient().method(HttpMethod.DELETE)
            .uri(getBasePath() + BULK_SUB_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .body(getBulkDeleteBodyWithUnknownIds())
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_SUCCESS_COUNT)
            .isEqualTo(getExpectedUnknownIdCount())
            .jsonPath(JSON_FAILURE_COUNT)
            .isEqualTo(0);
    }
}

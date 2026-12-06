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
import org.springframework.http.MediaType;

/**
 * The lenient partial-failure path of body-driven bulk update: {@code 207 Multi-Status} with the per-item
 * outcomes.
 *
 * <p>
 * The mixed body pairs a valid item with one the <em>persistence</em> layer rejects at flush (a deferred column
 * or constraint violation the bulk executor catches per item), rather than the <em>domain</em> layer (a record
 * invariant that throws before the executor runs, yielding a 500). The generator mixes this suite in only for a
 * JPA entity whose over-filled field has a default-width column with no length or pattern bound and whose domain
 * model declares no constructor of its own; a hand-written subclass that knows its entity's deferred-failure mode
 * may mix it in as well.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class CompanyFT implements FTBulkUpdatePartialFailureTest {
 *
 *     @Override
 *     public String createMixedBulkUpdateBody() {
 *
 *         // persist N entities, embed one item that violates a constraint
 *     }
 *
 *     @Override
 *     public int getExpectedMixedSuccessCount() {
 *
 *         return 1;
 *     }
 *
 *     @Override
 *     public int getExpectedMixedFailureCount() {
 *
 *         return 1;
 *     }
 *
 *     // ... other template methods
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTBulkUpdateTest
 * @since  0.9.0
 */
public interface FTBulkUpdatePartialFailureTest extends FTBulkUpdateTest {

    /** RFC 7240 {@code Prefer} request-header name. */
    String PREFER_HEADER = "Prefer";

    /** {@code Prefer} value selecting the lenient per-item failure mode. */
    String PREFER_LENIENT = "handling=lenient";

    /** JSON-path expression for the {@code BulkResult.outcomes[]} per-item component. */
    String JSON_OUTCOMES = "$.outcomes";

    /**
     * Persists the entities that will be updated and returns the
     * JSON wire body for a mixed bulk-update request combining at
     * least one valid item with at least one item the persistence
     * layer will reject.
     *
     * @return A JSON object literal in the bulk-request envelope
     *         shape.
     */
    String createMixedBulkUpdateBody();

    /**
     * Returns the expected number of items that should succeed
     * under lenient mixed bulk-update with the body returned by
     * {@link #createMixedBulkUpdateBody()}.
     *
     * @return The expected success count.
     */
    int getExpectedMixedSuccessCount();

    /**
     * Returns the expected number of items that should fail under
     * lenient mixed bulk-update with the body returned by
     * {@link #createMixedBulkUpdateBody()}.
     *
     * @return The expected failure count.
     */
    int getExpectedMixedFailureCount();

    @Test
    @DisplayName("Should return 207 Multi-Status with per-item errors when bulk update partially fails")
    default void shouldReturn207WhenBulkUpdatePartiallyFailsUnderLenientMode() {

        // Arrange
        final String body = createMixedBulkUpdateBody();

        // Act / Assert
        requestClient().put()
            .uri(getBasePath() + BULK_SUB_PATH)
            .header(PREFER_HEADER, PREFER_LENIENT)
            .contentType(MediaType.APPLICATION_JSON)
            .body(body)
            .exchange()
            .expectStatus()
            .isEqualTo(HttpStatus.MULTI_STATUS)
            .expectBody()
            .jsonPath(JSON_SUCCESS_COUNT)
            .isEqualTo(getExpectedMixedSuccessCount())
            .jsonPath(JSON_FAILURE_COUNT)
            .isEqualTo(getExpectedMixedFailureCount())
            .jsonPath(JSON_OUTCOMES)
            .isArray();
    }
}

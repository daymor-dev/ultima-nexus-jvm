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
 * Functional test interface for partial-update (PATCH) endpoints
 * emitted by {@code @GenerateStack} / {@code @GenerateApplication}.
 *
 * <p>
 * Verifies what every PATCH controller endpoint serves: the
 * framework-typed {@code application/json} body, HTTP 415 on an
 * unsupported media type and HTTP 404 on a missing entity. The
 * strategy-specific cases live in their own suites, mixed in only for an
 * entity that serves the strategy: {@link FTPatchJsonPatchByIdTest}
 * (RFC 6902, including HTTP 400 on a malformed JSON Pointer),
 * {@link FTPatchMergePatchByIdTest} (RFC 7396) and
 * {@link FTPatchIdempotencyKeyTest} (HTTP 422 on an
 * {@code Idempotency-Key} collision).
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
 * class CompanyFT implements FTPatchByIdTest {
 *
 *     @Override
 *     public String getBasePath() {
 *
 *         return "/companies";
 *     }
 *
 *     @Override
 *     public String createAndPersistEntityReturningIdPath() {
 *
 *         // persist an entity and return its UUID as a string
 *     }
 *
 *     @Override
 *     public String getNonExistentIdPath() {
 *
 *         return "00000000-0000-0000-0000-000000000000";
 *     }
 *
 *     @Override
 *     public String getValidTypedPatchBody() {
 *
 *         return "{\"name\":\"Updated\"}";
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTWritableTestBase
 * @since  0.9.0
 */
public interface FTPatchByIdTest extends FTWritableTestBase {

    /** Unsupported media type expected to be rejected with HTTP 415. */
    String UNSUPPORTED_MEDIA_TYPE = "application/xml";

    /**
     * Persists an entity and returns its ID as a String path
     * segment suitable for URL construction.
     *
     * @return The persisted entity's ID as a String.
     */
    String createAndPersistEntityReturningIdPath();

    /**
     * Returns an ID path segment for a non-existent entity.
     *
     * @return A non-existent ID as a String path segment.
     */
    String getNonExistentIdPath();

    /**
     * Returns a valid framework-typed PATCH body (the generated
     * {@code <Entity>PatchRequest} record serialised as JSON)
     * targeting a mutable property of the entity under test.
     *
     * @return A JSON object literal matching the
     *         {@code <Entity>PatchRequest} shape.
     */
    String getValidTypedPatchBody();

    @Test
    @DisplayName("Should return 200 when PATCH uses application/json typed body")
    default void shouldReturn200WhenTypedPatchSucceeds() {

        // Arrange
        final String idPath = createAndPersistEntityReturningIdPath();

        // Act / Assert
        requestClient().patch()
            .uri(getBasePath() + "/" + idPath)
            .contentType(MediaType.APPLICATION_JSON)
            .body(getValidTypedPatchBody())
            .exchange()
            .expectStatus()
            .isOk();
    }

    @Test
    @DisplayName("Should return 415 when PATCH uses an unsupported media type")
    default void shouldReturn415WhenPatchMediaTypeUnsupported() {

        // Arrange
        final String idPath = createAndPersistEntityReturningIdPath();

        // Act / Assert
        requestClient().patch()
            .uri(getBasePath() + "/" + idPath)
            .contentType(MediaType.parseMediaType(UNSUPPORTED_MEDIA_TYPE))
            .body(getValidTypedPatchBody())
            .exchange()
            .expectStatus()
            .isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
    }

    @Test
    @DisplayName("Should return 404 when PATCH targets a non-existent entity")
    default void shouldReturn404WhenPatchTargetsNonExistentEntity() {

        // Act / Assert — the typed application/json body is accepted by
        // every PATCH endpoint, so a missing-id 404 is asserted
        // independently of which patch strategy an entity curates.
        requestClient().patch()
            .uri(getBasePath() + "/" + getNonExistentIdPath())
            .contentType(MediaType.APPLICATION_JSON)
            .body(getValidTypedPatchBody())
            .exchange()
            .expectStatus()
            .isNotFound();
    }
}

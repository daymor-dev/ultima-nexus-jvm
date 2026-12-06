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
 * Functional test interface for the {@code Idempotency-Key} header on a
 * PATCH endpoint: the same key carrying a different body answers HTTP 422.
 *
 * <p>
 * Only an entity declaring
 * {@code @ApiMeta(versioning = @Versioning(idempotent = true))} emits the
 * replay filter, and the probe sends Merge Patch bodies, so the generator
 * mixes this suite in only for an idempotent entity that serves the Merge
 * Patch strategy; no test here depends on a runtime condition.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FTPatchByIdTest
 * @since  0.9.0
 */
public interface FTPatchIdempotencyKeyTest extends FTWritableTestBase {

    /** IETF draft-ietf-httpapi-idempotency-key-header request-header name. */
    String IDEMPOTENCY_KEY_HEADER = "Idempotency-Key";

    /** RFC 7396 JSON Merge Patch wire-format media type. */
    String MERGE_PATCH_MEDIA_TYPE = "application/merge-patch+json";

    /**
     * Persists an entity and returns its ID as a String path segment.
     *
     * @return The persisted entity's ID as a String.
     */
    String createAndPersistEntityReturningIdPath();

    /**
     * Returns a valid RFC 7396 JSON Merge Patch document body targeting a
     * mutable property of the entity under test.
     *
     * @return A JSON object literal containing the merge patch.
     */
    String getValidMergePatchBody();

    /**
     * Returns a merge-patch body that mutates the entity to a different
     * terminal state than {@link #getValidMergePatchBody()}.
     *
     * @return A JSON object literal containing a merge patch different from
     *         {@link #getValidMergePatchBody()}.
     */
    String getAlternateValidMergePatchBody();

    @Test
    @DisplayName("Should return 422 when same Idempotency-Key carries a different body")
    default void shouldReturn422WhenIdempotencyKeyCollidesWithDifferentBody() {

        // Arrange
        final String idPath = createAndPersistEntityReturningIdPath();
        final String idempotencyKey = "ft-patch-" + idPath;

        requestClient().patch()
            .uri(getBasePath() + "/" + idPath)
            .header(IDEMPOTENCY_KEY_HEADER, idempotencyKey)
            .contentType(MediaType.parseMediaType(MERGE_PATCH_MEDIA_TYPE))
            .body(getValidMergePatchBody())
            .exchange()
            .expectStatus()
            .isOk();

        // Act / Assert
        requestClient().patch()
            .uri(getBasePath() + "/" + idPath)
            .header(IDEMPOTENCY_KEY_HEADER, idempotencyKey)
            .contentType(MediaType.parseMediaType(MERGE_PATCH_MEDIA_TYPE))
            .body(getAlternateValidMergePatchBody())
            .exchange()
            .expectStatus()
            .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
    }
}

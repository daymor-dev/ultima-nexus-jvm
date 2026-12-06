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
 * Functional test interface for the RFC 6902 JSON Patch
 * ({@code application/json-patch+json}) strategy of a PATCH endpoint: a
 * valid patch answers HTTP 200 and a malformed JSON Pointer HTTP 400.
 *
 * <p>
 * The generator mixes this suite in only for an entity whose
 * {@code @Patch} and {@code @ApiMeta(consumes)} serve the strategy, so no
 * test here depends on a runtime condition.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FTPatchByIdTest
 * @since  0.9.0
 */
public interface FTPatchJsonPatchByIdTest extends FTWritableTestBase {

    /** RFC 6902 JSON Patch wire-format media type. */
    String JSON_PATCH_MEDIA_TYPE = "application/json-patch+json";

    /**
     * Persists an entity and returns its ID as a String path segment.
     *
     * @return The persisted entity's ID as a String.
     */
    String createAndPersistEntityReturningIdPath();

    /**
     * Returns a valid RFC 6902 JSON Patch document body targeting a mutable
     * property of the entity under test.
     *
     * @return A JSON array literal containing one or more patch operations.
     */
    String getValidJsonPatchBody();

    /**
     * Returns an RFC 6902 JSON Patch body whose {@code path} component is a
     * malformed JSON Pointer (for example, missing the leading {@code "/"}).
     *
     * @return A JSON array literal containing a syntactically invalid patch
     *         operation.
     */
    String getMalformedJsonPointerPatchBody();

    @Test
    @DisplayName("Should return 200 when PATCH uses application/json-patch+json")
    default void shouldReturn200WhenJsonPatchSucceeds() {

        // Arrange
        final String idPath = createAndPersistEntityReturningIdPath();

        // Act / Assert
        requestClient().patch()
            .uri(getBasePath() + "/" + idPath)
            .contentType(MediaType.parseMediaType(JSON_PATCH_MEDIA_TYPE))
            .body(getValidJsonPatchBody())
            .exchange()
            .expectStatus()
            .isOk();
    }

    @Test
    @DisplayName("Should return 400 when PATCH JSON Pointer is malformed")
    default void shouldReturn400WhenJsonPointerMalformed() {

        // Arrange
        final String idPath = createAndPersistEntityReturningIdPath();

        // Act / Assert
        requestClient().patch()
            .uri(getBasePath() + "/" + idPath)
            .contentType(MediaType.parseMediaType(JSON_PATCH_MEDIA_TYPE))
            .body(getMalformedJsonPointerPatchBody())
            .exchange()
            .expectStatus()
            .isBadRequest();
    }
}

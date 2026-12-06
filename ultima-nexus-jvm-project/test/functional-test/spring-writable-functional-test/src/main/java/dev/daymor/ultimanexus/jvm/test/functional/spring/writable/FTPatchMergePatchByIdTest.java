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
 * Functional test interface for the RFC 7396 JSON Merge Patch
 * ({@code application/merge-patch+json}) strategy of a PATCH endpoint: a
 * valid merge patch answers HTTP 200.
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
public interface FTPatchMergePatchByIdTest extends FTWritableTestBase {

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

    @Test
    @DisplayName("Should return 200 when PATCH uses application/merge-patch+json")
    default void shouldReturn200WhenMergePatchSucceeds() {

        // Arrange
        final String idPath = createAndPersistEntityReturningIdPath();

        // Act / Assert
        requestClient().patch()
            .uri(getBasePath() + "/" + idPath)
            .contentType(MediaType.parseMediaType(MERGE_PATCH_MEDIA_TYPE))
            .body(getValidMergePatchBody())
            .exchange()
            .expectStatus()
            .isOk();
    }
}

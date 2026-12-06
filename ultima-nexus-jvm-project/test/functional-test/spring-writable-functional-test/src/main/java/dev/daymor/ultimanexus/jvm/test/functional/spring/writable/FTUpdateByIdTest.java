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
 * Functional test interface for full-update (PUT) endpoints.
 *
 * <p>
 * Provides default tests that verify the PUT endpoint returns
 * 200 when the entity is updated. Tests exercise the full HTTP stack with a real
 * database.
 * </p>
 *
 * <p>
 * This interface can be composed with other FT interfaces in a
 * single test class. Shared template methods like
 * {@link #requestClient()}, {@link #getBasePath()},
 * {@link #getValidInputJson()}, and
 * {@link #createAndPersistEntityReturningIdPath()} only need to
 * be implemented once.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class CompanyFT implements FTUpdateByIdTest {
 *
 *     @Override
 *     public String getBasePath() {
 *
 *         return "/companies";
 *     }
 *
 *     @Override
 *     public String getValidInputJson() {
 *
 *         return "{\"name\":\"Updated\"}";
 *     }
 *
 *     // ... other template methods
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface FTUpdateByIdTest extends FTWritableTestBase {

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
     * Returns a valid JSON request body for an update operation
     * targeting the entity with the given ID. Override this if
     * the update endpoint requires the entity ID in the request
     * body.
     *
     * <p>
     * Defaults to {@link #getValidInputJson()}.
     * </p>
     *
     * @param  idPath The ID of the entity being updated.
     * @return        A JSON string representing a valid update
     *                input.
     */
    default String getValidUpdateInputJson(final String idPath) {

        return getValidInputJson();
    }

    @Test
    @DisplayName("Should return 200 when update succeeds")
    default void shouldReturn200WhenUpdateSucceeds() {

        // Arrange
        final String idPath = createAndPersistEntityReturningIdPath();

        // Act / Assert
        requestClient().put()
            .uri(getBasePath() + "/" + idPath)
            .contentType(MediaType.APPLICATION_JSON)
            .body(getValidUpdateInputJson(idPath))
            .exchange()
            .expectStatus()
            .isOk();
    }
}

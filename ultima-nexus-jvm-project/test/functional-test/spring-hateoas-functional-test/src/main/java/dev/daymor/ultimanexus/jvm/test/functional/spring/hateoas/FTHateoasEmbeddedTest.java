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

package dev.daymor.ultimanexus.jvm.test.functional.spring.hateoas;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The HAL {@code _embedded} block of a collection response.
 *
 * <p>
 * The generator mixes this suite in only for an entity that exposes a {@code findAll} collection endpoint; one
 * whose operation set omits it has no collection to carry the block.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class CompanyFT implements FTHateoasEmbeddedTest {
 *
 *     @Override
 *     public String createAndPersistEntityReturningIdPath() {
 *
 *         return persistCompany().getId().toString();
 *     }
 *
 *     // ... other template methods
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTHateoasLinksTest
 * @since  0.9.0
 */
public interface FTHateoasEmbeddedTest extends FTHateoasTestBase {

    /** JSON path for the {@code _embedded} block on collection endpoints. */
    String JSON_EMBEDDED = "$._embedded";

    @Test
    @DisplayName("Collection GET response includes _embedded block")
    default void shouldEmbedCollectionsInCorrectShape() {

        // Arrange
        createAndPersistEntityReturningIdPath();

        // Act / Assert
        requestClient().get()
            .uri(getBasePath())
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_EMBEDDED)
            .exists();
    }
}

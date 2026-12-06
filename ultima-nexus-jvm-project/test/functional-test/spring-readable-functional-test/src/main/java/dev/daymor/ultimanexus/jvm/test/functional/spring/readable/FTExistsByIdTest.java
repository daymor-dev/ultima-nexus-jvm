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

package dev.daymor.ultimanexus.jvm.test.functional.spring.readable;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

/**
 * Functional test interface for exists-by-ID endpoints.
 *
 * <p>
 * Provides default tests that verify the GET
 * {@code /exists/{id}} endpoint returns 200 when the entity
 * exists, and 404 when it does not. Tests exercise the full
 * HTTP stack with a real database.
 * </p>
 *
 * <p>
 * This interface can be composed with other FT interfaces in a
 * single test class. Shared template methods like
 * {@link #requestClient()}, {@link #getBasePath()}, and
 * {@link #cleanDatabase()} only need to be implemented
 * once.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * @AutoConfigureRestTestClient
 * @Import(PostgresContainerTestConfig.class)
 * class CompanyFT implements FTJpaTestBase, FTExistsByIdTest {
 *
 *     @Autowired
 *     private HttpTestClient client;
 *
 *     @Autowired
 *     private EntityManagerFactory emf;
 *
 *     @BeforeEach
 *     void setUp() {
 *
 *         cleanDatabase();
 *     }
 *
 *     @Override
 *     public HttpTestClient requestClient() {
 *
 *         return client;
 *     }
 *
 *     @Override
 *     public EntityManagerFactory getEntityManagerFactory() {
 *
 *         return emf;
 *     }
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
 *         // persist and return its UUID as string
 *     }
 *
 *     @Override
 *     public String getNonExistentIdPath() {
 *
 *         return "00000000-0000-0000-0000-000000000000";
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTTestBase
 * @since  0.9.0
 */
public interface FTExistsByIdTest extends FTTestBase {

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

    @Test
    @DisplayName("Should return 200 when entity exists" + " for exists by ID")
    default void shouldReturn200WhenEntityExistsForExistsById() {

        // Arrange
        final String idPath = createAndPersistEntityReturningIdPath();

        // Act / Assert
        requestClient().head().uri(getBasePath() + "/" + idPath).exchange().expectStatus().isOk();
    }

    @Test
    @DisplayName("Should return 404 when entity does not exist" + " for exists by ID")
    default void shouldReturn404WhenEntityDoesNotExistForExistsById() {

        // Act / Assert
        requestClient().head().uri(getBasePath() + "/" + getNonExistentIdPath()).exchange().expectStatus().isNotFound();
    }
}

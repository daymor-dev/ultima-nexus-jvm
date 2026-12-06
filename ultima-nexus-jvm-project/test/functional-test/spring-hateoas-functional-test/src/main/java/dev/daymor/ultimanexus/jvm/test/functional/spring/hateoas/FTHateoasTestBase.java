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

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

/**
 * Base interface for HAL / HATEOAS functional tests.
 *
 * <p>
 * Extends {@link FTTestBase} with template methods specific to
 * HAL response assertions: persisting an entity and returning
 * its ID path segment for URL construction. When a concrete test
 * class implements multiple HATEOAS FT interfaces, these methods
 * only need to be implemented once.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * @AutoConfigureRestTestClient
 * @Import(PostgresContainerTestConfig.class)
 * class CompanyFT implements FTJpaTestBase, FTHateoasLinksTest {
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
 *         // persist and return its UUID as a String path segment
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTTestBase
 * @since  0.9.0
 */
public interface FTHateoasTestBase extends FTTestBase {

    /**
     * Persists an entity and returns its ID as a String path
     * segment suitable for URL construction.
     *
     * @return The persisted entity's ID as a String.
     */
    String createAndPersistEntityReturningIdPath();
}

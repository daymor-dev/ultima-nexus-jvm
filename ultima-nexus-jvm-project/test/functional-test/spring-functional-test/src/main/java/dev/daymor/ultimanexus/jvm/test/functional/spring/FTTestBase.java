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

package dev.daymor.ultimanexus.jvm.test.functional.spring;

import dev.daymor.ultimanexus.jvm.test.functional.spring.client.HttpTestClient;

/**
 * Base interface for functional tests that exercise the full
 * HTTP stack with a real database.
 *
 * <p>
 * Centralizes the shared template methods that all FT test
 * interfaces require: the {@link HttpTestClient} for making HTTP
 * requests and the controller's base path. When a concrete test
 * class implements multiple FT interfaces, these methods only need
 * to be implemented once.
 * </p>
 *
 * <p>
 * Provides a {@link #cleanDatabase()} hook that a concrete test
 * overrides to empty its store through the store's own bean (a JDBC
 * aggregate template, a jOOQ {@code DSLContext}, an R2DBC entity
 * template); a JPA entity's test composes
 * {@code FTJpaTestBase}, which truncates through the entity manager
 * factory. Call it in a {@code @BeforeEach} method in your concrete
 * test class, since {@code @Transactional} does not work with
 * {@code RANDOM_PORT} (separate threads).
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * @AutoConfigureRestTestClient
 * @Import(PostgresContainerTestConfig.class)
 * class CompanyFT implements FTFindByIdTest {
 *
 *     @Autowired
 *     private HttpTestClient client;
 *
 *     @Autowired
 *     private JdbcAggregateTemplate template;
 *
 *     @BeforeEach
 *     void setUp() {
 *
 *         cleanDatabase();
 *     }
 *
 *     @Override
 *     public HttpTestClient getClient() {
 *
 *         return HttpTestClients.of(client);
 *     }
 *
 *     @Override
 *     public void cleanDatabase() {
 *
 *         template.deleteAll(CompanyEntity.class);
 *     }
 *
 *     @Override
 *     public String getBasePath() {
 *
 *         return "/companies";
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface FTTestBase {

    /**
     * Returns the {@link HttpTestClient} instance for performing
     * HTTP requests against the running server.
     *
     * @return The HttpTestClient instance.
     */
    HttpTestClient getClient();

    /**
     * Returns the {@link HttpTestClient} the behaviour-exercising
     * tests use to issue their requests.
     *
     * <p>
     * Defaults to {@link #getClient()} — an unauthenticated client.
     * A concrete test for a {@code @Secured} resource overrides this
     * to return a client carrying the credentials the endpoints
     * require, so the CRUD / read / write / query tests reach the
     * handler instead of being rejected at the security filter chain.
     * The raw {@link #getClient()} remains available to the security
     * tests that assert the unauthenticated and wrong-role outcomes
     * directly.
     * </p>
     *
     * @return The client used to issue the behaviour requests.
     */
    default HttpTestClient requestClient() {

        return getClient();
    }

    /**
     * Returns the base path of the controller under test
     * (e.g. {@code "/companies"}). Do not include the servlet
     * context path — {@link HttpTestClient} handles it.
     *
     * @return The base path without the context path.
     */
    String getBasePath();

    /**
     * Empties the store the entity under test is kept in, resetting it
     * to an empty state. Call this method in a {@code @BeforeEach} hook
     * in your concrete test class.
     *
     * <p>
     * The default does nothing, which is right for an entity with no
     * database. A test of an entity that has one overrides it; the
     * generated functional tests do, and a JPA entity's composes
     * {@code FTJpaTestBase} for the entity-manager truncation.
     * </p>
     */
    default void cleanDatabase() {

        // Nothing to empty: a test over a store overrides this.
    }
}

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

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Test configuration that provides a <strong>pristine, isolated</strong>
 * PostgreSQL container for tests that must own an empty schema —
 * database-migration tests in particular.
 *
 * <p>
 * Unlike {@link PostgresContainerTestConfig}, which shares one container
 * across every functional-test context, this configuration gives each
 * importing context a database of its own. A migration test proves that
 * Flyway or Liquibase builds the schema from nothing, so it cannot share
 * a database another test has already populated through
 * {@code spring.jpa.hibernate.ddl-auto=update}: Flyway would refuse to
 * migrate a non-empty schema that has no schema-history table, and any
 * tables a migration test creates would clash with Hibernate-managed
 * tests that run afterwards. Owning a dedicated, empty database removes
 * that cross-test interference entirely.
 * </p>
 *
 * <p>
 * The container is a plain Spring-managed {@code @Bean}, which is exactly
 * right here: Spring starts it before every other bean and stops it after
 * they are destroyed, so the container's lifetime is its context's. That
 * is the behaviour an isolated database wants — the container is born and
 * dies with the one context that uses it, and nothing outlives the test
 * that needed it. A container that must instead survive its context (one
 * shared by many) cannot be a plain bean for that same reason; see
 * {@link PostgresContainerTestConfig}.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 * import org.springframework.context.annotation.Import;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * @Import(IsolatedPostgresContainerTestConfig.class)
 * class MigrationFlywayFT {
 *
 *     // A fresh, empty PostgreSQL database is started and wired,
 *     // so Flyway/Liquibase can build the schema from scratch
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@TestConfiguration(proxyBeanMethods = false)
public class IsolatedPostgresContainerTestConfig {

    /**
     * Provides a fresh PostgreSQL container scoped to the importing test
     * context, wired as a Spring Boot {@link ServiceConnection}.
     *
     * @return The empty PostgreSQL container; Spring starts it.
     */
    @Bean
    @ServiceConnection
    @SuppressWarnings("resource")
    public PostgreSQLContainer postgres() {

        return new PostgreSQLContainer(PostgresImage.resolve());
    }
}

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

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

import org.junit.jupiter.api.Test;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;
import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.boot.testcontainers.lifecycle.TestcontainersLifecycleApplicationContextInitializer;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test proving the container {@link PostgresContainerTestConfig} shares outlives the Spring
 * contexts that import it.
 *
 * <p>
 * Spring Boot's Testcontainers support closes every container bean when its context is destroyed, and
 * the TestContext cache destroys the least recently used context once it overflows. A shared container
 * stopped that way is restarted empty, on a new port, by the next context to import it, while the
 * databases this JVM already provisioned are still recorded as present: the next context then fails with
 * {@code database "..." does not exist}. The tests close a context the way the cache does and use the
 * container afterwards.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PostgresContainerTestConfigLifecycleIT {

    /** The application name the per-application database is derived from. */
    private static final String APPLICATION_NAME = "spring.application.name=lifecycle-probe";

    // The container is the JVM-wide shared one; closing it here would defeat what the test proves.
    @SuppressWarnings("PMD.CloseResource")
    @Test
    void shouldKeepTheSharedContainerRunningWhenAnImportingContextCloses() {

        final PostgreSQLContainer container;

        try (AnnotationConfigApplicationContext context = importingContext()) {

            container = context.getBean(PostgreSQLContainer.class);
        }
        assertThat(container.isRunning()).isTrue();
    }

    @Test
    void shouldKeepTheProvisionedDatabaseReachableWhenAnEarlierContextClosed() throws SQLException {

        final String url;
        final String username;
        final String password;

        try (AnnotationConfigApplicationContext first = importingContext()) {

            final JdbcConnectionDetails details = first.getBean(JdbcConnectionDetails.class);

            url = details.getJdbcUrl();
            username = details.getUsername();
            password = details.getPassword();
        }

        try (AnnotationConfigApplicationContext second = importingContext()) {

            final JdbcConnectionDetails details = second.getBean(JdbcConnectionDetails.class);

            try (Connection connection = DriverManager.getConnection(url, username, password)) {

                assertThat(connection.isValid(1)).isTrue();
            }
            assertThat(details.getJdbcUrl()).isEqualTo(url);
        }
    }

    private static AnnotationConfigApplicationContext importingContext() {

        final AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();

        new TestcontainersLifecycleApplicationContextInitializer().initialize(context);
        TestPropertyValues.of(APPLICATION_NAME).applyTo(context);
        context.register(PostgresContainerTestConfig.class);
        context.refresh();
        return context;
    }
}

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

package dev.daymor.ultimanexus.jvm.configuration.spring.migration;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link MigrationLocationPostProcessor}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MigrationLocationPostProcessorTest {

    /** Property source name for a user-provided override. */
    private static final String USER_PROPERTY_SOURCE = "userDefined";

    /** A user-chosen Flyway location overriding the default. */
    private static final String USER_FLYWAY_LOCATION = "classpath:db/migration";

    /** System under test. */
    private final MigrationLocationPostProcessor postProcessor = new MigrationLocationPostProcessor();

    @Test
    void shouldDefaultFlywayAndLiquibaseLocationsToGeneratedPaths() {

        final MockEnvironment environment = new MockEnvironment();

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getPropertySources().contains(MigrationLocationPostProcessor.PROPERTY_SOURCE_NAME))
            .isTrue();
        assertThat(environment.getProperty(MigrationLocationPostProcessor.FLYWAY_LOCATIONS_PROPERTY))
            .contains("META-INF/db/migration");
        assertThat(environment.getProperty(MigrationLocationPostProcessor.LIQUIBASE_CHANGELOG_PROPERTY))
            .contains("META-INF/db/changelog");
    }

    @Test
    void shouldYieldToUserProvidedFlywayLocation() {

        final MockEnvironment environment = new MockEnvironment();
        final MapPropertySource userSource = new MapPropertySource(USER_PROPERTY_SOURCE,
            Map.of(MigrationLocationPostProcessor.FLYWAY_LOCATIONS_PROPERTY, USER_FLYWAY_LOCATION));
        environment.getPropertySources().addFirst(userSource);

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(MigrationLocationPostProcessor.FLYWAY_LOCATIONS_PROPERTY))
            .as("User-set Flyway location must win over the defaults PropertySource")
            .isEqualTo(USER_FLYWAY_LOCATION);
    }

    @Test
    void shouldRegisterAtLowestPrecedence() {

        final MockEnvironment environment = new MockEnvironment();
        final int initialSize = environment.getPropertySources().size();

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getPropertySources().size()).isEqualTo(initialSize + 1);
        assertThat(environment.getPropertySources()
            .precedenceOf(environment.getPropertySources().get(MigrationLocationPostProcessor.PROPERTY_SOURCE_NAME)))
            .isEqualTo(initialSize);
    }
}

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

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Points Flyway and Liquibase at the generated migration location by
 * shipping <em>default</em> values for their location properties.
 *
 * <p>
 * The framework's annotation processor emits database migrations under
 * {@code classpath:/META-INF/db/migration} (Flyway versioned scripts)
 * and {@code classpath:/META-INF/db/changelog} (a Liquibase changelog),
 * derived from the annotated entities. Spring Boot's own Flyway and
 * Liquibase auto-configuration otherwise looks under
 * {@code classpath:db/migration} and a default changelog path, so this
 * post-processor adds the generated locations as defaults. Both
 * providers' properties are set unconditionally: a property for a
 * provider that is not on the classpath is simply ignored, so the
 * framework stays migration-provider-neutral.
 * </p>
 *
 * <p>
 * The defaults are contributed through a {@link MapPropertySource}
 * registered at {@link Ordered#LOWEST_PRECEDENCE the lowest precedence},
 * so any value the application supplies — in {@code application.yml}, an
 * environment variable, a command-line argument, or a profile —
 * overrides them. An application that keeps its own migrations sets
 * {@code spring.flyway.locations} or {@code spring.liquibase.change-log}
 * explicitly.
 * </p>
 *
 * {@snippet :
 * // Registered via META-INF/spring.factories — no application code
 * // needed. Users override by setting, e.g.:
 * // spring.flyway.locations=classpath:db/migration
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class MigrationLocationPostProcessor implements EnvironmentPostProcessor, Ordered {

    /**
     * Name under which the defaults {@link MapPropertySource} is
     * registered in the environment. Used by tests to assert the source
     * is present.
     */
    public static final String PROPERTY_SOURCE_NAME = "ultimaNexusMigrationLocationDefaults";

    /** The Flyway migration-scripts location property. */
    public static final String FLYWAY_LOCATIONS_PROPERTY = "spring.flyway.locations";

    /** The Liquibase master-changelog property. */
    public static final String LIQUIBASE_CHANGELOG_PROPERTY = "spring.liquibase.change-log";

    /** The classpath location of the generated Flyway scripts. */
    private static final String FLYWAY_LOCATION = "classpath:db/migration,classpath:/META-INF/db/migration";

    /** The classpath location of the generated Liquibase changelog. */
    private static final String LIQUIBASE_CHANGELOG = "classpath:/META-INF/db/changelog/db.changelog-master.sql";

    /** The backing map of migration-location defaults. */
    private static final Map<String, Object> DEFAULTS
        = Map.of(FLYWAY_LOCATIONS_PROPERTY, FLYWAY_LOCATION, LIQUIBASE_CHANGELOG_PROPERTY, LIQUIBASE_CHANGELOG);

    @Override
    public void postProcessEnvironment(final ConfigurableEnvironment environment, final SpringApplication application) {

        environment.getPropertySources().addLast(new MapPropertySource(PROPERTY_SOURCE_NAME, DEFAULTS));
    }

    @Override
    public int getOrder() {

        // Run last so any EnvironmentPostProcessor that adds a
        // higher-precedence source (e.g. profile-specific overrides)
        // still takes precedence over these defaults.
        return LOWEST_PRECEDENCE;
    }
}

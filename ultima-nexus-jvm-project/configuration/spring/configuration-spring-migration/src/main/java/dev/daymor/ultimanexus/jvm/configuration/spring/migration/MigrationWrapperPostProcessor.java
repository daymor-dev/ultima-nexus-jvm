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

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Translates the {@code ultima-nexus.migration.*} keys of {@link MigrationProperties} into the
 * Spring-native Flyway and Liquibase settings.
 *
 * <p>
 * The translated values go into a {@link MapPropertySource} added at the end of the environment, ahead
 * of the generated-location defaults of {@link MigrationLocationPostProcessor} (which runs later). A
 * native key the application sets in any ordinary source therefore wins over the wrapped key.
 * </p>
 *
 * {@snippet :
 * // Registered via META-INF/spring.factories — no application code needed.
 * // ultima-nexus.migration.baseline-on-migrate=true -> spring.flyway.baseline-on-migrate=true
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class MigrationWrapperPostProcessor implements EnvironmentPostProcessor, Ordered {

    /** Name under which the translated {@link MapPropertySource} is registered. */
    public static final String PROPERTY_SOURCE_NAME = "ultimaNexusMigrationWrapper";

    /** The Flyway baseline switch. */
    public static final String BASELINE_ON_MIGRATE_PROPERTY = "spring.flyway.baseline-on-migrate";

    /** The Flyway baseline version. */
    public static final String BASELINE_VERSION_PROPERTY = "spring.flyway.baseline-version";

    /** The Liquibase switch. */
    public static final String LIQUIBASE_ENABLED_PROPERTY = "spring.liquibase.enabled";

    /** How far ahead of the lowest precedence the wrapper runs, so the framework defaults run after it. */
    private static final int ORDER_BEFORE_DEFAULTS = 100;

    @Override
    public void postProcessEnvironment(final ConfigurableEnvironment environment, final SpringApplication application) {

        final MigrationProperties properties
            = Binder.get(environment).bind(MigrationProperties.PREFIX, MigrationProperties.class).orElse(null);

        if (properties == null) {

            return;
        }

        final Map<String, Object> translated = new LinkedHashMap<>(4);

        if (properties.baselineOnMigrate() != null) {

            translated.put(BASELINE_ON_MIGRATE_PROPERTY, properties.baselineOnMigrate());
        }

        if (properties.baselineVersion() != null) {

            translated.put(BASELINE_VERSION_PROPERTY, properties.baselineVersion());
        }

        if (properties.liquibase().enabled() != null) {

            translated.put(LIQUIBASE_ENABLED_PROPERTY, properties.liquibase().enabled());
        }

        if (properties.liquibase().changeLog() != null) {

            translated.put(MigrationLocationPostProcessor.LIQUIBASE_CHANGELOG_PROPERTY,
                properties.liquibase().changeLog());
        }

        if (!translated.isEmpty()) {

            environment.getPropertySources().addLast(new MapPropertySource(PROPERTY_SOURCE_NAME, translated));
        }
    }

    @Override
    public int getOrder() {

        return LOWEST_PRECEDENCE - ORDER_BEFORE_DEFAULTS;
    }
}

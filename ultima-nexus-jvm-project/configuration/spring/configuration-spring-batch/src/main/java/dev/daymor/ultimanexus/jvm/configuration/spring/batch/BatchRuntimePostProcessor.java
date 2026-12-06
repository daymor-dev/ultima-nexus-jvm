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

package dev.daymor.ultimanexus.jvm.configuration.spring.batch;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Translates the {@code ultima-nexus.batch.*} keys of {@link BatchRuntimeProperties} into the Spring-native Spring
 * Batch settings.
 *
 * <p>
 * The translated values go into a {@link MapPropertySource} added at the end of the environment, so a native key the
 * application sets in any ordinary source wins over the wrapped key.
 * </p>
 *
 * {@snippet :
 * // Registered via META-INF/spring.factories - no application code needed.
 * // ultima-nexus.batch.launch-on-startup=false -> spring.batch.job.enabled=false
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class BatchRuntimePostProcessor implements EnvironmentPostProcessor, Ordered {

    /** Name under which the translated {@link MapPropertySource} is registered. */
    public static final String PROPERTY_SOURCE_NAME = "ultimaNexusBatchRuntimeWrapper";

    /** The launch-on-startup switch. */
    public static final String LAUNCH_ON_STARTUP_PROPERTY = "spring.batch.job.enabled";

    /** The schema initialisation mode. */
    public static final String INITIALIZE_SCHEMA_PROPERTY = "spring.batch.jdbc.initialize-schema";

    /** How far ahead of the lowest precedence the wrapper runs, so the framework defaults run after it. */
    private static final int ORDER_BEFORE_DEFAULTS = 100;

    @Override
    public void postProcessEnvironment(final ConfigurableEnvironment environment, final SpringApplication application) {

        final BatchRuntimeProperties properties
            = Binder.get(environment).bind(BatchRuntimeProperties.PREFIX, BatchRuntimeProperties.class).orElse(null);

        if (properties == null) {

            return;
        }

        final Map<String, Object> translated = new LinkedHashMap<>(2);

        if (properties.launchOnStartup() != null) {

            translated.put(LAUNCH_ON_STARTUP_PROPERTY, properties.launchOnStartup());
        }

        if (properties.initializeSchema() != null) {

            translated.put(INITIALIZE_SCHEMA_PROPERTY, properties.initializeSchema());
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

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

package dev.daymor.ultimanexus.jvm.configuration.spring.jpa.runtime;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Translates the {@code ultima-nexus.persistence.*} keys of {@link PersistenceRuntimeProperties} into
 * the Spring-native JPA settings.
 *
 * <p>
 * The translated values go into a {@link MapPropertySource} added at the end of the environment, ahead
 * of the framework defaults of {@link JpaRuntimeDefaultsPostProcessor} (which runs later). A native key
 * the application sets in any ordinary source therefore wins over the wrapped key, and the wrapped key
 * wins over the framework default.
 * </p>
 *
 * {@snippet :
 * // Registered via META-INF/spring.factories — no application code needed.
 * // ultima-nexus.persistence.schema-mode=validate -> spring.jpa.hibernate.ddl-auto=validate
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class PersistenceRuntimeWrapperPostProcessor implements EnvironmentPostProcessor, Ordered {

    /** Name under which the translated {@link MapPropertySource} is registered. */
    public static final String PROPERTY_SOURCE_NAME = "ultimaNexusPersistenceRuntimeWrapper";

    /** The Hibernate schema-lifecycle property. */
    public static final String DDL_AUTO_PROPERTY = "spring.jpa.hibernate.ddl-auto";

    /** How far ahead of the lowest precedence the wrapper runs, so the framework defaults run after it. */
    private static final int ORDER_BEFORE_DEFAULTS = 100;

    @Override
    public void postProcessEnvironment(final ConfigurableEnvironment environment, final SpringApplication application) {

        final PersistenceRuntimeProperties properties = Binder.get(environment)
            .bind(PersistenceRuntimeProperties.PREFIX, PersistenceRuntimeProperties.class)
            .orElse(null);

        if (properties == null) {

            return;
        }

        final Map<String, Object> translated = new LinkedHashMap<>(3);

        if (properties.schemaMode() != null) {

            translated.put(DDL_AUTO_PROPERTY, properties.schemaMode().hibernateValue());
        }

        if (properties.openInView() != null) {

            translated.put(JpaRuntimeDefaultsPostProcessor.OPEN_IN_VIEW_PROPERTY, properties.openInView());
        }

        if (properties.batchFetchSize() != null) {

            translated.put(JpaRuntimeDefaultsPostProcessor.BATCH_FETCH_SIZE_PROPERTY, properties.batchFetchSize());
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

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

package dev.daymor.ultimanexus.jvm.configuration.spring.openapi;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Translates the documentation keys of {@link OpenApiDocsProperties} into the springdoc settings.
 *
 * <p>
 * The translated values go into a {@link MapPropertySource} added at the end of the environment, so a
 * springdoc key the application sets in any ordinary source wins over the wrapped key.
 * </p>
 *
 * {@snippet :
 * // Registered via META-INF/spring.factories — no application code needed.
 * // ultima-nexus.openapi.ui-enabled=false -> springdoc.swagger-ui.enabled=false
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class OpenApiDocsPostProcessor implements EnvironmentPostProcessor, Ordered {

    /** Name under which the translated {@link MapPropertySource} is registered. */
    public static final String PROPERTY_SOURCE_NAME = "ultimaNexusOpenApiDocsWrapper";

    /** The springdoc Swagger UI switch. */
    public static final String SWAGGER_UI_ENABLED_PROPERTY = "springdoc.swagger-ui.enabled";

    /** The springdoc specification-endpoint switch. */
    public static final String API_DOCS_ENABLED_PROPERTY = "springdoc.api-docs.enabled";

    /** The springdoc specification-endpoint path. */
    public static final String API_DOCS_PATH_PROPERTY = "springdoc.api-docs.path";

    /** How far ahead of the lowest precedence the wrapper runs, so the framework defaults run after it. */
    private static final int ORDER_BEFORE_DEFAULTS = 100;

    @Override
    public void postProcessEnvironment(final ConfigurableEnvironment environment, final SpringApplication application) {

        final OpenApiDocsProperties properties
            = Binder.get(environment).bind(OpenApiDocsProperties.PREFIX, OpenApiDocsProperties.class).orElse(null);

        if (properties == null) {

            return;
        }

        final Map<String, Object> translated = new LinkedHashMap<>(3);

        if (properties.uiEnabled() != null) {

            translated.put(SWAGGER_UI_ENABLED_PROPERTY, properties.uiEnabled());
        }

        if (properties.apiDocsEnabled() != null) {

            translated.put(API_DOCS_ENABLED_PROPERTY, properties.apiDocsEnabled());
        }

        if (properties.apiDocsPath() != null) {

            translated.put(API_DOCS_PATH_PROPERTY, properties.apiDocsPath());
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

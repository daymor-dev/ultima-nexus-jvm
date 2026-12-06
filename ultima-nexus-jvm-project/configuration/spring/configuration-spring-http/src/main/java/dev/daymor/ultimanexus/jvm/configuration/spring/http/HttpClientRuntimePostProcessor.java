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

package dev.daymor.ultimanexus.jvm.configuration.spring.http;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Translates the {@code ultima-nexus.http.*} keys of {@link HttpClientRuntimeProperties} into the Spring-native Spring
 * Boot HTTP client settings.
 *
 * <p>
 * The translated values go into a {@link MapPropertySource} added at the end of the environment, so a native key the
 * application sets in any ordinary source wins over the wrapped key.
 * </p>
 *
 * {@snippet :
 * // Registered via META-INF/spring.factories - no application code needed.
 * // ultima-nexus.http.connect-timeout=2s -> spring.http.clients.connect-timeout=PT2S
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class HttpClientRuntimePostProcessor implements EnvironmentPostProcessor, Ordered {

    /** Name under which the translated {@link MapPropertySource} is registered. */
    public static final String PROPERTY_SOURCE_NAME = "ultimaNexusHttpClientRuntimeWrapper";

    /** The connect timeout. */
    public static final String CONNECT_TIMEOUT_PROPERTY = "spring.http.clients.connect-timeout";

    /** The read timeout. */
    public static final String READ_TIMEOUT_PROPERTY = "spring.http.clients.read-timeout";

    /** The redirect policy. */
    public static final String REDIRECTS_PROPERTY = "spring.http.clients.redirects";

    /** The SSL bundle. */
    public static final String SSL_BUNDLE_PROPERTY = "spring.http.clients.ssl.bundle";

    /** The reactive connector. */
    public static final String REACTIVE_CONNECTOR_PROPERTY = "spring.http.clients.reactive.connector";

    /** How far ahead of the lowest precedence the wrapper runs, so the framework defaults run after it. */
    private static final int ORDER_BEFORE_DEFAULTS = 100;

    @Override
    public void postProcessEnvironment(final ConfigurableEnvironment environment, final SpringApplication application) {

        final HttpClientRuntimeProperties properties = Binder.get(environment)
            .bind(HttpClientRuntimeProperties.PREFIX, HttpClientRuntimeProperties.class)
            .orElse(null);

        if (properties == null) {

            return;
        }

        final Map<String, Object> translated = new LinkedHashMap<>(5);

        if (properties.connectTimeout() != null) {

            translated.put(CONNECT_TIMEOUT_PROPERTY, properties.connectTimeout().toString());
        }

        if (properties.readTimeout() != null) {

            translated.put(READ_TIMEOUT_PROPERTY, properties.readTimeout().toString());
        }

        if (properties.redirects() != null) {

            translated.put(REDIRECTS_PROPERTY, properties.redirects());
        }

        if (properties.sslBundle() != null) {

            translated.put(SSL_BUNDLE_PROPERTY, properties.sslBundle());
        }

        if (properties.reactiveConnector() != null) {

            translated.put(REACTIVE_CONNECTOR_PROPERTY, properties.reactiveConnector());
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

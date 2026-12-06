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

package dev.daymor.ultimanexus.jvm.application.contract.config;

import java.util.Optional;

/**
 * Outbound port reading a configuration value by key, wherever that
 * configuration ultimately comes from.
 *
 * <p>
 * The single seam between application code that needs a setting and whatever
 * supplies it — environment variables, a properties file, a Config Server, a
 * Kubernetes ConfigMap, or a platform's own configuration system. Code
 * depending on this port reads the same way in every one of those cases, so
 * moving an application from a local file to a central source changes
 * configuration, not code.
 * </p>
 *
 * <p>
 * A Spring Boot application's implementation delegates to Spring's own
 * {@code Environment}, which already resolves {@code spring.config.import}
 * sources; that is the right behaviour there and is why the framework does
 * not reimplement centralized configuration. This port exists so the
 * capability is not <em>only</em> available there: an application on any
 * other JVM stack gets the vendor-free sources in this package and the same
 * contract.
 * </p>
 *
 * <p>
 * Lookups return {@link Optional} rather than {@code null} because "absent"
 * is an ordinary, expected answer for configuration — most keys are unset
 * most of the time — and a caller that must distinguish absent from empty
 * would otherwise have to null-check every read.
 * </p>
 *
 * {@snippet :
 *
 * ConfigSourcePort config = ...;
 *
 * String url = config.get("ultima-nexus.http.services.billing.base-url").orElse("http://localhost:8080");
 * }
 *
 * @author Malcolm Rozé
 * @see    EnvironmentConfigSource
 * @see    PropertiesConfigSource
 * @since  0.9.0
 */
@FunctionalInterface
public interface ConfigSourcePort {

    /**
     * Returns the value configured for the key.
     *
     * @param  key the configuration key, never {@code null}.
     * @return     the configured value, or empty when the key is not set.
     */
    Optional<String> get(String key);

    /**
     * Returns the value configured for the key, or the given fallback when
     * it is not set.
     *
     * @param  key      the configuration key, never {@code null}.
     * @param  fallback the value to use when the key is not set.
     * @return          the configured value, or the fallback.
     */
    default String getOrDefault(final String key, final String fallback) {

        return get(key).orElse(fallback);
    }

    /**
     * Returns the value configured for the key, failing when it is not set.
     *
     * <p>
     * For a setting the application genuinely cannot run without: failing at
     * the read with the key named is far easier to diagnose than a silent
     * default that surfaces as wrong behaviour later.
     * </p>
     *
     * @param  key                           the configuration key, never
     *                                       {@code null}.
     * @return                               the configured value.
     * @throws MissingConfigurationException when the key is not set.
     */
    default String require(final String key) {

        return get(key).orElseThrow(() -> new MissingConfigurationException(key));
    }
}

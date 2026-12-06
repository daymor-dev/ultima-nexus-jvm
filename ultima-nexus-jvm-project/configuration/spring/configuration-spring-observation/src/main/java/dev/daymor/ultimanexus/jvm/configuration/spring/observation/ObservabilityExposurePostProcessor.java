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

package dev.daymor.ultimanexus.jvm.configuration.spring.observation;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Translates the exposure keys of {@link ObservabilityExposureProperties} into the Spring-native actuator
 * settings.
 *
 * <p>
 * The translated values go into a {@link MapPropertySource} added at the end of the environment, ahead of
 * framework defaults contributed later (such as the metrics starter's endpoint list). A native key the
 * application sets in any ordinary source therefore wins over the wrapped key, and the wrapped key wins
 * over a framework default.
 * </p>
 *
 * {@snippet :
 * // Registered via META-INF/spring.factories — no application code needed.
 * // ultima-nexus.observability.endpoints=health,info
 * // -> management.endpoints.web.exposure.include=health,info
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ObservabilityExposurePostProcessor implements EnvironmentPostProcessor, Ordered {

    /** Name under which the translated {@link MapPropertySource} is registered. */
    public static final String PROPERTY_SOURCE_NAME = "ultimaNexusObservabilityExposureWrapper";

    /** The actuator web-exposure list. */
    public static final String EXPOSURE_PROPERTY = "management.endpoints.web.exposure.include";

    /** The health endpoint's detail level. */
    public static final String SHOW_DETAILS_PROPERTY = "management.endpoint.health.show-details";

    /** The Kubernetes probes switch. */
    public static final String PROBES_PROPERTY = "management.endpoint.health.probes.enabled";

    /** Hibernate's statistics switch. */
    public static final String HIBERNATE_STATISTICS_PROPERTY = "spring.jpa.properties.hibernate.generate_statistics";

    /** How far ahead of the lowest precedence the wrapper runs, so the framework defaults run after it. */
    private static final int ORDER_BEFORE_DEFAULTS = 100;

    @Override
    public void postProcessEnvironment(final ConfigurableEnvironment environment, final SpringApplication application) {

        final ObservabilityExposureProperties properties = Binder.get(environment)
            .bind(ObservabilityExposureProperties.PREFIX, ObservabilityExposureProperties.class)
            .orElse(null);

        if (properties == null) {

            return;
        }

        final Map<String, Object> translated = new LinkedHashMap<>(4);

        if (!properties.endpoints().isEmpty()) {

            translated.put(EXPOSURE_PROPERTY, String.join(",", properties.endpoints()));
        }

        if (properties.healthDetails() != null) {

            translated.put(SHOW_DETAILS_PROPERTY, properties.healthDetails().actuatorValue());
        }

        if (properties.probes() != null) {

            translated.put(PROBES_PROPERTY, properties.probes());
        }

        if (properties.hibernateStatistics() != null) {

            translated.put(HIBERNATE_STATISTICS_PROPERTY, properties.hibernateStatistics());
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

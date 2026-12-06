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

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ObservabilityExposurePostProcessor}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ObservabilityExposurePostProcessorTest {

    /** The literal {@code ultima-nexus.observability.endpoints}. */
    private static final String KEY_ENDPOINTS = "ultima-nexus.observability.endpoints";

    /** The literal {@code health,info,cachestats}. */
    private static final String HEALTH_INFO_CACHESTATS = "health,info,cachestats";

    /** The literal {@code management.endpoints.web.exposure.include}. */
    private static final String EXPOSURE_KEY = "management.endpoints.web.exposure.include";

    /** The literal {@code health}. */
    private static final String HEALTH = "health";

    /** The literal {@code when-authorized}. */
    private static final String WHEN_AUTHORIZED = "when-authorized";

    /** The literal {@code true}. */
    private static final String TRUE = "true";

    /** The literal {@code &#42;}. */
    private static final String WILDCARD = "*";

    /** System under test. */
    private final ObservabilityExposurePostProcessor postProcessor = new ObservabilityExposurePostProcessor();

    private MockEnvironment environment(final Map<String, Object> properties) {

        final MockEnvironment environment = new MockEnvironment();
        environment.getPropertySources().addFirst(new MapPropertySource("application", properties));
        ConfigurationPropertySources.attach(environment);
        return environment;
    }

    @Test
    void shouldTranslateAnEndpointListIntoTheExposureInclude() {

        final MockEnvironment environment = environment(Map.of(KEY_ENDPOINTS, HEALTH_INFO_CACHESTATS));

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(EXPOSURE_KEY)).isEqualTo(HEALTH_INFO_CACHESTATS);
    }

    @Test
    void shouldTranslateAnIndexedEndpointList() {

        final MockEnvironment environment = environment(Map.of("ultima-nexus.observability.endpoints[0]", HEALTH,
            "ultima-nexus.observability.endpoints[1]", "prometheus"));

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(EXPOSURE_KEY)).isEqualTo("health,prometheus");
    }

    @Test
    void shouldTranslateHealthDetailsAndProbes() {

        final MockEnvironment environment = environment(Map.of("ultima-nexus.observability.health-details",
            WHEN_AUTHORIZED, "ultima-nexus.observability.probes", TRUE));

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty("management.endpoint.health.show-details")).isEqualTo(WHEN_AUTHORIZED);
        assertThat(environment.getProperty("management.endpoint.health.probes.enabled")).isEqualTo(TRUE);
    }

    @Test
    void shouldTranslateHibernateStatistics() {

        final MockEnvironment environment
            = environment(Map.of("ultima-nexus.observability.hibernate-statistics", TRUE));

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty("spring.jpa.properties.hibernate.generate_statistics")).isEqualTo(TRUE);
    }

    @Test
    void shouldYieldToTheNativeKeyWhenBothAreSet() {

        final MockEnvironment environment = environment(Map.of(KEY_ENDPOINTS, HEALTH, EXPOSURE_KEY, WILDCARD));

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(EXPOSURE_KEY)).isEqualTo(WILDCARD);
    }

    @Test
    void shouldIgnoreTheOtherObservabilityKeys() {

        final MockEnvironment environment = environment(
            Map.of("ultima-nexus.observability.enabled", TRUE, "ultima-nexus.observability.operations", "save"));

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getPropertySources().contains(ObservabilityExposurePostProcessor.PROPERTY_SOURCE_NAME))
            .isFalse();
    }
}

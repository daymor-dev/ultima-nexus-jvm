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

package dev.daymor.ultimanexus.jvm.starter.spring.metrics;

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link MetricsEnvironmentPostProcessor}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MetricsEnvironmentPostProcessorTest {

    /** Name used for the user-injected override {@link MapPropertySource} in tests. */
    private static final String USER_SOURCE = "userOverrides";

    /** Narrowed exposure the user sets to verify the default is not applied over it. */
    private static final String USER_EXPOSURE = "health";

    /** Subject under test — stateless, one instance per class is sufficient. */
    private final MetricsEnvironmentPostProcessor postProcessor = new MetricsEnvironmentPostProcessor();

    @Test
    void shouldExposePrometheusEndpointByDefault() {

        final MockEnvironment environment = new MockEnvironment();

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(MetricsEnvironmentPostProcessor.EXPOSURE_KEY))
            .isEqualTo(MetricsEnvironmentPostProcessor.EXPOSURE_DEFAULT);
    }

    @Test
    void shouldOptIntoExemplarsByDefault() {

        final MockEnvironment environment = new MockEnvironment();

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(MetricsEnvironmentPostProcessor.EXEMPLARS_KEY)).isEqualTo("true");
    }

    @Test
    void shouldLeaveExplicitUserExposureOverrideUntouched() {

        final MockEnvironment environment = new MockEnvironment();
        final Map<String, Object> overrides = new LinkedHashMap<>();
        overrides.put(MetricsEnvironmentPostProcessor.EXPOSURE_KEY, USER_EXPOSURE);
        environment.getPropertySources().addFirst(new MapPropertySource(USER_SOURCE, overrides));

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(MetricsEnvironmentPostProcessor.EXPOSURE_KEY)).isEqualTo(USER_EXPOSURE);
    }

    @Test
    void shouldInstallNamedPropertySource() {

        final MockEnvironment environment = new MockEnvironment();

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getPropertySources()).extracting("name")
            .contains(MetricsEnvironmentPostProcessor.PROPERTY_SOURCE_NAME);
    }

    @Test
    void shouldRunAtLowestPrecedenceSoUserPropertiesWin() {

        assertThat(postProcessor.getOrder()).isEqualTo(Ordered.LOWEST_PRECEDENCE);
    }
}

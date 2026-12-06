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

package dev.daymor.ultimanexus.jvm.starter.spring.discovery;

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ServiceDiscoveryEnvironmentPostProcessor}, covering
 * the fleet defaults it applies, that an explicit user value still wins, and
 * that it never imports a configuration source the application did not ask
 * for.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ServiceDiscoveryEnvironmentPostProcessorTest {

    /** Name used for the user-injected override {@link MapPropertySource} in tests. */
    private static final String USER_SOURCE = "userOverrides";

    /** The value a user sets to opt out of self-registration. */
    private static final String DISABLED = "false";

    /** The value each default is applied with. */
    private static final String ENABLED = "true";

    /** Subject under test — stateless, one instance per class is sufficient. */
    private final ServiceDiscoveryEnvironmentPostProcessor postProcessor
        = new ServiceDiscoveryEnvironmentPostProcessor();

    @Test
    void shouldRegisterTheApplicationWithTheRegistryByDefault() {

        final MockEnvironment environment = new MockEnvironment();

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(ServiceDiscoveryEnvironmentPostProcessor.AUTO_REGISTRATION_KEY))
            .isEqualTo(ENABLED);
    }

    @Test
    void shouldExposeHealthProbesByDefault() {

        final MockEnvironment environment = new MockEnvironment();

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(ServiceDiscoveryEnvironmentPostProcessor.HEALTH_PROBES_KEY))
            .isEqualTo(ENABLED);
    }

    @Test
    void shouldLeaveTheExplicitRegistrationOverrideUntouched() {

        final MockEnvironment environment = new MockEnvironment();
        final Map<String, Object> overrides = new LinkedHashMap<>();
        overrides.put(ServiceDiscoveryEnvironmentPostProcessor.AUTO_REGISTRATION_KEY, DISABLED);
        environment.getPropertySources().addFirst(new MapPropertySource(USER_SOURCE, overrides));

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(ServiceDiscoveryEnvironmentPostProcessor.AUTO_REGISTRATION_KEY))
            .isEqualTo(DISABLED);
    }

    @Test
    void shouldNotImportTheConfigurationSourceTheApplicationDidNotRequest() {

        final MockEnvironment environment = new MockEnvironment();

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty("spring.config.import")).isNull();
    }

    @Test
    void shouldInstallTheNamedPropertySource() {

        final MockEnvironment environment = new MockEnvironment();

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(
            environment.getPropertySources().contains(ServiceDiscoveryEnvironmentPostProcessor.PROPERTY_SOURCE_NAME))
            .isTrue();
    }

    @Test
    void shouldRunLastSoEveryStandardSourceOverridesTheDefaults() {

        assertThat(postProcessor.getOrder()).isEqualTo(Ordered.LOWEST_PRECEDENCE);
    }
}

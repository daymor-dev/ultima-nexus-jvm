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

package dev.daymor.ultimanexus.jvm.configuration.spring.runtime;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link RuntimeDefaultsPostProcessor}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RuntimeDefaultsPostProcessorTest {

    /** Property source name for a user-provided override. */
    private static final String USER_PROPERTY_SOURCE = "userDefined";

    /** The SSL bundle property that makes the embedded server terminate TLS. */
    private static final String SSL_BUNDLE_PROPERTY = "server.ssl.bundle";

    /** A configured SSL bundle name. */
    private static final String BUNDLE = "web-server";

    /** System under test. */
    private final RuntimeDefaultsPostProcessor postProcessor = new RuntimeDefaultsPostProcessor();

    @Test
    void shouldEnableVirtualThreadsAndLeaveCleartextServerOnHttp11ByDefault() {

        final MockEnvironment environment = new MockEnvironment();

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getPropertySources().contains(RuntimeDefaultsPostProcessor.PROPERTY_SOURCE_NAME))
            .isTrue();
        assertThat(environment.getProperty(RuntimeDefaultsPostProcessor.VIRTUAL_THREADS_PROPERTY, Boolean.class))
            .isTrue();
        assertThat(environment.containsProperty(RuntimeDefaultsPostProcessor.HTTP2_PROPERTY))
            .as("a cleartext server must not advertise the deprecated h2c upgrade")
            .isFalse();
    }

    @Test
    void shouldEnableHttp2WhenTheServerTerminatesTls() {

        final MockEnvironment environment = new MockEnvironment().withProperty(SSL_BUNDLE_PROPERTY, BUNDLE);

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(RuntimeDefaultsPostProcessor.HTTP2_PROPERTY, Boolean.class)).isTrue();
    }

    @Test
    void shouldLeaveHttp2OffWhenConfiguredTlsIsSwitchedOff() {

        final MockEnvironment environment = new MockEnvironment().withProperty(SSL_BUNDLE_PROPERTY, BUNDLE)
            .withProperty("server.ssl.enabled", "false");

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.containsProperty(RuntimeDefaultsPostProcessor.HTTP2_PROPERTY)).isFalse();
    }

    @Test
    void shouldYieldToUserProvidedProperty() {

        final MockEnvironment environment = new MockEnvironment();
        final MapPropertySource userSource = new MapPropertySource(USER_PROPERTY_SOURCE,
            Map.of(RuntimeDefaultsPostProcessor.VIRTUAL_THREADS_PROPERTY, Boolean.FALSE));
        environment.getPropertySources().addFirst(userSource);

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(RuntimeDefaultsPostProcessor.VIRTUAL_THREADS_PROPERTY, Boolean.class))
            .as("User-set value must win over the defaults PropertySource")
            .isFalse();
    }

    @Test
    void shouldRegisterAtLowestPrecedence() {

        final MockEnvironment environment = new MockEnvironment();
        final int initialSize = environment.getPropertySources().size();

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getPropertySources().size()).isEqualTo(initialSize + 1);
        assertThat(environment.getPropertySources()
            .precedenceOf(environment.getPropertySources().get(RuntimeDefaultsPostProcessor.PROPERTY_SOURCE_NAME)))
            .isEqualTo(initialSize);
    }
}

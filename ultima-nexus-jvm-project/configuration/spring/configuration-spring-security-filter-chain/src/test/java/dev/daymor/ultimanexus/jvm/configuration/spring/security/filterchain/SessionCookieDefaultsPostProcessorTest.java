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

package dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link SessionCookieDefaultsPostProcessor}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SessionCookieDefaultsPostProcessorTest {

    /** The value shipped by default. */
    private static final String LAX = "lax";

    /** A value an application chooses in place of the default. */
    private static final String STRICT = "strict";

    /** The post-processor under test. */
    private final SessionCookieDefaultsPostProcessor postProcessor = new SessionCookieDefaultsPostProcessor();

    @Test
    void shouldMarkServletSessionCookieLaxByDefault() {

        final MockEnvironment environment = new MockEnvironment();

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(SessionCookieDefaultsPostProcessor.SERVLET_SAME_SITE_PROPERTY))
            .isEqualTo(LAX);
    }

    @Test
    void shouldMarkReactiveSessionCookieLaxByDefault() {

        final MockEnvironment environment = new MockEnvironment();

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(SessionCookieDefaultsPostProcessor.REACTIVE_SAME_SITE_PROPERTY))
            .isEqualTo(LAX);
    }

    @Test
    void shouldYieldToApplicationValue() {

        final MockEnvironment environment = new MockEnvironment();
        environment.getPropertySources()
            .addFirst(new MapPropertySource("application",
                Map.of(SessionCookieDefaultsPostProcessor.SERVLET_SAME_SITE_PROPERTY, STRICT)));

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(SessionCookieDefaultsPostProcessor.SERVLET_SAME_SITE_PROPERTY))
            .isEqualTo(STRICT);
    }
}

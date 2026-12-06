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

package dev.daymor.ultimanexus.jvm.starter.spring.jsonlogging;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Spliterator;
import java.util.Spliterators;
import java.util.stream.StreamSupport;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.PropertySource;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link JsonLoggingEnvironmentPostProcessor}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JsonLoggingEnvironmentPostProcessorTest {

    /** Name used for the user-injected override {@link MapPropertySource} in tests. */
    private static final String USER_SOURCE = "userOverrides";

    /** Logstash format literal, kept in one place to avoid duplicate-literal lint. */
    private static final String LOGSTASH = "logstash";

    /** GELF format literal, kept in one place to avoid duplicate-literal lint. */
    private static final String GELF = "gelf";

    /** Subject under test — a fresh instance per test class is sufficient (stateless). */
    private final JsonLoggingEnvironmentPostProcessor postProcessor = new JsonLoggingEnvironmentPostProcessor();

    @Test
    void shouldInstallEcsDefaultsForBothConsoleAndFileWhenUserSetsNothing() {

        final MockEnvironment environment = new MockEnvironment();

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(JsonLoggingEnvironmentPostProcessor.CONSOLE_KEY))
            .isEqualTo(JsonLoggingEnvironmentPostProcessor.DEFAULT_FORMAT);
        assertThat(environment.getProperty(JsonLoggingEnvironmentPostProcessor.FILE_KEY))
            .isEqualTo(JsonLoggingEnvironmentPostProcessor.DEFAULT_FORMAT);
        assertThat(environment.getPropertySources()).extracting("name")
            .contains(JsonLoggingEnvironmentPostProcessor.PROPERTY_SOURCE_NAME);
    }

    @Test
    void shouldResolveConsoleFormatFromUltimaNexusFormatProperty() {

        final MockEnvironment environment = new MockEnvironment();
        environment.setProperty(JsonLoggingEnvironmentPostProcessor.CONSOLE_FORMAT_PROPERTY, LOGSTASH);

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(JsonLoggingEnvironmentPostProcessor.CONSOLE_KEY)).isEqualTo(LOGSTASH);
        assertThat(environment.getProperty(JsonLoggingEnvironmentPostProcessor.FILE_KEY)).isEqualTo(LOGSTASH);
    }

    @Test
    void shouldOmitFileDefaultWhenFileFormatOptedOut() {

        final MockEnvironment environment = new MockEnvironment();
        environment.setProperty(JsonLoggingEnvironmentPostProcessor.FILE_FORMAT_PROPERTY,
            JsonLoggingEnvironmentPostProcessor.OFF_SENTINEL);

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(JsonLoggingEnvironmentPostProcessor.CONSOLE_KEY))
            .isEqualTo(JsonLoggingEnvironmentPostProcessor.DEFAULT_FORMAT);
        assertThat(environment.getProperty(JsonLoggingEnvironmentPostProcessor.FILE_KEY)).isNull();
    }

    @Test
    void shouldLeaveExplicitUserOverrideUntouched() {

        final MockEnvironment environment = new MockEnvironment();
        final Map<String, Object> overrides = new LinkedHashMap<>();
        overrides.put(JsonLoggingEnvironmentPostProcessor.CONSOLE_KEY, GELF);
        environment.getPropertySources().addFirst(new MapPropertySource(USER_SOURCE, overrides));

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(JsonLoggingEnvironmentPostProcessor.CONSOLE_KEY)).isEqualTo(GELF);
    }

    @Test
    void shouldAcceptOffSentinelCaseInsensitively() {

        final MockEnvironment environment = new MockEnvironment();
        environment.setProperty(JsonLoggingEnvironmentPostProcessor.FILE_FORMAT_PROPERTY, "OFF");

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(JsonLoggingEnvironmentPostProcessor.FILE_KEY)).isNull();
    }

    @Test
    void shouldNotOverwriteExistingPropertySourceOnRepeatedRuns() {

        final MockEnvironment environment = new MockEnvironment();

        postProcessor.postProcessEnvironment(environment, new SpringApplication());
        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        final Spliterator<PropertySource<?>> spliterator
            = Spliterators.spliteratorUnknownSize(environment.getPropertySources().iterator(), Spliterator.ORDERED);
        final long count = StreamSupport.stream(spliterator, false)
            .filter(source -> JsonLoggingEnvironmentPostProcessor.PROPERTY_SOURCE_NAME.equals(source.getName()))
            .count();
        assertThat(count).isEqualTo(1L);
    }

    @Test
    void shouldRunAtLowestPrecedenceSoUserPropertiesWin() {

        assertThat(postProcessor.getOrder()).isEqualTo(Ordered.LOWEST_PRECEDENCE);
    }
}

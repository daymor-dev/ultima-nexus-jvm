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

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link OpenApiDocsPostProcessor}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OpenApiDocsPostProcessorTest {

    /** The literal {@code false}. */
    private static final String FALSE = "false";

    /** The literal {@code true}. */
    private static final String TRUE = "true";

    /** The literal {@code ultima-nexus.openapi.api-docs-path}. */
    private static final String KEY_API_DOCS_PATH = "ultima-nexus.openapi.api-docs-path";

    /** The literal {@code /openapi}. */
    private static final String OPENAPI = "/openapi";

    /** The literal {@code springdoc.api-docs.path}. */
    private static final String SPRINGDOC_API_DOCS_PATH = "springdoc.api-docs.path";

    /** The literal {@code /spec}. */
    private static final String SPEC = "/spec";

    /** System under test. */
    private final OpenApiDocsPostProcessor postProcessor = new OpenApiDocsPostProcessor();

    private MockEnvironment environment(final Map<String, Object> properties) {

        final MockEnvironment environment = new MockEnvironment();
        environment.getPropertySources().addFirst(new MapPropertySource("application", properties));
        ConfigurationPropertySources.attach(environment);
        return environment;
    }

    @Test
    void shouldTranslateTheDocumentationKeysIntoSpringdoc() {

        final MockEnvironment environment = environment(Map.of("ultima-nexus.openapi.ui-enabled", FALSE,
            "ultima-nexus.openapi.api-docs-enabled", TRUE, KEY_API_DOCS_PATH, OPENAPI));

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty("springdoc.swagger-ui.enabled")).isEqualTo(FALSE);
        assertThat(environment.getProperty("springdoc.api-docs.enabled")).isEqualTo(TRUE);
        assertThat(environment.getProperty(SPRINGDOC_API_DOCS_PATH)).isEqualTo(OPENAPI);
    }

    @Test
    void shouldYieldToTheSpringdocKeyWhenBothAreSet() {

        final MockEnvironment environment
            = environment(Map.of(KEY_API_DOCS_PATH, OPENAPI, SPRINGDOC_API_DOCS_PATH, SPEC));

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(SPRINGDOC_API_DOCS_PATH)).isEqualTo(SPEC);
    }

    @Test
    void shouldIgnoreTheInfoKeysOfTheSpecification() {

        final MockEnvironment environment = environment(Map.of("ultima-nexus.openapi.info.title", "Orders"));

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getPropertySources().contains(OpenApiDocsPostProcessor.PROPERTY_SOURCE_NAME)).isFalse();
    }
}

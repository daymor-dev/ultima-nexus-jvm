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

import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.ConfigurableEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Boots a tiny Spring Boot context to confirm Spring Boot 4 actually
 * discovers and runs {@link JsonLoggingEnvironmentPostProcessor} from
 * the {@code META-INF/spring.factories} registration shipped in the
 * starter jar.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JsonLoggingStarterIntegrationTest {

    @Test
    void shouldRegisterPostProcessorViaSpringFactoriesAndPopulateStructuredFormatProperty() {

        try (ConfigurableApplicationContext context
            = new SpringApplicationBuilder(NoopConfig.class).web(WebApplicationType.NONE).run()) {

            final ConfigurableEnvironment env = context.getEnvironment();
            assertThat(env.getProperty(JsonLoggingEnvironmentPostProcessor.CONSOLE_KEY))
                .as("Spring Boot should have picked up the EnvironmentPostProcessor and "
                    + "resolved logging.structured.format.console to the default ECS value.")
                .isEqualTo(JsonLoggingEnvironmentPostProcessor.DEFAULT_FORMAT);
            assertThat(env.getProperty(JsonLoggingEnvironmentPostProcessor.FILE_KEY))
                .isEqualTo(JsonLoggingEnvironmentPostProcessor.DEFAULT_FORMAT);
        }
    }

    @Test
    void shouldHonourExplicitUserOverrideAtCommandLine() {

        try (ConfigurableApplicationContext context
            = new SpringApplicationBuilder(NoopConfig.class).web(WebApplicationType.NONE)
                .run("--logging.structured.format.console=gelf")) {

            assertThat(context.getEnvironment().getProperty(JsonLoggingEnvironmentPostProcessor.CONSOLE_KEY))
                .as("Command-line argument must outrank the starter's LOWEST_PRECEDENCE default.")
                .isEqualTo("gelf");
        }
    }

    /** Empty bootstrap class — only the Spring Boot env-post-processor pipeline matters here. */
    @Configuration
    static class NoopConfig {

        // empty bootstrap
    }
}

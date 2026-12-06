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

package dev.daymor.ultimanexus.jvm.configuration.spring.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Starts a real {@link org.springframework.boot.SpringApplication}, so Spring Boot injects the real
 * {@link org.springframework.boot.logging.DeferredLogFactory} and replays the deferred log through the configured
 * logging system.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(OutputCaptureExtension.class)
class SecurityEnabledAliasWarningTest {

    /** The expected line. */
    private static final String WARNING = "Property 'ultima-nexus.security.enabled' is deprecated and will be "
        + "removed; use 'ultima-nexus.security.filter-chain.mode' instead.";

    private static void run(final String... properties) {

        try (ConfigurableApplicationContext context
            = new SpringApplicationBuilder(Empty.class).web(WebApplicationType.NONE)
                .properties("spring.main.banner-mode=off")
                .properties(properties)
                .run()) {

            assertThat(context.isActive()).isTrue();
        }
    }

    @Test
    void shouldLogTheWarningExactlyOnceWithTheRealDeferredLog(final CapturedOutput output) {

        run("ultima-nexus.security.enabled=false");

        assertThat(output.getOut()).containsOnlyOnce(WARNING);
        assertThat(output.getOut()).containsPattern("WARN.*SecurityEnabledAliasPostProcessor");
    }

    @Test
    void shouldLogNothingWhenTheAliasIsUnset(final CapturedOutput output) {

        run();

        assertThat(output.getOut()).doesNotContain("is deprecated");
    }

    /** Empty configuration. */
    @Configuration(proxyBeanMethods = false)
    static class Empty {}
}

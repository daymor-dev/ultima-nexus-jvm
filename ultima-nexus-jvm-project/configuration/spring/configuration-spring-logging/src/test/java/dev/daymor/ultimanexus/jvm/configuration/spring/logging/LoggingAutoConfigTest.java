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

package dev.daymor.ultimanexus.jvm.configuration.spring.logging;

import io.micrometer.observation.ObservationRegistry;
import io.micrometer.observation.tck.TestObservationRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.logging.LoggingContext;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.logging.LoggingObservationHandler;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.logging.MdcCorrelationIdFilter;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.logging.MdcLoggingContext;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link LoggingAutoConfig}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class LoggingAutoConfigTest {

    /** Non-web runner used to verify the SPI beans land in a plain Java application. */
    private final ApplicationContextRunner nonWeb
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(LoggingAutoConfig.class));

    /** Servlet runner used to verify the correlation-id filter is registered only on the web stack. */
    private final WebApplicationContextRunner web
        = new WebApplicationContextRunner().withConfiguration(AutoConfigurations.of(LoggingAutoConfig.class));

    @Test
    void shouldRegisterDefaultLoggingContextEvenWithoutObservationRegistry() {

        nonWeb.run(context -> {

            assertThat(context).hasSingleBean(LoggingContext.class);
            assertThat(context.getBean(LoggingContext.class)).isInstanceOf(MdcLoggingContext.class);
            assertThat(context).doesNotHaveBean(LoggingObservationHandler.class);
        });
    }

    @Test
    void shouldRegisterLoggingObservationHandlerWhenObservationRegistryIsPresent() {

        nonWeb.withUserConfiguration(ObservationRegistryConfig.class).run(context -> {

            assertThat(context).hasSingleBean(LoggingObservationHandler.class);
        });
    }

    @Test
    void shouldRegisterMdcCorrelationIdFilterInServletApplication() {

        web.run(context -> assertThat(context).hasSingleBean(MdcCorrelationIdFilter.class));
    }

    @Test
    void shouldNotRegisterMdcCorrelationIdFilterInNonWebApplication() {

        nonWeb.run(context -> assertThat(context).doesNotHaveBean(MdcCorrelationIdFilter.class));
    }

    @Test
    void shouldBackOffWhenPropertyDisabled() {

        nonWeb.withPropertyValues("ultima-nexus.logging.enabled=false")
            .run(context -> assertThat(context).doesNotHaveBean(LoggingAutoConfig.class));
    }

    @Configuration(proxyBeanMethods = false)
    static class ObservationRegistryConfig {

        @Bean
        ObservationRegistry observationRegistry() {

            return TestObservationRegistry.create();
        }
    }
}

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

package dev.daymor.ultimanexus.jvm.configuration.spring.webflux.exception;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.CallBlockingAdvice;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ErrorResponseProperties;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ProblemTypeResolver;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ValidationProblemDetailFactory;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.exception.ReactiveControllerExceptionHandler;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Context-runner tests for {@link ReactiveErrorResponseAutoConfig}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveErrorResponseAutoConfigTest {

    /** The handler-bean assertion label reused across cases. */
    private static final String HANDLER_BEAN = "reactive exception handler bean";

    /** Runner over the auto-configuration. */
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(ReactiveErrorResponseAutoConfig.class));

    @Test
    void shouldRegisterReactiveHandlerWhenWebFluxPresent() {

        runner.run(
            context -> assertThat(context).as(HANDLER_BEAN).hasSingleBean(ReactiveControllerExceptionHandler.class));
    }

    @Test
    void shouldRegisterTheCallBlockingAdvice() {

        runner.run(context -> assertThat(context).hasSingleBean(CallBlockingAdvice.class));
    }

    @Test
    void shouldBackOffWhenApplicationSuppliesItsOwnHandler() {

        runner.withUserConfiguration(CustomHandlerConfig.class)
            .run(context -> assertThat(context.getBean(ReactiveControllerExceptionHandler.class))
                .as("application handler wins")
                .isInstanceOf(CustomReactiveHandler.class));
    }

    @Configuration(proxyBeanMethods = false)
    static class CustomHandlerConfig {

        @Bean
        ReactiveControllerExceptionHandler customReactiveHandler() {

            return new CustomReactiveHandler();
        }
    }

    private static final class CustomReactiveHandler extends ReactiveControllerExceptionHandler {

        CustomReactiveHandler() {

            super(new ValidationProblemDetailFactory(new ProblemTypeResolver(ErrorResponseProperties.DEFAULTS)));
        }
    }
}

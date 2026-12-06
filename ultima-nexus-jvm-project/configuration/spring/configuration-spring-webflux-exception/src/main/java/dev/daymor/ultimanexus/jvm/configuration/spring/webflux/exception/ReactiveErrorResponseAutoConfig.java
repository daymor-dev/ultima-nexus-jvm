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

import java.time.Clock;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.AiRefusalAdvice;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.CallBlockingAdvice;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ErrorResponseConfigurationProperties;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ProblemTypeResolver;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ValidationProblemDetailFactory;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.exception.ReactiveControllerExceptionHandler;

/**
 * Spring Boot auto-configuration that registers the reactive global exception
 * handler on the WebFlux stack.
 *
 * <p>
 * The reactive peer of the blocking exception auto-configuration. It is gated
 * on the reactive {@code DispatcherHandler} so it activates only on a WebFlux
 * application (never alongside the Servlet MVC handler), and backs off when an
 * application supplies its own {@link ReactiveControllerExceptionHandler}.
 * </p>
 *
 * {@snippet :
 * @Configuration
 * @Import(ReactiveErrorResponseAutoConfig.class)
 * public class MyReactiveWebConfig {
 *
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@AutoConfiguration
@EnableConfigurationProperties(ErrorResponseConfigurationProperties.class)
@ConditionalOnClass(name = "org.springframework.web.reactive.DispatcherHandler")
public class ReactiveErrorResponseAutoConfig {

    /**
     * The {@code type}-URI resolver, backed by the same
     * {@code ultima-nexus.errors.*} properties the servlet stack binds.
     * Backs off when an application supplies its own resolver bean.
     *
     * @param  properties the bound configuration properties.
     * @return            the default resolver.
     */
    @Bean
    @ConditionalOnMissingBean
    public ProblemTypeResolver problemTypeResolver(final ErrorResponseConfigurationProperties properties) {

        return new ProblemTypeResolver(properties.toInfrastructureProperties());
    }

    /**
     * The factory rendering the field-level body a rejected request answers
     * with. Backs off when an application supplies its own factory bean.
     *
     * @param  resolver the type-URI resolver.
     * @return          the default factory.
     */
    @Bean
    @ConditionalOnMissingBean
    public ValidationProblemDetailFactory validationProblemDetailFactory(final ProblemTypeResolver resolver) {

        return new ValidationProblemDetailFactory(resolver);
    }

    /**
     * The framework's reactive global exception handler. Backs off when an
     * application supplies its own handler bean.
     *
     * @param  factory the validation-problem factory the advice renders
     *                 rejected fields with.
     * @return         the reactive exception handler.
     */
    @Bean
    @ConditionalOnMissingBean
    public ReactiveControllerExceptionHandler reactiveControllerExceptionHandler(
        final ValidationProblemDetailFactory factory) {

        return new ReactiveControllerExceptionHandler(factory);
    }

    /**
     * Registers the advice answering a refused AI call with {@code 503}.
     *
     * @return the advice.
     */
    @Bean
    @ConditionalOnMissingBean
    public AiRefusalAdvice aiRefusalAdvice() {

        return new AiRefusalAdvice(Clock.systemUTC());
    }

    /**
     * Registers the advice answering an exceeded call-time bound with {@code 504}.
     *
     * @return the advice.
     */
    @Bean
    @ConditionalOnMissingBean
    public CallBlockingAdvice callBlockingAdvice() {

        return new CallBlockingAdvice();
    }
}

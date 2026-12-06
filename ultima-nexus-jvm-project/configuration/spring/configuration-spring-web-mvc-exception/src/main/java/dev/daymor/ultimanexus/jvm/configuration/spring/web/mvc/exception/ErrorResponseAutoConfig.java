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

package dev.daymor.ultimanexus.jvm.configuration.spring.web.mvc.exception;

import java.time.Clock;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.AiRefusalAdvice;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.CallBlockingAdvice;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ErrorResponseConfigurationProperties;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ProblemTypeResolver;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ValidationProblemDetailFactory;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.exception.ControllerExceptionHandler;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.exception.JpaOptimisticLockAdvice;

/**
 * Spring Boot auto-configuration that wires the RFC 9457
 * problem-detail collaborators into the Spring application
 * context.
 *
 * <p>
 * Registers a {@link ProblemTypeResolver} backed by the bound
 * {@link ErrorResponseConfigurationProperties}, a
 * {@link ValidationProblemDetailFactory} that consumes that
 * resolver, and the global {@link ControllerExceptionHandler}
 * itself with the factory wired in via constructor injection.
 * Each bean is gated with {@link ConditionalOnMissingBean} so
 * applications can override any element of the stack.
 * </p>
 *
 * {@snippet :
 * @Configuration
 * @Import(ErrorResponseAutoConfig.class)
 * public class MyWebConfig {
 *
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ErrorResponseConfigurationProperties
 * @since  0.9.0
 */
@AutoConfiguration
@EnableConfigurationProperties(ErrorResponseConfigurationProperties.class)
@ConditionalOnClass(ControllerExceptionHandler.class)
public class ErrorResponseAutoConfig {

    /**
     * Default {@link ProblemTypeResolver} backed by the bound
     * properties. Backs off when an application supplies its own
     * resolver bean.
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
     * Default {@link ValidationProblemDetailFactory} that consumes
     * the {@link ProblemTypeResolver}. Backs off when an
     * application supplies its own factory bean.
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
     * The framework's global
     * {@link ControllerExceptionHandler}. Registering it here
     * makes the auto-config the single import point for adopters
     * — both production wiring
     * ({@code @SpringBootApplication}-side full auto-config) and
     * test slices
     * ({@code @WebMvcTest} + {@code @Import(ErrorResponseAutoConfig.class)})
     * pick it up the same way. Backs off when an adopter supplies
     * a subclass or replacement.
     *
     * <p>
     * Gated on {@code jakarta.servlet.ServletException} so the
     * bean is only registered when the Servlet API is on the
     * classpath — the parent {@code ResponseEntityExceptionHandler}
     * requires it at instantiation time.
     * </p>
     *
     * @param  factory the validation-problem factory.
     * @return         the global handler.
     */
    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnClass(name = "jakarta.servlet.ServletException")
    public ControllerExceptionHandler controllerExceptionHandler(final ValidationProblemDetailFactory factory) {

        return new ControllerExceptionHandler(factory);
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

    /**
     * Registers the 409 advice for JPA optimistic-lock failures, only when JPA is on the classpath.
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = "jakarta.persistence.OptimisticLockException")
    static class JpaOptimisticLockConfiguration {

        /**
         * The advice answering an optimistic-lock failure with {@code 409}.
         *
         * @return the advice.
         */
        @Bean
        @ConditionalOnMissingBean
        JpaOptimisticLockAdvice jpaOptimisticLockAdvice() {

            return new JpaOptimisticLockAdvice();
        }
    }
}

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
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import dev.daymor.ultimanexus.jvm.application.contract.logging.LoggingContext;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.logging.LoggingObservationHandler;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.logging.MdcCorrelationIdFilter;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.logging.MdcLoggingContext;

/**
 * Spring Boot auto-configuration that wires the framework's
 * {@link LoggingObservationHandler}, the MDC-backed
 * {@link LoggingContext}, and the per-request
 * {@link MdcCorrelationIdFilter} so every observation the framework
 * (or Spring Boot's built-in {@code http.server.requests}
 * instrumentation) opens produces a structured SLF4J entry / exit /
 * error record on a per-class logger, with the request id propagated
 * through MDC.
 *
 * <p>
 * Activation is conditional on the {@link LoggingObservationHandler}
 * being on the classpath and the runtime toggle
 * {@code ultima-nexus.logging.enabled} left at its default or set to
 * {@code true}. The remaining {@link LoggingProperties} drive the
 * application-wide defaults the handler applies when an observation
 * carries no per-entity {@code @Logged}-derived tags — see
 * {@link LoggingProperties} for the full property surface.
 * </p>
 *
 * <p>
 * The handler is registered as an {@code ObservationHandler} bean and
 * is additionally attached to any {@link ObservationRegistry}
 * available in the context as a fallback when the application is not
 * using Spring Boot's actuator-driven observation bean collection.
 * </p>
 *
 * {@snippet :
 * # application.properties (showing every default)
 * # ultima-nexus.logging.enabled = true
 * # ultima-nexus.logging.level = DEBUG
 * # ultima-nexus.logging.arguments = false
 * # ultima-nexus.logging.entry = true
 * # ultima-nexus.logging.exit = true
 * # logging.structured.format.console = ecs   (optional — Spring Boot 3.4+ structured-logging encoder)
 * }
 *
 * @author Malcolm Rozé
 * @see    LoggingProperties
 * @see    LoggingObservationHandler
 * @see    LoggingContext
 * @see    MdcCorrelationIdFilter
 * @since  0.9.0
 */
@AutoConfiguration(afterName = "dev.daymor.ultimanexus.jvm.configuration.spring.observation.ObservationAutoConfig")
@ConditionalOnClass(LoggingObservationHandler.class)
@ConditionalOnProperty(prefix = "ultima-nexus.logging", name = "enabled", matchIfMissing = true)
@EnableConfigurationProperties(LoggingProperties.class)
public class LoggingAutoConfig {

    /**
     * Registers the {@link LoggingContext} bean used by the
     * correlation-id filter and by application code that needs to
     * bind a per-call key (an order id, a workflow stage).
     *
     * @return the MDC-backed logging context.
     */
    @Bean
    @ConditionalOnMissingBean
    public LoggingContext ultimaNexusLoggingContext() {

        return new MdcLoggingContext();
    }

    /**
     * Registers the {@link LoggingObservationHandler} as a Spring
     * bean. Spring Boot's {@code ObservationAutoConfiguration}
     * collects every {@code ObservationHandler} bean on the context
     * and attaches it to the application's {@link ObservationRegistry}
     * via an {@code ObservationRegistryPostProcessor}, so manual
     * attachment in this bean method is unnecessary — and harmful,
     * because resolving the {@code ObservationRegistry} as a parameter
     * creates a circular dependency when actuator's
     * {@code WebMvcObservationAutoConfiguration} is on the classpath
     * (the post-processor sees a handler in creation and back-loops
     * the registry's creation through it).
     *
     * @param  properties the framework's logging properties driving
     *                    the fallback policy for observations without
     *                    {@code @Logged}.
     * @return            the framework logging handler.
     */
    @Bean
    @ConditionalOnBean(ObservationRegistry.class)
    @ConditionalOnMissingBean
    public LoggingObservationHandler ultimaNexusLoggingObservationHandler(final LoggingProperties properties) {

        return new LoggingObservationHandler(properties.entry(), properties.exit(), properties.arguments(),
            properties.level());
    }

    /**
     * Registers the once-per-request correlation-id filter only in a
     * servlet web application.
     *
     * @param  loggingContext the logging context the filter binds the
     *                        request id onto.
     * @return                the configured filter.
     */
    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    @ConditionalOnMissingBean
    public MdcCorrelationIdFilter ultimaNexusMdcCorrelationIdFilter(final LoggingContext loggingContext) {

        return new MdcCorrelationIdFilter(loggingContext);
    }
}

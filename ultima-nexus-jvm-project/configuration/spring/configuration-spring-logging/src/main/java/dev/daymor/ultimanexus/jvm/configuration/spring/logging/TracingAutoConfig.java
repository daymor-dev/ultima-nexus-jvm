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

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import dev.daymor.ultimanexus.jvm.application.contract.logging.LoggingContext;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.logging.MdcUserContextFilter;

/**
 * Spring Boot auto-configuration that completes the framework's
 * request-tracing correlation by binding the authenticated principal
 * onto MDC.
 *
 * <p>
 * Distributed-trace identifiers ({@code traceId} / {@code spanId}) are
 * already placed into MDC by Micrometer Tracing and Spring Boot when a
 * tracer and bridge are on the classpath, so the framework adds no
 * trace bridge of its own. The single field the platform does not
 * supply is the acting user; this configuration registers the
 * {@link MdcUserContextFilter} so every log record emitted during an
 * authenticated request carries the ECS {@code user.name} field.
 * </p>
 *
 * <p>
 * Activation is conditional on running in a servlet web application,
 * a {@link SecurityContextAccessor} bean being present (so the filter
 * has a vendor-neutral source for the principal), a {@link LoggingContext}
 * being available, and the runtime toggles
 * {@code ultima-nexus.tracing.enabled} and
 * {@code ultima-nexus.tracing.include-user} left at their defaults or
 * set to {@code true}. An application without the security
 * auto-configuration simply never registers the filter.
 * </p>
 *
 * {@snippet :
 * # application.properties (showing every default)
 * # ultima-nexus.tracing.enabled = true
 * # ultima-nexus.tracing.include-user = true
 * # logging.pattern.correlation = "[${spring.application.name:},%X{traceId:-},%X{spanId:-}] "   (optional)
 * }
 *
 * @author Malcolm Rozé
 * @see    TracingProperties
 * @see    MdcUserContextFilter
 * @see    SecurityContextAccessor
 * @since  0.9.0
 */
@AutoConfiguration(afterName = "dev.daymor.ultimanexus.jvm.configuration.spring.logging.LoggingAutoConfig")
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnProperty(prefix = "ultima-nexus.tracing", name = "enabled", matchIfMissing = true)
@EnableConfigurationProperties(TracingProperties.class)
public class TracingAutoConfig {

    /**
     * Registers the once-per-request filter that binds the
     * authenticated principal name onto MDC, only when a security
     * context accessor is available and user inclusion is enabled.
     *
     * @param  loggingContext          the logging context the filter
     *                                 binds the user name onto.
     * @param  securityContextAccessor the accessor resolving the
     *                                 current principal.
     * @return                         the configured filter.
     */
    @Bean
    @ConditionalOnBean(SecurityContextAccessor.class)
    @ConditionalOnProperty(prefix = "ultima-nexus.tracing", name = "include-user", matchIfMissing = true)
    @ConditionalOnMissingBean
    public MdcUserContextFilter ultimaNexusMdcUserContextFilter(
        final LoggingContext loggingContext, final SecurityContextAccessor securityContextAccessor) {

        return new MdcUserContextFilter(loggingContext, securityContextAccessor);
    }
}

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

import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.logging.LoggingContext;
import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.logging.MdcLoggingContext;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.logging.MdcUserContextFilter;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link TracingAutoConfig}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class TracingAutoConfigTest {

    /** Servlet runner with the tracing auto-config and a logging context available. */
    private final WebApplicationContextRunner web
        = new WebApplicationContextRunner().withConfiguration(AutoConfigurations.of(TracingAutoConfig.class))
            .withBean(LoggingContext.class, MdcLoggingContext::new);

    @Test
    void shouldRegisterUserFilterWhenSecurityAccessorPresent() {

        web.withUserConfiguration(AccessorConfig.class)
            .run(context -> assertThat(context).hasSingleBean(MdcUserContextFilter.class));
    }

    @Test
    void shouldNotRegisterUserFilterWhenSecurityAccessorAbsent() {

        web.run(context -> assertThat(context).doesNotHaveBean(MdcUserContextFilter.class));
    }

    @Test
    void shouldBackOffWhenTracingDisabled() {

        web.withUserConfiguration(AccessorConfig.class)
            .withPropertyValues("ultima-nexus.tracing.enabled=false")
            .run(context -> assertThat(context).doesNotHaveBean(TracingAutoConfig.class));
    }

    @Test
    void shouldNotRegisterUserFilterWhenUserInclusionDisabled() {

        web.withUserConfiguration(AccessorConfig.class)
            .withPropertyValues("ultima-nexus.tracing.include-user=false")
            .run(context -> assertThat(context).doesNotHaveBean(MdcUserContextFilter.class));
    }

    @Configuration(proxyBeanMethods = false)
    static class AccessorConfig {

        @Bean
        SecurityContextAccessor securityContextAccessor() {

            return new SecurityContextAccessor() {

                @Override
                public Optional<Principal> currentPrincipal() {

                    return Optional.empty();
                }

                @Override
                public boolean hasRole(final String role) {

                    return false;
                }

                @Override
                public Set<String> currentRoles() {

                    return Set.of();
                }
            };
        }
    }
}

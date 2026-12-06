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

package dev.daymor.ultimanexus.jvm.configuration.spring.webflux.deprecation;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ReactiveWebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.HandlerMapping;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.deprecation.DeprecationHeaderWebFilter;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for {@link ReactiveDeprecationAutoConfig}: registration, not behaviour. A filter that exists and is never
 * registered emits no header, which is the failure this guards.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveDeprecationAutoConfigTest {

    /** The context the assertions run against, with the mapping the dispatcher would provide. */
    private final ReactiveWebApplicationContextRunner runner = new ReactiveWebApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(ReactiveDeprecationAutoConfig.class))
        .withUserConfiguration(MappingConfiguration.class);

    @Test
    void shouldRegisterTheFilterInReactiveContext() {

        runner.run(context -> assertThat(context).hasSingleBean(DeprecationHeaderWebFilter.class));
    }

    @Test
    void shouldBackOffWhenSwitchedOff() {

        runner.withPropertyValues("ultima-nexus.openapi.deprecation.enabled=false")
            .run(context -> assertThat(context).doesNotHaveBean(DeprecationHeaderWebFilter.class));
    }

    @Test
    void shouldKeepTheApplicationsOwnFilter() {

        runner.withUserConfiguration(OwnFilterConfiguration.class).run(context -> {

            assertThat(context).hasSingleBean(DeprecationHeaderWebFilter.class);
            assertThat(context.getBean(DeprecationHeaderWebFilter.class)).isSameAs(OwnFilterConfiguration.OWN);
        });
    }

    /** Supplies the handler mapping the dispatcher would register. */
    @Configuration(proxyBeanMethods = false)
    static class MappingConfiguration {

        @Bean
        HandlerMapping requestMappingHandlerMapping() {

            return exchange -> Mono.empty();
        }
    }

    /** An application-supplied filter. */
    @Configuration(proxyBeanMethods = false)
    static class OwnFilterConfiguration {

        /** The instance the application supplies. */
        static final DeprecationHeaderWebFilter OWN = new DeprecationHeaderWebFilter(exchange -> Mono.empty());

        @Bean
        DeprecationHeaderWebFilter ownFilter() {

            return OWN;
        }
    }
}

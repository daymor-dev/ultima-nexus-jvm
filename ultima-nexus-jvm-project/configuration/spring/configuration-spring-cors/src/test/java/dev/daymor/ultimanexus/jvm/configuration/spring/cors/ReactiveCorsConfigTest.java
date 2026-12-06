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

package dev.daymor.ultimanexus.jvm.configuration.spring.cors;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ReactiveWebApplicationContextRunner;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.web.cors.reactive.CorsWebFilter;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that the reactive stack actually enforces the CORS policy it binds.
 *
 * <p>
 * The gap this covers was invisible to every existing test: a reactive
 * application bound every {@code ultima-nexus.cors.*} property, published the
 * {@code CorsConfigurationSource} bean, and emitted no
 * {@code Access-Control-Allow-Origin} header at all — because the only
 * enforcement was a {@code FilterRegistrationBean}, which is a servlet concept
 * WebFlux ignores. A bean-presence assertion on the source would have passed
 * throughout.
 * </p>
 *
 * @author Malcolm Rozé
 */
class ReactiveCorsConfigTest {

    /** Property enabling the framework CORS auto-config. */
    private static final String ENABLED = "ultima-nexus.cors.enabled=true";

    /** Origin allow-list used by the tests. */
    private static final String ORIGIN = "ultima-nexus.cors.allowed-origins=https://app.example.com";

    /** Reactive boot-context runner pre-loaded with both CORS configurations. */
    private final ReactiveWebApplicationContextRunner runner
        = new ReactiveWebApplicationContextRunner().withConfiguration(
            AutoConfigurations.of(CorsAutoConfig.class, ReactiveCorsConfig.class, ServletCorsConfig.class));

    @Test
    void shouldRegisterTheReactiveFilterWhenToggleOn() {

        runner.withPropertyValues(ENABLED, ORIGIN)
            .run(context -> assertThat(context).as("a configured policy nothing enforces is not a policy")
                .hasSingleBean(CorsWebFilter.class));
    }

    @Test
    void shouldNotRegisterTheServletFilterOnTheReactiveStack() {

        // The servlet registration is inert on WebFlux, so registering it there would leave the
        // application looking configured while answering no CORS header.
        runner.withPropertyValues(ENABLED, ORIGIN)
            .run(context -> assertThat(context).doesNotHaveBean(FilterRegistrationBean.class));
    }

    @Test
    void shouldRegisterNothingWhenToggleAbsent() {

        runner.run(context -> assertThat(context).doesNotHaveBean(CorsWebFilter.class));
    }

    @Test
    void shouldPublishNoServletTypedBeanOnTheReactiveStack() {

        // The failure this pins took the whole application down, not just the CORS policy:
        // `CorsConfigurationSource` declares its single method as taking an `HttpServletRequest`, so on a
        // reactive-only classpath the interface cannot be loaded — and Spring introspects a bean
        // definition's type before any condition can exclude it. A reactive application died at startup with
        // `Failed to introspect Class [org.springframework.web.cors.CorsConfigurationSource]`, during AOT
        // processing, on an application that merely turned CORS on.
        runner.withPropertyValues(ENABLED, ORIGIN).run(context -> {

            assertThat(context).hasNotFailed();
            assertThat(context.getBeanNamesForType(CorsWebFilter.class))
                .as("the reactive filter is the enforcement on this stack")
                .isNotEmpty();
            assertThat(context.getBeanDefinitionNames())
                .as("no servlet-typed CORS bean may be defined where its type cannot even load")
                .doesNotContain("ultimaNexusCorsConfigurationSource", "ultimaNexusCorsFilter");
        });
    }

    @Test
    void shouldFailFastWhenCredentialsCombinedWithWildcardOrigin() {

        runner
            .withPropertyValues(ENABLED, "ultima-nexus.cors.allowed-origins=*",
                "ultima-nexus.cors.allow-credentials=true")
            .run(context -> assertThat(context).as("the browser rejects that combination outright").hasFailed());
    }
}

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

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Boot-context test proving the global {@link CorsConfigurationSource}
 * and the ordered {@link CorsFilter} are registered only when the
 * runtime toggle is on, back off on a user-supplied source, reflect
 * per-environment property overrides, and fail fast on the
 * credentials-plus-wildcard contradiction.
 *
 * @author Malcolm Rozé
 */
class CorsAutoConfigTest {

    /** Bean name the auto-config registers for the CORS source. */
    private static final String BEAN = "ultimaNexusCorsConfigurationSource";

    /** Servlet-filter order the CORS filter must register ahead of Spring Security. */
    private static final int CORS_FILTER_ORDER = -102;

    /** Property enabling the framework CORS auto-config. */
    private static final String ENABLED = "ultima-nexus.cors.enabled=true";

    /** Shared-default origin override applied first. */
    private static final String ORIGIN_DEFAULT = "ultima-nexus.cors.allowed-origins=https://default.example.com";

    /** Per-environment origin override applied last (wins). */
    private static final String ORIGIN_PROD = "ultima-nexus.cors.allowed-origins=https://prod.example.com";

    /** Expected origin after the per-environment override. */
    private static final String PROD_ORIGIN = "https://prod.example.com";

    /** Path pattern the global source registers its configuration under. */
    private static final String ALL_PATHS = "/**";

    /**
     * Boot-context runner pre-loaded with the CORS auto-config.
     *
     * <p>
     * A servlet web context, because the filter registration is gated on the
     * application type: the servlet {@code CorsFilter} is inert on WebFlux, so
     * registering it there configured a policy nothing enforced. A plain
     * (non-web) runner would silently skip the filter and assert nothing.
     * </p>
     *
     * <p>
     * {@link ServletCorsConfig} is named alongside because the filter lives
     * there now: Spring reflects over every method of a configuration class to
     * evaluate a condition on any one of them, so a servlet-typed bean method
     * beside the shared ones broke introspection of the whole auto-configuration
     * on a reactive-only classpath. It is registered as an auto-configuration
     * here — rather than relied on through {@code @Import} — so that its own
     * {@code @ConditionalOnWebApplication} still decides, which is what the
     * toggle-off case below asserts.
     * </p>
     */
    private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(CorsAutoConfig.class, ServletCorsConfig.class));

    @Test
    void shouldNotRegisterSourceWhenToggleAbsent() {

        runner.run(context -> assertThat(context).doesNotHaveBean(CorsConfigurationSource.class)
            .doesNotHaveBean(CorsFilter.class));
    }

    @Test
    void shouldRegisterSourceWhenToggleOn() {

        runner.withPropertyValues(ENABLED, ORIGIN_DEFAULT)
            .run(context -> assertThat(context).hasSingleBean(CorsConfigurationSource.class).hasBean(BEAN));
    }

    @Test
    void shouldRegisterCorsFilterOrderedAheadOfSecurityWhenToggleOn() {

        runner.withPropertyValues(ENABLED, ORIGIN_DEFAULT).run(context -> {

            assertThat(context).hasSingleBean(FilterRegistrationBean.class);

            final FilterRegistrationBean<?> registration = context.getBean(FilterRegistrationBean.class);

            assertThat(registration.getFilter()).isInstanceOf(CorsFilter.class);
            assertThat(registration.getOrder()).isEqualTo(CORS_FILTER_ORDER);
        });
    }

    @Test
    void shouldBackOffWhenApplicationDeclaresOwnSource() {

        runner.withPropertyValues(ENABLED)
            .withUserConfiguration(CustomSourceConfig.class)
            .run(context -> assertThat(context).hasSingleBean(CorsConfigurationSource.class)
                .hasBean("customCorsSource")
                .doesNotHaveBean(BEAN));
    }

    @Test
    void shouldReflectPerEnvironmentOriginOverride() {

        runner.withPropertyValues(ENABLED, ORIGIN_DEFAULT, ORIGIN_PROD)
            .run(context -> assertThat(resolvedOrigins(context.getBean(CorsConfigurationSource.class)))
                .containsExactly(PROD_ORIGIN));
    }

    @Test
    void shouldFailFastWhenCredentialsCombinedWithWildcardOrigin() {

        runner
            .withPropertyValues(ENABLED, "ultima-nexus.cors.allowed-origins=*",
                "ultima-nexus.cors.allow-credentials=true")
            .run(context -> assertThat(context).hasFailed()
                .getFailure()
                .rootCause()
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("allow-credentials"));
    }

    private static List<String> resolvedOrigins(final CorsConfigurationSource source) {

        assertThat(source).isInstanceOf(UrlBasedCorsConfigurationSource.class);

        final CorsConfiguration configuration
            = ((UrlBasedCorsConfigurationSource) source).getCorsConfigurations().get(ALL_PATHS);

        assertThat(configuration).isNotNull();
        return configuration.getAllowedOrigins();
    }

    @Configuration
    static class CustomSourceConfig {

        @Bean
        CorsConfigurationSource customCorsSource() {

            return new UrlBasedCorsConfigurationSource();
        }
    }
}

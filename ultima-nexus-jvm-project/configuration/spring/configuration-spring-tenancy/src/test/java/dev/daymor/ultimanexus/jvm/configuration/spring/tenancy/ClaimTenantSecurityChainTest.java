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

package dev.daymor.ultimanexus.jvm.configuration.spring.tenancy;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import jakarta.servlet.Filter;
import jakarta.servlet.ServletException;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.assertj.AssertableWebApplicationContext;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.DefaultSecurityFilterChain;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.util.matcher.AnyRequestMatcher;

import dev.daymor.ultimanexus.jvm.application.contract.logging.LoggingContext;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TokenTenant;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.security.SpringSecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.ClaimTenantFilter;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.TenantFilter;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Boot-context test proving that under {@code resolver = CLAIM} the tenant is bound inside Spring Security's own
 * filter chain, after the bearer token authenticated the caller and before authorization, without depending on the
 * servlet-filter order Spring Boot's security module would give the chain; and that the application refuses to start
 * when no chain carries the binding.
 *
 * @author Malcolm Rozé
 */
class ClaimTenantSecurityChainTest {

    /** Property enabling the tenancy auto-config. */
    private static final String ENABLED = "ultima-nexus.tenancy.enabled=true";

    /** Property selecting the claim resolver. */
    private static final String CLAIM_RESOLVER = "ultima-nexus.tenancy.resolver=CLAIM";

    /** Servlet runner with a token-authenticating chain the application declares itself. */
    private final WebApplicationContextRunner runner
        = new WebApplicationContextRunner().withConfiguration(AutoConfigurations.of(TenancyAutoConfig.class))
            .withUserConfiguration(ResourceServerConfig.class)
            .withPropertyValues(ENABLED, CLAIM_RESOLVER);

    // Spring Security's chain is an ordinary servlet filter without Spring Boot's security module; a tenant filter
    // registered with the container by order then runs before it, sees nobody and every token request is refused.
    @Test
    void shouldBindTokenTenantInsideSecurityChainWhenBearerTokenAuthenticates() {

        runner.run(context -> {

            final TenantContext tenantContext = context.getBean(TenantContext.class);
            final AtomicReference<Optional<Object>> seen = new AtomicReference<>(Optional.empty());

            final MockHttpServletResponse response
                = callServlet(context, BearerTokens.ACME_TOKEN, () -> seen.set(tenantContext.getCurrentTenant()));

            assertThat(response.getStatus()).isEqualTo(HttpStatus.OK.value());
            assertThat(seen.get()).contains(BearerTokens.ACME);
            assertThat(tenantContext.getCurrentTenant()).isEmpty();
        });
    }

    @Test
    void shouldPlaceClaimFilterAfterAuthenticationAndBeforeAuthorizationWhenChainIsBuilt() {

        runner.run(context -> {

            final List<Filter> filters = context.getBean(SecurityFilterChain.class).getFilters();
            final int claim = indexOf(filters, ClaimTenantFilter.class);

            assertThat(claim).isGreaterThan(indexOf(filters, BearerTokenAuthenticationFilter.class))
                .isGreaterThan(indexOf(filters, AnonymousAuthenticationFilter.class))
                .isLessThan(indexOf(filters, AuthorizationFilter.class));
        });
    }

    @Test
    void shouldRefuseTokenNamingNoTenantInsideSecurityChain() {

        runner.run(context -> {

            final AtomicReference<Boolean> reached = new AtomicReference<>(false);

            final MockHttpServletResponse response
                = callServlet(context, BearerTokens.UNSCOPED_TOKEN, () -> reached.set(true));

            assertThat(response.getStatus()).isEqualTo(TokenTenant.Refused.STATUS);
            assertThat(response.getContentAsString()).contains(TokenTenant.TENANT_CLAIM_REQUIRED);
            assertThat(reached.get()).isFalse();
        });
    }

    // Registered with the servlet container as well, the filter would run a second time outside the chain, ahead of
    // the authentication, and find nobody.
    @Test
    void shouldNotRegisterClaimFilterWithServletContainerWhenClaimConfigured() {

        runner.run(context -> {

            assertThat(context).doesNotHaveBean(ClaimTenantFilter.class);
            assertThat(context.getBeanProvider(FilterRegistrationBean.class).stream())
                .map(registration -> (Object) registration.getFilter())
                .noneMatch(filter -> filter instanceof ClaimTenantFilter || filter instanceof TenantFilter);
        });
    }

    @Test
    void shouldRefuseToStartWhenNoSecurityFilterChainAuthenticatesTheCaller() {

        new WebApplicationContextRunner().withConfiguration(AutoConfigurations.of(TenancyAutoConfig.class))
            .withUserConfiguration(CallerOnlyConfig.class)
            .withPropertyValues(ENABLED, CLAIM_RESOLVER)
            .run(
                context -> assertThat(startupFailure(context)).hasMessageContaining("no Spring Security filter chain"));
    }

    @Test
    void shouldRefuseToStartWhenChainIsBuiltWithoutHttpSecurityBean() {

        new WebApplicationContextRunner().withConfiguration(AutoConfigurations.of(TenancyAutoConfig.class))
            .withUserConfiguration(HandBuiltChainConfig.class)
            .withPropertyValues(ENABLED, CLAIM_RESOLVER)
            .run(context -> assertThat(startupFailure(context)).hasMessageContaining("handBuiltChain"));
    }

    @Test
    void shouldRefuseToStartWhenNoCallerSourceIsPresent() {

        new WebApplicationContextRunner().withConfiguration(AutoConfigurations.of(TenancyAutoConfig.class))
            .withUserConfiguration(LoggingOnlyConfig.class)
            .withPropertyValues(ENABLED, CLAIM_RESOLVER)
            .run(context -> assertThat(startupFailure(context)).hasMessageContaining("SecurityContextAccessor"));
    }

    @Test
    void shouldRefuseToStartWhenSpringSecurityConfigurationIsAbsent() {

        new WebApplicationContextRunner().withConfiguration(AutoConfigurations.of(TenancyAutoConfig.class))
            .withUserConfiguration(CallerOnlyConfig.class)
            .withClassLoader(new FilteredClassLoader(HttpSecurity.class))
            .withPropertyValues(ENABLED, CLAIM_RESOLVER)
            .run(context -> assertThat(startupFailure(context)).hasMessageContaining("Spring Security"));
    }

    // A refusal raised once every bean exists is not wrapped in a bean-creation failure; one raised while a bean
    // is created is.
    private static Throwable startupFailure(final AssertableWebApplicationContext context) {

        assertThat(context).hasFailed();
        return NestedExceptionUtils.getMostSpecificCause(context.getStartupFailure());
    }

    private static MockHttpServletResponse callServlet(
        final AssertableWebApplicationContext context, final String token, final Runnable endpoint)
        throws IOException, ServletException {

        final Filter springSecurity = context.getBean("springSecurityFilterChain", Filter.class);
        final MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/shipments");
        final MockHttpServletResponse response = new MockHttpServletResponse();

        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        springSecurity.doFilter(request, response, (ignoredRequest, ignoredResponse) -> endpoint.run());
        return response;
    }

    private static int indexOf(final List<Filter> filters, final Class<? extends Filter> type) {

        for (int index = 0; index < filters.size(); index++) {

            if (type.isInstance(filters.get(index))) {

                return index;
            }
        }
        throw new AssertionError(type.getSimpleName() + " is not in the chain " + filters);
    }

    @Configuration(proxyBeanMethods = false)
    static class LoggingOnlyConfig {

        @Bean
        LoggingContext loggingContext() {

            return new NoOpLoggingContext();
        }
    }

    @Configuration(proxyBeanMethods = false)
    static class CallerOnlyConfig {

        @Bean
        LoggingContext loggingContext() {

            return new NoOpLoggingContext();
        }

        @Bean
        SecurityContextAccessor securityContextAccessor() {

            return new SpringSecurityContextAccessor();
        }
    }

    @Configuration(proxyBeanMethods = false)
    @EnableWebSecurity
    static class ResourceServerConfig extends CallerOnlyConfig {

        @Bean
        JwtDecoder jwtDecoder() {

            return BearerTokens::decode;
        }

        @Bean
        @SuppressWarnings({
            "checkstyle:IllegalThrows", "PMD.SignatureDeclareThrowsException"
        })
        @SuppressFBWarnings("THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION")
        SecurityFilterChain applicationChain(final HttpSecurity http) throws Exception {

            return http.oauth2ResourceServer(server -> server.jwt(Customizer.withDefaults()))
                .authorizeHttpRequests(requests -> requests.anyRequest().authenticated())
                .build();
        }
    }

    @Configuration(proxyBeanMethods = false)
    @EnableWebSecurity
    static class HandBuiltChainConfig extends CallerOnlyConfig {

        @Bean
        SecurityFilterChain handBuiltChain() {

            return new DefaultSecurityFilterChain(AnyRequestMatcher.INSTANCE);
        }
    }
}

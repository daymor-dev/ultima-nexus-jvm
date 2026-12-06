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

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.web.cors.CorsConfiguration;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit test proving the tenant-aware CORS source scopes origins to the
 * current tenant, falls back to the base policy when no tenant or no
 * tenant-specific origins apply, and that the caching resolver memoises
 * lookups.
 *
 * @author Malcolm Rozé
 */
class TenantAwareCorsConfigurationSourceTest {

    /** Application-wide origin used in the base policy. */
    private static final String GLOBAL_ORIGIN = "https://global.example.com";

    /** Tenant-specific origin the resolver returns. */
    private static final String TENANT_ORIGIN = "https://acme.example.com";

    /** Sample tenant identifier. */
    private static final String ACME = "acme";

    /** Application-wide base CORS policy. */
    private final CorsConfiguration base = baseConfiguration();

    /** Tenant holder seeded per test. */
    private final StackTenantContext tenantContext = new StackTenantContext();

    @Test
    void shouldScopeOriginsToCurrentTenant() {

        tenantContext.set(ACME);

        final TenantAwareCorsConfigurationSource source = new TenantAwareCorsConfigurationSource(base, tenantContext,
            tenant -> Optional.of(List.of(TENANT_ORIGIN)));
        final CorsConfiguration resolved = source.getCorsConfiguration(null);

        assertThat(resolved).isNotNull();
        assertThat(resolved.getAllowedOrigins()).containsExactly(TENANT_ORIGIN);
        assertThat(resolved.getAllowedMethods()).isEqualTo(base.getAllowedMethods());
    }

    @Test
    void shouldFallBackToBaseWhenNoTenantBound() {

        final TenantAwareCorsConfigurationSource source = new TenantAwareCorsConfigurationSource(base, tenantContext,
            tenant -> Optional.of(List.of(TENANT_ORIGIN)));

        assertThat(source.getCorsConfiguration(null)).isSameAs(base);
    }

    @Test
    void shouldFallBackToBaseWhenTenantHasNoOrigins() {

        tenantContext.set(ACME);

        final TenantAwareCorsConfigurationSource source
            = new TenantAwareCorsConfigurationSource(base, tenantContext, tenant -> Optional.empty());

        assertThat(source.getCorsConfiguration(null)).isSameAs(base);
    }

    @Test
    void shouldMemoiseResolverLookups() {

        final AtomicInteger calls = new AtomicInteger();
        final CachingTenantCorsOriginResolver resolver = new CachingTenantCorsOriginResolver(tenant -> {

            calls.incrementAndGet();
            return Optional.of(List.of(TENANT_ORIGIN));
        });

        resolver.originsFor(ACME);
        resolver.originsFor(ACME);
        resolver.originsFor(ACME);

        assertThat(calls).hasValue(1);
    }

    private static CorsConfiguration baseConfiguration() {

        final CorsConfiguration configuration = new CorsConfiguration();

        configuration.setAllowedOrigins(List.of(GLOBAL_ORIGIN));
        configuration.setAllowedMethods(List.of("GET", "POST"));
        return configuration;
    }

    private static final class StackTenantContext implements TenantContext {

        /** Stacked tenant bindings for the current thread. */
        private final Deque<Object> stack = new ArrayDeque<>();

        @Override
        public void set(final Object tenant) {

            stack.push(tenant);
        }

        @Override
        public Optional<Object> getCurrentTenant() {

            return Optional.ofNullable(stack.peek());
        }

        @Override
        public void clear() {

            stack.clear();
        }
    }
}

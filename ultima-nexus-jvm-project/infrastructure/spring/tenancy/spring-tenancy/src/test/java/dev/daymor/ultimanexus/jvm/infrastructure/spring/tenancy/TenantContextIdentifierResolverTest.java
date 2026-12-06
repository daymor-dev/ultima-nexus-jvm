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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy;

import java.util.HashMap;
import java.util.Map;

import org.hibernate.cfg.AvailableSettings;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.exception.TenantRequiredException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit test proving the Hibernate tenant resolver returns the bound
 * tenant, refuses to open a session when none is bound (outside work
 * that belongs to no tenant), and registers itself into Hibernate
 * properties.
 *
 * @author Malcolm Rozé
 */
class TenantContextIdentifierResolverTest {

    /** Sample tenant identifier. */
    private static final String TENANT = "acme";

    /** The tenant holder the resolver reads. */
    private final ThreadLocalTenantContext tenantContext = new ThreadLocalTenantContext();

    /** Whether the test pretends the thread runs work that belongs to no tenant. */
    private boolean tenantless;

    /** Resolver under test. */
    private final TenantContextIdentifierResolver resolver
        = new TenantContextIdentifierResolver(tenantContext, () -> tenantless);

    @AfterEach
    void clearTenant() {

        tenantContext.clear();
    }

    @Test
    void shouldResolveBoundTenant() {

        tenantContext.set(TENANT);

        assertThat(resolver.resolveCurrentTenantIdentifier()).isEqualTo(TENANT);
    }

    @Test
    void shouldRefuseSessionWhenNoTenantBound() {

        assertThatThrownBy(resolver::resolveCurrentTenantIdentifier).isInstanceOf(TenantRequiredException.class);
    }

    @Test
    void shouldRefuseSessionWhenBoundTenantIsBlank() {

        tenantContext.set(" ");

        assertThatThrownBy(resolver::resolveCurrentTenantIdentifier).isInstanceOf(TenantRequiredException.class);
    }

    @Test
    void shouldOpenSessionUnderSystemTenantForTenantlessWork() {

        tenantless = true;

        assertThat(resolver.resolveCurrentTenantIdentifier()).isEqualTo(TenantContextIdentifierResolver.SYSTEM_TENANT);
    }

    @Test
    void shouldPreferBoundTenantDuringTenantlessWork() {

        tenantless = true;
        tenantContext.set(TENANT);

        assertThat(resolver.resolveCurrentTenantIdentifier()).isEqualTo(TENANT);
    }

    @Test
    void shouldRefuseRequestNamingTheReservedSystemTenant() {

        tenantContext.set(TenantContextIdentifierResolver.SYSTEM_TENANT);

        assertThatThrownBy(resolver::resolveCurrentTenantIdentifier).isInstanceOf(TenantRequiredException.class);
    }

    @Test
    void shouldRegisterItselfIntoHibernateProperties() {

        final Map<String, Object> properties = new HashMap<>();

        resolver.customize(properties);

        assertThat(properties).containsEntry(AvailableSettings.MULTI_TENANT_IDENTIFIER_RESOLVER, resolver);
    }

    @Test
    void shouldNotValidateExistingCurrentSessions() {

        assertThat(resolver.validateExistingCurrentSessions()).isFalse();
    }
}

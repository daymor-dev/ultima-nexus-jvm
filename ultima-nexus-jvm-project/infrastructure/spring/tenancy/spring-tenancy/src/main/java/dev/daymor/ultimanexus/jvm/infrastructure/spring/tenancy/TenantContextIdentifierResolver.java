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

import java.util.Map;
import java.util.Objects;
import java.util.function.BooleanSupplier;

import org.hibernate.cfg.AvailableSettings;
import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.springframework.boot.hibernate.autoconfigure.HibernatePropertiesCustomizer;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.application.exception.TenantRequiredException;

/**
 * Hibernate {@link CurrentTenantIdentifierResolver} that resolves the
 * persistence-layer tenant from the framework's {@link TenantContext},
 * and registers itself with Hibernate through
 * {@link HibernatePropertiesCustomizer}.
 *
 * <p>
 * Implementing both interfaces is the idiom Spring Boot recognises: the
 * {@link #customize(Map)} hook installs this bean under
 * {@link AvailableSettings#MULTI_TENANT_IDENTIFIER_RESOLVER}, after
 * which Hibernate auto-populates the {@code @TenantId} column on persist
 * and silently filters every read by the resolved tenant. Reads and
 * writes therefore scope to the request's tenant with no per-query
 * predicate in the generated repositories.
 * </p>
 *
 * <p>
 * It fails closed: a session opened with no tenant bound (or a blank one)
 * is refused with {@link TenantRequiredException} instead of running under
 * a shared fallback tenant, the rule of the OWASP Multi-Tenant Security
 * Cheat Sheet. Hibernate asks for the tenant when a session opens, so a
 * transaction manager beginning a transaction reports the refusal wrapped
 * in its own exception; the transports find it along the cause chain with
 * {@link TenantRequiredException#foundIn(Throwable)}. Two kinds of work
 * open a session with no tenant on purpose and never reach a tenant's rows:
 * the initialisation of a Spring Data repository, which opens one at
 * startup only to check its JPQL queries
 * ({@link RepositoryBootstrapTenantScope}), and framework bookkeeping off a
 * request, such as an outbox relay or a webhook drain
 * ({@link ThreadLocalSystemWorkScope}). While {@code tenantlessWork}
 * reports {@code true} and no tenant is bound, the session gets
 * {@link #SYSTEM_TENANT}, a reserved tenant that holds no row and that no
 * caller may name.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    TenantContext
 * @since  0.9.0
 */
public final class TenantContextIdentifierResolver
    implements CurrentTenantIdentifierResolver<String>, HibernatePropertiesCustomizer {

    /**
     * The reserved tenant of a session opened for work that belongs to no
     * tenant. A tenant-scoped read under it finds nothing, and a caller
     * naming it is refused. It starts with a control character, which no
     * HTTP header value may carry; the store must still accept it as a bind
     * value, which rules out NUL.
     */
    public static final String SYSTEM_TENANT = "\u0001system";

    /** The per-thread tenant holder the persistence tenant is read from. */
    private final TenantContext tenantContext;

    /** Whether the current thread runs work that belongs to no tenant. */
    private final BooleanSupplier tenantlessWork;

    /**
     * Creates a resolver reading the current tenant from
     * {@code tenantContext}.
     *
     * @param tenantContext  the per-thread tenant holder.
     * @param tenantlessWork whether the current thread runs work that
     *                       belongs to no tenant: a repository
     *                       initialising or framework bookkeeping.
     */
    public TenantContextIdentifierResolver(final TenantContext tenantContext, final BooleanSupplier tenantlessWork) {

        this.tenantContext = Objects.requireNonNull(tenantContext, "tenantContext");
        this.tenantlessWork = Objects.requireNonNull(tenantlessWork, "tenantlessWork");
    }

    /**
     * Returns the tenant bound to the current thread.
     *
     * @return                         the bound tenant, or
     *                                 {@link #SYSTEM_TENANT}
     *                                 for work that belongs to no tenant
     *                                 while none is bound.
     * @throws TenantRequiredException when no usable tenant is bound.
     */
    @Override
    public String resolveCurrentTenantIdentifier() {

        if (tenantContext.getCurrentTenant().isEmpty() && tenantlessWork.getAsBoolean()) {

            return SYSTEM_TENANT;
        }
        final String tenant = tenantContext.requireTenantId();

        if (SYSTEM_TENANT.equals(tenant)) {

            throw new TenantRequiredException();
        }
        return tenant;
    }

    @Override
    public boolean validateExistingCurrentSessions() {

        return false;
    }

    @Override
    public void customize(final Map<String, Object> hibernateProperties) {

        hibernateProperties.put(AvailableSettings.MULTI_TENANT_IDENTIFIER_RESOLVER, this);
    }
}

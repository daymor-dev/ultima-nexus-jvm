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

package dev.daymor.ultimanexus.jvm.application.contract.tenancy;

import java.util.Optional;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.exception.TenantRequiredException;

/**
 * Vendor-neutral holder of the tenant identifier active on the current
 * thread of execution.
 *
 * <p>
 * The tenant is established once at the edge of a request (or message,
 * or scheduled job) by an upstream component — for the web stack the
 * framework's tenant filter resolves it through a
 * {@link TenantIdentifierResolver} and binds it here, then clears it
 * when the request completes. Everything downstream — services, the
 * cache key generator, the persistence layer, logging, and
 * observability — reads the same single source of truth via
 * {@link #getCurrentTenant()} without threading the tenant id through
 * method signatures.
 * </p>
 *
 * <p>
 * Implementations MUST be thread-confined: a value bound on one thread
 * is invisible to another, and the binding MUST be cleared before the
 * thread is returned to its pool to prevent a tenant leaking into the
 * next request served by that thread.
 * </p>
 *
 * {@snippet :
 * tenantContext.set("acme");
 *
 * try {
 *
 *     Optional<Object> tenant = tenantContext.getCurrentTenant();
 *     // tenant.get() == "acme" on this thread
 * } finally {
 *
 *     tenantContext.clear();
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    TenantIdentifierResolver
 * @see    TenantStrategy
 * @since  0.9.0
 */
public interface TenantContext {

    /**
     * Binds {@code tenant} as the current thread's tenant identifier,
     * replacing any value already bound.
     *
     * @param tenant The tenant identifier to bind. Must have a stable,
     *               deterministic {@link Object#toString()} (String,
     *               UUID, Long, record).
     */
    void set(Object tenant);

    /**
     * Returns the tenant identifier bound to the current thread, or an
     * empty {@link Optional} when no tenant is active.
     *
     * @return the current tenant identifier, or empty when none is
     *         bound.
     */
    Optional<Object> getCurrentTenant();

    /**
     * Clears the current thread's tenant binding.
     *
     * <p>
     * MUST be called in a {@code finally} block at the end of the unit
     * of work that bound the tenant, so a pooled thread does not carry
     * one request's tenant into the next.
     * </p>
     */
    void clear();

    /**
     * Returns the current tenant as a string, or {@code null} when no
     * tenant is active — a convenience for callers (logging MDC,
     * observation tags) that need the rendered identifier rather than
     * the boxed value.
     *
     * @return the current tenant's string form, or {@code null} when
     *         none is bound.
     */
    default @Nullable String getCurrentTenantId() {

        return getCurrentTenant().map(Object::toString).orElse(null);
    }

    /**
     * Returns the current tenant as a string, failing closed when none is bound.
     *
     * <p>
     * A store that confines rows by an explicit tenant predicate reads the tenant through this method: a
     * statement must never run without the predicate, so an absent or blank tenant is refused with
     * {@link TenantRequiredException} rather than treated as "every tenant".
     * </p>
     *
     * {@snippet :
     *
     * Criteria confined = Criteria.where("tenantId").is(tenantContext.requireTenantId());
     * }
     *
     * @return                         the current tenant's string form, never blank.
     * @throws TenantRequiredException when no tenant is bound, or the bound one renders blank.
     */
    default String requireTenantId() {

        return getCurrentTenant().map(Object::toString)
            .filter(tenant -> !tenant.isBlank())
            .orElseThrow(TenantRequiredException::new);
    }
}

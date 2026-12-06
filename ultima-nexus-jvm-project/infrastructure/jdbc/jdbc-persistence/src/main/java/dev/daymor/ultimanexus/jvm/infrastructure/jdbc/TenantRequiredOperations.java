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

package dev.daymor.ultimanexus.jvm.infrastructure.jdbc;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.JdbcOperations;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;

/**
 * Requires a tenant for every call of a JDBC operations interface, for entities whose tenant lives in a schema of
 * its own.
 *
 * <p>
 * Under the schema strategy the connection is routed to the tenant's schema, so a statement states no tenant
 * predicate; this wrapper makes sure no statement runs with no tenant bound, where the connection would rest on the
 * default schema. Every method of the wrapped interface checks first, so no operation, present or added by a later
 * Spring version, escapes the rule.
 * </p>
 *
 * {@snippet :
 *
 * JdbcAggregateOperations confined
 *     = TenantRequiredOperations.around(template, JdbcAggregateOperations.class, tenantContext);
 * }
 *
 * @author Malcolm Rozé
 * @see    JdbcTenancy#schema(TenantContext)
 * @since  0.9.0
 */
final class TenantRequiredOperations implements InvocationHandler {

    /** The accessors of mapping metadata, read when an adapter is built, before any request names a tenant. */
    private static final Set<String> METADATA = Set.of("getConverter", "getDataAccessStrategy");

    /** The operations every call is forwarded to. */
    private final Object delegate;

    /** The tenant holder of the current unit of work. */
    private final TenantContext tenant;

    private TenantRequiredOperations(final Object operations, final TenantContext tenantContext) {

        this.delegate = operations;
        this.tenant = tenantContext;
    }

    /**
     * Wraps the operations.
     *
     * @param  <T>      the operations interface.
     * @param  delegate the operations to guard.
     * @param  type     the interface to implement.
     * @param  tenant   the tenant holder of the current unit of work.
     * @return          operations throwing {@code TenantRequiredException} when no tenant is bound.
     */
    // The proxy implements a Spring interface, which this module's loader sees together with the handler.
    @SuppressWarnings("PMD.UseProperClassLoader")
    static <T> T around(final T delegate, final Class<T> type, final TenantContext tenant) {

        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {
            type
        }, new TenantRequiredOperations(delegate, tenant)));
    }

    @Override
    public @Nullable Object invoke(final Object proxy, final Method method, final @Nullable Object[] arguments)
        throws Throwable {

        final boolean guarded = !METADATA.contains(method.getName()) && method.getDeclaringClass() != Object.class;

        if (guarded) {

            tenant.requireTenantId();
        }
        final Object result;

        try {

            result = method.invoke(delegate, arguments);
        } catch (final InvocationTargetException failure) {

            throw failure.getCause();
        }

        if (guarded && result instanceof final JdbcOperations operations) {

            return around(operations, JdbcOperations.class, tenant);
        }
        return result;
    }
}

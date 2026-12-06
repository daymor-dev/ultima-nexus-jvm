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

package dev.daymor.ultimanexus.jvm.infrastructure.jooq;

import java.sql.Connection;

import org.jooq.ConnectionProvider;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;

/**
 * Lends a connection only while a tenant is bound: the fail-closed rule of a jOOQ adapter whose tenant's rows live in
 * a schema of their own.
 *
 * <p>
 * The connection itself is routed to the tenant's schema by the {@code TenantSchemaDataSource}; this provider makes
 * sure a statement never asks for one with no tenant bound, where it would rest on the default schema. A refusal is
 * the {@code TenantRequiredException}, raised before the pool is touched.
 * </p>
 *
 * {@snippet :
 *
 * ConnectionProvider guarded = new TenantRequiredConnections(dsl.configuration().connectionProvider(), tenantContext);
 * }
 *
 * @author Malcolm Rozé
 * @see    JooqTenancy#schema(TenantContext)
 * @since  0.9.0
 */
final class TenantRequiredConnections implements ConnectionProvider {

    /** The provider lending the connections. */
    private final ConnectionProvider delegate;

    /** The tenant holder of the current unit of work. */
    private final TenantContext tenant;

    TenantRequiredConnections(final ConnectionProvider provider, final TenantContext tenantContext) {

        this.delegate = provider;
        this.tenant = tenantContext;
    }

    @Override
    public Connection acquire() {

        tenant.requireTenantId();
        return delegate.acquire();
    }

    @Override
    public void release(final Connection connection) {

        delegate.release(connection);
    }
}

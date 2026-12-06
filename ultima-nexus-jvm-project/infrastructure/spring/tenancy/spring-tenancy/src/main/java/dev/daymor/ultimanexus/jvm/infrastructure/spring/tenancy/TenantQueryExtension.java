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

import java.util.Objects;

import org.springframework.data.spel.spi.EvaluationContextExtension;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.application.exception.TenantRequiredException;

/**
 * Lets a Spring Data native query bind the current tenant, so SQL that Hibernate's tenant filter does not reach still
 * stays inside the tenant.
 *
 * <p>
 * Hibernate confines its own queries of a {@code @TenantId} entity to the session's tenant, but never native SQL. A
 * generated repository whose query must be native (the restore, the read of a deleted row and the trash listing of a
 * restorable entity) therefore adds the tenant condition itself, binding the tenant through the expression
 * {@code ?#{requireTenantId()}}. This extension answers that expression from the {@link TenantContext} the Hibernate
 * tenant resolver reads, and fails closed: with no tenant bound (system work included) or the reserved system tenant
 * bound, the query is refused as the resolver refuses the session, instead of running across every tenant. The
 * expression exposes
 * nothing else.
 * </p>
 *
 * {@snippet :
 *
 * @Query(value = "select * from memo where deleted = true and tenant_id = ?#{requireTenantId()}", nativeQuery = true)
 * List<MemoEntity> findAllDeleted();
 * }
 *
 * @author Malcolm Rozé
 * @see    TenantContextIdentifierResolver
 * @since  0.9.0
 */
public final class TenantQueryExtension implements EvaluationContextExtension {

    /** The identifier Spring Data registers the extension under. */
    public static final String EXTENSION_ID = "ultimaNexusTenancy";

    /** What a query expression can call. */
    private final Tenant tenant;

    /**
     * Creates the extension reading the tenant from {@code tenantContext}.
     *
     * @param tenantContext the per-thread tenant holder.
     */
    public TenantQueryExtension(final TenantContext tenantContext) {

        this.tenant = new Tenant(Objects.requireNonNull(tenantContext, "tenantContext"));
    }

    @Override
    public String getExtensionId() {

        return EXTENSION_ID;
    }

    @Override
    public Tenant getRootObject() {

        return tenant;
    }

    /**
     * What a query expression can call: the current tenant, and nothing that could change it.
     *
     * {@snippet :
     *
     * String tenant = extension.getRootObject().requireTenantId();
     * }
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public static final class Tenant {

        /** The per-thread tenant holder. */
        private final TenantContext tenantContext;

        private Tenant(final TenantContext tenantContext) {

            this.tenantContext = tenantContext;
        }

        /**
         * Returns the tenant the query runs for.
         *
         * <p>
         * Fails closed as the Hibernate tenant resolver does: when no tenant is bound, also inside system work, which
         * opens its session under no real tenant, and when the reserved
         * {@link TenantContextIdentifierResolver#SYSTEM_TENANT} is bound.
         * </p>
         *
         * @return                         the current tenant, never blank.
         * @throws TenantRequiredException when no usable tenant is bound.
         */
        public String requireTenantId() {

            final String tenantId = tenantContext.requireTenantId();

            if (TenantContextIdentifierResolver.SYSTEM_TENANT.equals(tenantId)) {

                throw new TenantRequiredException();
            }
            return tenantId;
        }
    }
}

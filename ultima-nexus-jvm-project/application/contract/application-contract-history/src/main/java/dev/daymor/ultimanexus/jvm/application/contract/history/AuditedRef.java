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

package dev.daymor.ultimanexus.jvm.application.contract.history;

import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * Which audited entity a trail belongs to.
 *
 * <p>
 * A trail is always scoped by the same three values — the entity type,
 * the entity's identifier, and the owning tenant — so they travel as one
 * reference rather than as three parallel parameters repeated on every
 * record and every query. Keeping them together also makes the tenant
 * impossible to omit by accident, which is what stops one tenant's
 * revisions leaking into another's trail.
 * </p>
 *
 * <p>
 * The identifier is carried as text so the trail stays neutral over the
 * id type (UUID, long, composite key rendered as text) and serializes
 * uniformly on the wire.
 * </p>
 *
 * {@snippet :
 *
 * AuditedRef ref = AuditedRef.of("Order", orderId.toString(), tenantId);
 *
 * AuditedRef singleTenant = AuditedRef.of("Order", orderId.toString());
 * }
 *
 * @param  entityType the simple name of the audited entity, never
 *                    {@code null}.
 * @param  entityId   the identifier of the audited entity, rendered as
 *                    text, never {@code null}.
 * @param  tenant     the owning tenant, or {@code null} in a
 *                    single-tenant deployment.
 * @author            Malcolm Rozé
 * @see               HistoryRecord
 * @see               HistoryQuery
 * @since             0.9.0
 */
public record AuditedRef(String entityType, String entityId, @Nullable String tenant) {

    /**
     * Creates a reference, rejecting a {@code null} entity type or id.
     *
     * @param entityType the audited entity's simple name.
     * @param entityId   the audited entity's identifier as text.
     * @param tenant     the owning tenant, or {@code null}.
     */
    public AuditedRef {

        Objects.requireNonNull(entityType, "entityType");
        Objects.requireNonNull(entityId, "entityId");
    }

    /**
     * Creates a reference scoped to a tenant.
     *
     * @param  entityType the audited entity's simple name.
     * @param  entityId   the audited entity's identifier as text.
     * @param  tenant     the owning tenant, or {@code null}.
     * @return            the reference.
     */
    public static AuditedRef of(final String entityType, final String entityId, final @Nullable String tenant) {

        return new AuditedRef(entityType, entityId, tenant);
    }

    /**
     * Creates a reference for a single-tenant deployment.
     *
     * @param  entityType the audited entity's simple name.
     * @param  entityId   the audited entity's identifier as text.
     * @return            the reference with no tenant.
     */
    public static AuditedRef of(final String entityType, final String entityId) {

        return new AuditedRef(entityType, entityId, null);
    }
}

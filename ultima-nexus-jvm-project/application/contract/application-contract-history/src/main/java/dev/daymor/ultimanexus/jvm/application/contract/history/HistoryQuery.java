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
 * The scope of an audit-trail read — whose history, and which slice of
 * it.
 *
 * <p>
 * A query always names the {@link AuditedRef entity} whose trail is being
 * read, because an audit trail is per-entity by definition; that
 * reference carries the owning tenant too, so a multi-tenant deployment
 * never reads across a tenant boundary. The {@code revision} narrows the
 * read to one recorded revision — the shape behind fetching a single past
 * version — and is {@code null} when the whole trail is wanted.
 * </p>
 *
 * {@snippet :
 *
 * HistoryQuery wholeTrail = HistoryQuery.of(AuditedRef.of("Order", orderId.toString(), tenantId));
 *
 * HistoryQuery oneRevision = HistoryQuery.ofRevision(AuditedRef.of("Order", orderId.toString(), tenantId), 3);
 * }
 *
 * @param  ref      the audited entity whose trail is read, never
 *                  {@code null}.
 * @param  revision the single revision to read, or {@code null} for the
 *                  whole trail.
 * @author          Malcolm Rozé
 * @see             AuditedRef
 * @see             HistoryPort
 * @since           0.9.0
 */
public record HistoryQuery(AuditedRef ref, @Nullable Long revision) {

    /**
     * Creates a query, rejecting a {@code null} reference.
     *
     * @param ref      the audited entity whose trail is read.
     * @param revision the single revision, or {@code null}.
     */
    public HistoryQuery {

        Objects.requireNonNull(ref, "ref");
    }

    /**
     * Creates a query over an entity's whole trail.
     *
     * @param  ref the audited entity whose trail is read.
     * @return     the query.
     */
    public static HistoryQuery of(final AuditedRef ref) {

        return new HistoryQuery(ref, null);
    }

    /**
     * Creates a query over one recorded revision of an entity.
     *
     * @param  ref      the audited entity whose trail is read.
     * @param  revision the revision to read.
     * @return          the query.
     */
    public static HistoryQuery ofRevision(final AuditedRef ref, final long revision) {

        return new HistoryQuery(ref, revision);
    }

    /**
     * Returns the simple name of the audited entity.
     *
     * @return the entity type.
     */
    public String entityType() {

        return ref.entityType();
    }

    /**
     * Returns the identifier of the audited entity, rendered as text.
     *
     * @return the entity id.
     */
    public String entityId() {

        return ref.entityId();
    }

    /**
     * Returns the owning tenant.
     *
     * @return the tenant, or {@code null} in a single-tenant deployment.
     */
    @Nullable
    public String tenant() {

        return ref.tenant();
    }
}

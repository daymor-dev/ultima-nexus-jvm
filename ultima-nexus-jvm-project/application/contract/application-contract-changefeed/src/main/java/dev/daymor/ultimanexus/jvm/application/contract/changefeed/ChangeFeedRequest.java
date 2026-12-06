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

package dev.daymor.ultimanexus.jvm.application.contract.changefeed;

import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;

/**
 * The scope a subscriber asks a {@link ChangeFeedPort} to open a feed
 * for.
 *
 * <p>
 * Every subscription names the {@code entityType} it follows. It may
 * further narrow to a single {@code entityId} — a detail view following
 * one row — and carries the {@code tenant} the connection is scoped to,
 * so a multi-tenant deployment fans a change only to subscribers of the
 * owning tenant. A {@code null} id follows every row of the type; a
 * {@code null} tenant follows the type across all tenants (the
 * single-tenant default).
 * </p>
 *
 * {@snippet :
 *
 * ChangeFeedRequest all = ChangeFeedRequest.ofType("Order", tenantId);
 *
 * ChangeFeedRequest one = ChangeFeedRequest.ofId("Order", orderId, tenantId);
 * }
 *
 * @param  entityType   the simple name of the entity to follow, never
 *                      {@code null}.
 * @param  entityId     the single entity id to follow, or {@code null} to
 *                      follow every row of the type.
 * @param  tenant       the tenant the subscription is scoped to, or
 *                      {@code null} for a single-tenant feed.
 * @param  ownership    the rows of an {@code @OwnedBy} entity the
 *                      subscriber may read, or {@code null} for an
 *                      in-process subscriber that is not a caller and reads
 *                      every row.
 * @param  grantRefresh asks again, for every change offered, which rows other subjects granted the subscriber,
 *                      {@code null} when the scope's own snapshot is used.
 * @author              Malcolm Rozé
 * @see                 ChangeFeedPort
 * @since               0.9.0
 */
public record ChangeFeedRequest(
    String entityType, @Nullable String entityId, @Nullable String tenant, @Nullable OwnershipScope ownership,
    @Nullable Supplier<List<Object>> grantRefresh) {

    /**
     * Creates a change-feed request, rejecting a {@code null} entity
     * type.
     *
     * @param entityType the entity simple name.
     * @param entityId   the single id to follow, or {@code null}.
     * @param tenant     the tenant scope, or {@code null}.
     * @param ownership  the readable rows of an owned entity, or
     *                   {@code null}.
     */
    public ChangeFeedRequest {

        Objects.requireNonNull(entityType, "entityType");
    }

    /**
     * Creates a request with no ownership narrowing.
     *
     * @param entityType the entity simple name.
     * @param entityId   the single id to follow, or {@code null}.
     * @param tenant     the tenant scope, or {@code null}.
     */
    public ChangeFeedRequest(final String entityType, final @Nullable String entityId, final @Nullable String tenant) {

        this(entityType, entityId, tenant, null, null);
    }

    /**
     * Creates a request with a scope fixed for the life of the subscription.
     *
     * @param entityType the entity type.
     * @param entityId   the entity identifier, {@code null} for the whole type.
     * @param tenant     the tenant, {@code null} for none.
     * @param ownership  the rows the subscriber may read, {@code null} for an unowned entity.
     */
    public ChangeFeedRequest(
        final String entityType, final @Nullable String entityId, final @Nullable String tenant,
        final @Nullable OwnershipScope ownership) {

        this(entityType, entityId, tenant, ownership, null);
    }

    /**
     * Returns this request narrowed to the rows the given scope may read.
     *
     * <p>
     * The subscriber's scope is resolved exactly as for a REST read, so
     * the feed shows a caller the changes to the rows the matching list
     * would have returned.
     * </p>
     *
     * @param  scope the scope the subscriber resolved for the entity.
     * @return       the narrowed request.
     */
    public ChangeFeedRequest withOwnership(final OwnershipScope scope) {

        return new ChangeFeedRequest(entityType, entityId, tenant, Objects.requireNonNull(scope, "scope"),
            grantRefresh);
    }

    /**
     * This request re-asking, for every change it is offered, which rows other subjects granted the subscriber.
     *
     * <p>
     * The scope a subscription is opened with holds the granted rows of that moment. A grant revoked while the
     * stream is open must stop opening the row's changes at once, so the identifiers are asked again for each
     * change instead of being kept for the life of the connection.
     * </p>
     *
     * @param  refresh asks for the identifiers of the rows granted to the subscriber now, never {@code null}.
     * @return         the request.
     */
    public ChangeFeedRequest withGrantRefresh(final Supplier<List<Object>> refresh) {

        return new ChangeFeedRequest(entityType, entityId, tenant, ownership,
            Objects.requireNonNull(refresh, "refresh"));
    }

    /**
     * Returns whether a change attributed to the given audience may reach
     * this subscription.
     *
     * <p>
     * Without an {@link #ownership()} every audience is admitted. With
     * one, a shared row is admitted when the scope includes shared rows,
     * a row the subscriber owns is always admitted, a row another subject
     * published is admitted when the scope includes published rows, and an
     * unattributed row is never admitted.
     * </p>
     *
     * @param  audience who the change belongs to.
     * @return          whether the subscriber may read it.
     */
    public boolean permits(final ChangeAudience audience) {

        Objects.requireNonNull(audience, "audience");

        final OwnershipScope scope = ownership;

        return scope == null || audience.attributed() && readableBy(scope, audience);
    }

    private boolean readableBy(final OwnershipScope scope, final ChangeAudience audience) {

        final String owner = audience.owner();

        return owner == null && scope.includesShared()
            || owner != null && readableOwned(scope, audience, owner)
            || namedSubject(scope, audience)
            || granted(scope, audience);
    }

    // The row's second subject reads it too, when the scope reads second-subject rows at all.
    private static boolean namedSubject(final OwnershipScope scope, final ChangeAudience audience) {

        final String party = audience.party();

        return party != null
            && scope.includesParty()
            && scope.boundOwner().map(String::valueOf).filter(party::equals).isPresent();
    }

    private boolean granted(final OwnershipScope scope, final ChangeAudience audience) {

        final String id = audience.id();

        if (id == null) {

            return false;
        }
        final Supplier<List<Object>> refresh = grantRefresh;
        final List<Object> granted;

        if (refresh == null) {

            granted = scope.grantedIds();
        } else {

            granted = refresh.get();
        }
        return granted.stream().map(String::valueOf).anyMatch(id::equals);
    }

    private static
        boolean readableOwned(final OwnershipScope scope, final ChangeAudience audience, final String owner) {

        final boolean mine = scope.boundOwner().map(String::valueOf).filter(owner::equals).isPresent();

        return mine || audience.published() && scope.includesPublished();
    }

    /**
     * Creates a request following every row of an entity type within a
     * tenant.
     *
     * @param  entityType the entity simple name.
     * @param  tenant     the tenant scope, or {@code null}.
     * @return            the type-wide request.
     */
    public static ChangeFeedRequest ofType(final String entityType, final @Nullable String tenant) {

        return new ChangeFeedRequest(entityType, null, tenant);
    }

    /**
     * Creates a request following a single entity row within a tenant.
     *
     * @param  entityType the entity simple name.
     * @param  entityId   the id to follow.
     * @param  tenant     the tenant scope, or {@code null}.
     * @return            the single-row request.
     */
    public static
        ChangeFeedRequest ofId(final String entityType, final String entityId, final @Nullable String tenant) {

        return new ChangeFeedRequest(entityType, Objects.requireNonNull(entityId, "entityId"), tenant);
    }

    /**
     * Returns whether a broadcast {@link ChangeEvent} belongs on this
     * subscription — the same type, the same tenant, and either a
     * type-wide subscription or a matching single id.
     *
     * @param  event the broadcast change.
     * @return       whether the event matches this request's scope.
     */
    public boolean matches(final ChangeEvent event) {

        Objects.requireNonNull(event, "event");
        return entityType.equals(event.entityType()) && (entityId == null || entityId.equals(event.entityId()));
    }
}

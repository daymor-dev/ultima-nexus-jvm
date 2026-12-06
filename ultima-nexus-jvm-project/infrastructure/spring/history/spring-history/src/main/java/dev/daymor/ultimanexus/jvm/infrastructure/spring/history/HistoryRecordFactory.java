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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.history;

import java.lang.reflect.Method;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;

import dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent;
import dev.daymor.ultimanexus.jvm.application.contract.event.EntityTypeNames;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.application.contract.history.AuditedRef;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryRecord;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Builds the {@link HistoryRecord} for a committed change, shared by the
 * blocking and reactive recording bridges.
 *
 * <p>
 * The record-shaping logic — recovering the audited entity's plain type
 * name, extracting its id, resolving the recorded state under the snapshot
 * or diff strategy, and stamping the change with its principal, tenant, and
 * commit instant — is identical whether the write committed on a blocking
 * or a reactive transaction. Keeping it here lets both bridges produce the
 * same revision from the same event, so the audit trail is byte-identical
 * across the two stacks and the logic cannot drift between them.
 * </p>
 *
 * <p>
 * The one difference between the stacks — how the previous state is read
 * for a diff — stays in the bridges: a blocking bridge reads it
 * synchronously, a reactive one reactively, and each hands the resolved
 * previous state to {@link #recordFor} so this factory never touches a
 * store.
 * </p>
 *
 * {@snippet :
 *
 * HistoryRecordFactory factory = new HistoryRecordFactory(securityAccessors, tenantContexts, Clock.systemUTC());
 *
 * HistoryRecord revision = factory.recordFor(event, HistoryStrategy.SNAPSHOT, Map.of());
 * }
 *
 * @author Malcolm Rozé
 * @see    HistoryRecord
 * @since  0.9.0
 */
public final class HistoryRecordFactory {

    /** The id accessor probed when the entity is not {@link Identifiable}. */
    private static final String ID_ACCESSOR = "getId";

    /** The optional accessor answering who the caller is. */
    private final ObjectProvider<SecurityContextAccessor> securityAccessors;

    /** The optional current-tenant seam. */
    private final ObjectProvider<TenantContext> tenantContexts;

    /** The clock the commit instant is read from. */
    private final Clock clock;

    /**
     * Creates a factory over the caller and tenant seams and a clock.
     *
     * @param securityAccessors the optional caller accessor.
     * @param tenantContexts    the optional current-tenant seam.
     * @param clock             the clock the commit instant is read from.
     */
    public HistoryRecordFactory(
        final ObjectProvider<SecurityContextAccessor> securityAccessors,
        final ObjectProvider<TenantContext> tenantContexts, final Clock clock) {

        this.securityAccessors = Objects.requireNonNull(securityAccessors, "securityAccessors");
        this.tenantContexts = Objects.requireNonNull(tenantContexts, "tenantContexts");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Returns the plain domain type name a trail records for the entity in
     * the given event.
     *
     * @param  event the committed entity event.
     * @return       the plain domain type name.
     */
    public String entityTypeOf(final EntityEvent<?> event) {

        return EntityTypeNames.declaredNameOf(event.entity().getClass());
    }

    /**
     * Returns the current tenant scoping the change, or {@code null} in a
     * single-tenant application.
     *
     * @return the current tenant, or {@code null}.
     */
    @Nullable
    public String currentTenant() {

        final TenantContext context = tenantContexts.getIfAvailable();

        if (context == null) {

            return null;
        }
        return context.getCurrentTenant().map(String::valueOf).orElse(null);
    }

    /**
     * Builds the revision recorded for a committed change.
     *
     * @param  event         the committed entity event.
     * @param  strategy      how much of the entity the trail keeps.
     * @param  previousState the entity's most recent recorded state, used
     *                       only under the diff strategy; may be empty.
     * @return               the revision to append, its revision number
     *                       left at {@code 0} for the store to allocate.
     */
    public HistoryRecord recordFor(
        final EntityEvent<?> event, final HistoryStrategy strategy, final Map<String, @Nullable Object> previousState) {

        final Object entity = event.entity();
        final String entityType = EntityTypeNames.declaredNameOf(entity.getClass());
        final String entityId = extractId(entity);
        final String tenant = currentTenant();
        return new HistoryRecord(new AuditedRef(entityType, entityId, tenant), 0L, event.type(), currentPrincipal(),
            Instant.now(clock), stateFor(event.type(), strategy, previousState, entity));
    }

    private static Map<String, @Nullable Object> stateFor(
        final EventType kind, final HistoryStrategy strategy, final Map<String, @Nullable Object> previousState,
        final Object entity) {

        if (kind == EventType.DELETED) {

            return Map.of();
        }
        final Map<String, @Nullable Object> current = EntityStateExtractor.extract(entity);

        if (strategy == HistoryStrategy.SNAPSHOT) {

            return current;
        }
        return EntityStateExtractor.diff(previousState, current);
    }

    @Nullable
    private String currentPrincipal() {

        final SecurityContextAccessor accessor = securityAccessors.getIfAvailable();

        if (accessor == null) {

            return null;
        }
        return accessor.currentPrincipal().map(Principal::name).orElse(null);
    }

    private static String extractId(final Object entity) {

        if (entity instanceof final Identifiable<?> identifiable) {

            return String.valueOf(identifiable.getId());
        }
        return String.valueOf(reflectiveId(entity));
    }

    @Nullable
    private static Object reflectiveId(final Object entity) {

        try {

            final Method accessor = entity.getClass().getMethod(ID_ACCESSOR);
            return accessor.invoke(entity);
        } catch (final ReflectiveOperationException ignored) {

            return null;
        }
    }
}

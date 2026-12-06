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

import java.time.Clock;
import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent;
import dev.daymor.ultimanexus.jvm.application.contract.history.AuditedRef;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryPort;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryQuery;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryRecord;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryWriterPort;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Records one revision per committed change to an audited entity on the
 * blocking stack.
 *
 * <p>
 * The bridge listens on the same {@code AFTER_COMMIT} transactional event
 * the generated service publishes on every write, so a revision is
 * appended only for a change that actually committed — a write that later
 * rolls back leaves nothing in the trail. Entities absent from the
 * {@link AuditedEntityRegistry} are ignored, so an application pays only a
 * map lookup per write for the entities it does not audit.
 * </p>
 *
 * <p>
 * The revision itself is built by the shared {@link HistoryRecordFactory},
 * so a blocking and a reactive write of the same change record the same
 * revision. Only the two store touches stay here — the previous-state read
 * a diff needs, and the append — because on this stack both are blocking.
 * The recorded state is the entity's real field values, never a masked
 * rendering: a trail that stored masked values would be unreadable by the
 * very auditors it exists for. Field restrictions are applied when a trail
 * is read instead.
 * </p>
 *
 * {@snippet :
 *
 * EntityEventHistoryBridge bridge = new EntityEventHistoryBridge(registry, writer, history, recordFactory);
 * // Spring invokes onEntityEvent(event) after each write commits.
 * }
 *
 * @author Malcolm Rozé
 * @see    AuditedEntityRegistry
 * @see    HistoryRecordFactory
 * @since  0.9.0
 */
public class EntityEventHistoryBridge {

    /** Which entity types keep a trail, and how each records a revision. */
    private final AuditedEntityRegistry registry;

    /** The append-only seam a revision is recorded through. */
    private final HistoryWriterPort writer;

    /** The read seam consulted for the previous state under the diff strategy. */
    private final HistoryPort history;

    /** The shared record-shaping logic. */
    private final HistoryRecordFactory recordFactory;

    /**
     * Creates a bridge recording committed changes to audited entities.
     *
     * @param auditedEntityRegistry which entity types keep a trail.
     * @param historyWriter         the append-only recording seam.
     * @param historyPort           the read seam for the previous state.
     * @param historyRecordFactory  the shared record-shaping logic.
     */
    public EntityEventHistoryBridge(
        final AuditedEntityRegistry auditedEntityRegistry, final HistoryWriterPort historyWriter,
        final HistoryPort historyPort, final HistoryRecordFactory historyRecordFactory) {

        this.registry = Objects.requireNonNull(auditedEntityRegistry, "auditedEntityRegistry");
        this.writer = Objects.requireNonNull(historyWriter, "historyWriter");
        this.history = Objects.requireNonNull(historyPort, "historyPort");
        this.recordFactory = Objects.requireNonNull(historyRecordFactory, "historyRecordFactory");
    }

    /**
     * Convenience constructor assembling the record factory from the caller
     * and tenant seams and a clock.
     *
     * @param auditedEntityRegistry which entity types keep a trail.
     * @param historyWriter         the append-only recording seam.
     * @param historyPort           the read seam for the previous state.
     * @param securityAccessors     the optional caller accessor.
     * @param tenantContexts        the optional current-tenant seam.
     * @param clock                 the clock the commit instant is read
     *                              from.
     */
    public EntityEventHistoryBridge(
        final AuditedEntityRegistry auditedEntityRegistry, final HistoryWriterPort historyWriter,
        final HistoryPort historyPort, final ObjectProvider<SecurityContextAccessor> securityAccessors,
        final ObjectProvider<TenantContext> tenantContexts, final Clock clock) {

        this(auditedEntityRegistry, historyWriter, historyPort,
            new HistoryRecordFactory(securityAccessors, tenantContexts, clock));
    }

    /**
     * Records the committed change when its entity is audited.
     *
     * @param event the committed entity event, never {@code null}.
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onEntityEvent(final EntityEvent<?> event) {

        final String entityType = recordFactory.entityTypeOf(event);
        final HistoryStrategy strategy = registry.strategyOf(entityType);

        if (strategy == null) {

            return;
        }
        final HistoryRecord record = recordFactory.recordFor(event, strategy, previousState(event, strategy));
        writer.append(record);
    }

    private Map<String, @Nullable Object> previousState(final EntityEvent<?> event, final HistoryStrategy strategy) {

        if (strategy != HistoryStrategy.DIFF) {

            return Map.of();
        }
        final String entityType = recordFactory.entityTypeOf(event);
        final String entityId = String.valueOf(idOf(event));
        return history
            .findRevisions(HistoryQuery.of(new AuditedRef(entityType, entityId, recordFactory.currentTenant())),
                PageRequest.ofSize(1))
            .content()
            .stream()
            .findFirst()
            .map(HistoryRecord::state)
            .orElseGet(Map::of);
    }

    private static Object idOf(final EntityEvent<?> event) {

        final Object entity = event.entity();

        if (entity instanceof final Identifiable<?> identifiable) {

            return identifiable.getId();
        }
        return entity;
    }
}

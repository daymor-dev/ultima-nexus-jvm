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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.history;

import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent;
import dev.daymor.ultimanexus.jvm.application.contract.history.AuditedRef;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryQuery;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryRecord;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.history.ReactiveHistoryPort;
import dev.daymor.ultimanexus.jvm.application.contract.history.ReactiveHistoryWriterPort;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.history.AuditedEntityRegistry;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.history.HistoryRecordFactory;

/**
 * Records one revision per committed change to an audited entity on the
 * reactive stack.
 *
 * <p>
 * The reactive peer of {@code EntityEventHistoryBridge}. It listens on the
 * same {@code AFTER_COMMIT} transactional event the generated reactive
 * service publishes — carried into the listener by the reactive
 * transaction context the framework's reactive publisher attaches — and
 * returns a {@link Mono} that appends the revision. Spring subscribes a
 * reactive listener's returned publisher as part of processing the event,
 * so the append runs without blocking the event loop, and only for a
 * change that actually committed.
 * </p>
 *
 * <p>
 * The revision is built by the shared {@link HistoryRecordFactory}, so a
 * reactive write records exactly the revision a blocking write of the same
 * change would. Only the two store touches differ from the blocking bridge:
 * the previous-state read a diff needs, and the append, are reactive here.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveEntityEventHistoryBridge bridge
 *     = new ReactiveEntityEventHistoryBridge(registry, writer, history, recordFactory);
 * // Spring subscribes the Mono returned by onEntityEvent(event) after each reactive write commits.
 * }
 *
 * @author Malcolm Rozé
 * @see    HistoryRecordFactory
 * @since  0.9.0
 */
public class ReactiveEntityEventHistoryBridge {

    /** Which entity types keep a trail, and how each records a revision. */
    private final AuditedEntityRegistry registry;

    /** The reactive append-only seam a revision is recorded through. */
    private final ReactiveHistoryWriterPort writer;

    /** The reactive read seam consulted for the previous state under the diff strategy. */
    private final ReactiveHistoryPort history;

    /** The shared record-shaping logic. */
    private final HistoryRecordFactory recordFactory;

    /**
     * Creates a reactive bridge recording committed changes to audited
     * entities.
     *
     * @param auditedEntityRegistry which entity types keep a trail.
     * @param historyWriter         the reactive append-only recording seam.
     * @param historyPort           the reactive read seam for the previous
     *                              state.
     * @param historyRecordFactory  the shared record-shaping logic.
     */
    public ReactiveEntityEventHistoryBridge(
        final AuditedEntityRegistry auditedEntityRegistry, final ReactiveHistoryWriterPort historyWriter,
        final ReactiveHistoryPort historyPort, final HistoryRecordFactory historyRecordFactory) {

        this.registry = Objects.requireNonNull(auditedEntityRegistry, "auditedEntityRegistry");
        this.writer = Objects.requireNonNull(historyWriter, "historyWriter");
        this.history = Objects.requireNonNull(historyPort, "historyPort");
        this.recordFactory = Objects.requireNonNull(historyRecordFactory, "historyRecordFactory");
    }

    /**
     * Records the committed change when its entity is audited, returning the
     * append as a publisher Spring subscribes at commit.
     *
     * @param  event the committed entity event, never {@code null}.
     * @return       a {@link Mono} completing when the revision is
     *               appended, or completing empty when the entity is not
     *               audited.
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public Mono<Void> onEntityEvent(final EntityEvent<?> event) {

        final String entityType = recordFactory.entityTypeOf(event);
        final HistoryStrategy strategy = registry.strategyOf(entityType);

        if (strategy == null) {

            return Mono.empty();
        }
        return previousState(event, strategy).map(previous -> recordFactory.recordFor(event, strategy, previous))
            .flatMap(record -> Mono.from(ReactorFlow.toFlux(writer.append(record))));
    }

    private
        Mono<Map<String, @Nullable Object>> previousState(final EntityEvent<?> event, final HistoryStrategy strategy) {

        if (strategy != HistoryStrategy.DIFF) {

            return Mono.just(Map.of());
        }
        final String entityType = recordFactory.entityTypeOf(event);
        final String entityId = String.valueOf(idOf(event));
        final HistoryQuery query = HistoryQuery.of(new AuditedRef(entityType, entityId, recordFactory.currentTenant()));
        return Mono.from(ReactorFlow.toFlux(history.findRevisions(query, PageRequest.ofSize(1))))
            .map(ReactiveEntityEventHistoryBridge::firstState)
            .defaultIfEmpty(Map.of());
    }

    private static Map<String, @Nullable Object> firstState(final Page<HistoryRecord> page) {

        return page.content().stream().findFirst().map(HistoryRecord::state).orElseGet(Map::of);
    }

    private static Object idOf(final EntityEvent<?> event) {

        final Object entity = event.entity();

        if (entity instanceof final Identifiable<?> identifiable) {

            return identifiable.getId();
        }
        return entity;
    }
}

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

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;

/**
 * One recorded revision as it crosses a boundary — the wire, a timeline
 * row, a typed-client result.
 *
 * <p>
 * A {@link HistoryRecord} groups the entity type, id, and tenant behind an
 * {@link AuditedRef} so the record stays within the framework's
 * record-component ceiling. That grouping is an internal convenience and
 * should not dictate what a client sees, so this view flattens it: a
 * reader reads {@code entityType} and {@code entityId} directly rather than
 * reaching through a nested reference. Every reading surface — the REST
 * controller, the reactive controller, the generated timeline, the typed
 * client — renders this one neutral shape, so the trail looks identical
 * across transports and bindings.
 * </p>
 *
 * <p>
 * The owning tenant is deliberately omitted: a caller only ever reads its
 * own tenant's trail, so echoing the tenant back adds nothing and would
 * expose the partitioning scheme. The view carries no serializer
 * annotations, so a plain record renders through whichever serializer the
 * application configured — this contract stays free of a serialization
 * dependency.
 * </p>
 *
 * {@snippet :
 *
 * HistoryRevisionView view = HistoryRevisionView.from(revision);
 * }
 *
 * @param  entityType the simple name of the audited entity.
 * @param  entityId   the identifier of the audited entity, as text.
 * @param  revision   the 1-based revision number within the trail.
 * @param  kind       the lifecycle change this revision records.
 * @param  changedBy  the principal that made the change, or {@code null}
 *                    when the write happened outside an authenticated
 *                    context.
 * @param  changedAt  the instant the change committed.
 * @param  state      the recorded field values the caller is entitled to
 *                    see.
 * @author            Malcolm Rozé
 * @see               HistoryRecord
 * @since             0.9.0
 */
public record HistoryRevisionView(
    String entityType, String entityId, long revision, EventType kind, @Nullable String changedBy, Instant changedAt,
    Map<String, @Nullable Object> state) {

    /**
     * Creates a view, defensively copying the recorded state.
     *
     * @param entityType the audited entity's simple name.
     * @param entityId   the audited entity's identifier as text.
     * @param revision   the 1-based revision number.
     * @param kind       the lifecycle change.
     * @param changedBy  the changing principal, or {@code null}.
     * @param changedAt  the commit instant.
     * @param state      the disclosed field values.
     */
    public HistoryRevisionView {

        // A recorded field may legitimately hold null (a value was cleared), which Map.copyOf rejects, and the
        // rendered order must match the entity's declaration order — so neither Map.copyOf nor Map.of applies.
        state = Collections.unmodifiableMap(new LinkedHashMap<>(state));
    }

    /**
     * Renders a stored revision for a reading surface.
     *
     * @param  record the recorded revision, already disclosed for the
     *                caller.
     * @return        the neutral view.
     */
    public static HistoryRevisionView from(final HistoryRecord record) {

        return new HistoryRevisionView(record.entityType(), record.entityId(), record.revision(), record.kind(),
            record.changedBy(), record.changedAt(), record.state());
    }
}

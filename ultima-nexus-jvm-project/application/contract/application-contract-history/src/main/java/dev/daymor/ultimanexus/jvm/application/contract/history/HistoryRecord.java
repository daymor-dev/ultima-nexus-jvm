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
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;

/**
 * One recorded revision of an entity — who changed what, and when.
 *
 * <p>
 * A history record is the vendor-neutral unit of an audit trail: each
 * committed write to an audited entity appends exactly one record. It
 * names the {@link AuditedRef entity} whose trail it belongs to, its
 * monotonic {@code revision} within that trail (1 for the create, then
 * 2, 3, … per subsequent write), the {@link EventType kind} of change,
 * the {@code changedBy} principal and {@code changedAt} instant, and the
 * recorded {@code state}.
 * </p>
 *
 * <p>
 * What {@code state} holds depends on the entity's
 * {@link HistoryStrategy}: under {@link HistoryStrategy#SNAPSHOT} it is
 * the entity's complete field set at that revision; under
 * {@link HistoryStrategy#DIFF} it holds only the fields that changed. It
 * is carried as a plain attribute map rather than the entity type so the
 * record stays neutral over the persistence backend and serializes
 * uniformly — a JPA, jOOQ, or R2DBC store writes and reads the same
 * shape. A delete records the kind and the identity, with an empty state.
 * </p>
 *
 * {@snippet :
 * HistoryRecord revision = HistoryRecord.of(AuditedRef.of("Order", orderId.toString(), tenantId), 2, EventType.UPDATED,
 *     "alice", Instant.now(), Map.of("reference", "ORD-1002"));
 *
 * if (revision.kind() == EventType.DELETED) {
 *
 *     renderRemoval(revision.changedBy(), revision.changedAt());
 * } else {
 *
 *     renderFields(revision.state());
 * }
 * }
 *
 * @param  ref       the audited entity whose trail this revision belongs
 *                   to, never {@code null}.
 * @param  revision  the 1-based revision number within the entity's
 *                   trail.
 * @param  kind      the lifecycle change this revision records, never
 *                   {@code null}.
 * @param  changedBy the principal that made the change, or {@code null}
 *                   when the write happened outside an authenticated
 *                   context (a migration, a system job).
 * @param  changedAt the instant the change committed, never
 *                   {@code null}.
 * @param  state     the recorded field values — the full snapshot or the
 *                   changed subset, per the entity's strategy —
 *                   iteration-stable and unmodifiable.
 * @author           Malcolm Rozé
 * @see              AuditedRef
 * @see              HistoryStrategy
 * @see              HistoryPort
 * @since            0.9.0
 */
public record HistoryRecord(
    AuditedRef ref, long revision, EventType kind, @Nullable String changedBy, Instant changedAt,
    Map<String, @Nullable Object> state) {

    /**
     * Creates a history record, rejecting a {@code null} reference, kind,
     * or instant and defensively copying the state.
     *
     * @param ref       the audited entity this revision belongs to.
     * @param revision  the 1-based revision number.
     * @param kind      the lifecycle change.
     * @param changedBy the changing principal, or {@code null}.
     * @param changedAt the commit instant.
     * @param state     the recorded field values.
     */
    public HistoryRecord {

        Objects.requireNonNull(ref, "ref");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(changedAt, "changedAt");
        Objects.requireNonNull(state, "state");
        // A recorded field may legitimately hold null (a value was cleared), which Map.copyOf rejects, and the
        // rendered order must match the entity's declaration order — so neither Map.copyOf nor Map.of applies.
        state = Collections.unmodifiableMap(new LinkedHashMap<>(state));
    }

    /**
     * Creates a history record carrying recorded field values.
     *
     * @param  ref       the audited entity this revision belongs to.
     * @param  revision  the 1-based revision number.
     * @param  kind      the lifecycle change.
     * @param  changedBy the changing principal, or {@code null}.
     * @param  changedAt the commit instant.
     * @param  state     the recorded field values.
     * @return           the history record.
     */
    public static HistoryRecord of(
        final AuditedRef ref, final long revision, final EventType kind, final @Nullable String changedBy,
        final Instant changedAt, final Map<String, @Nullable Object> state) {

        return new HistoryRecord(ref, revision, kind, changedBy, changedAt, state);
    }

    /**
     * Creates a state-free history record — the shape a delete takes,
     * recording only who removed the entity and when.
     *
     * @param  ref       the audited entity this revision belongs to.
     * @param  revision  the 1-based revision number.
     * @param  kind      the lifecycle change.
     * @param  changedBy the changing principal, or {@code null}.
     * @param  changedAt the commit instant.
     * @return           the history record with no recorded state.
     */
    public static HistoryRecord of(
        final AuditedRef ref, final long revision, final EventType kind, final @Nullable String changedBy,
        final Instant changedAt) {

        return new HistoryRecord(ref, revision, kind, changedBy, changedAt, Map.of());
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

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

import java.util.Optional;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;

/**
 * The outbound seam an audit trail is read through.
 *
 * <p>
 * The read half of the history surface: a generated controller, a
 * frontend timeline, or a typed client resolves an entity's recorded
 * revisions through this port without naming a persistence technology.
 * Each backend supplies its own implementation over the same contract —
 * a JPA store, a jOOQ store, and an R2DBC store are peers, not a
 * primary and its fallbacks — which is precisely why the framework
 * records history itself rather than delegating to an ORM-specific
 * auditing module.
 * </p>
 *
 * <p>
 * A trail is returned newest-revision-first, so the first page of a
 * long-lived entity's history is the recent activity a reader actually
 * wants, and it is paginated because an audited entity accumulates
 * revisions without bound.
 * </p>
 *
 * {@snippet :
 * HistoryPort history = ...;
 *
 * Page<HistoryRecord> trail = history.findRevisions(
 *     HistoryQuery.of(AuditedRef.of("Order", orderId.toString(), tenantId)), PageRequest.ofPage(1));
 *
 * Optional<HistoryRecord> third
 *     = history.findRevision(HistoryQuery.ofRevision(AuditedRef.of("Order", orderId.toString(), tenantId), 3));
 * }
 *
 * @author Malcolm Rozé
 * @see    HistoryRecord
 * @see    HistoryQuery
 * @see    HistoryWriterPort
 * @since  0.9.0
 */
public interface HistoryPort {

    /**
     * Reads a page of the entity's recorded revisions,
     * newest-revision-first.
     *
     * @param  query   the trail to read, never {@code null}.
     * @param  request the page to read, never {@code null}.
     * @return         the page of revisions, never {@code null}; empty
     *                 when the entity has no recorded history.
     */
    Page<HistoryRecord> findRevisions(HistoryQuery query, PageRequest request);

    /**
     * Reads one recorded revision of the entity.
     *
     * @param  query the revision to read — its {@link
     *               HistoryQuery#revision()} must be set, never
     *               {@code null}.
     * @return       the revision, or {@link Optional#empty()} when the
     *               entity has no such recorded revision.
     */
    Optional<HistoryRecord> findRevision(HistoryQuery query);
}

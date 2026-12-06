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

import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;

/**
 * The reactive outbound seam an audit trail is read through, for a stack
 * that never blocks the event loop.
 *
 * <p>
 * The reactive peer of {@link HistoryPort}: instead of returning the page
 * and the revision directly it returns a {@link Flow.Publisher} for each,
 * so a reactive controller, timeline, or typed client resolves an
 * entity's recorded revisions without a blocking database call. The page
 * publisher emits the single {@link Page} envelope once the trail slice
 * has been read; the revision publisher emits at most one
 * {@link HistoryRecord} — one when the entity has that revision, none when
 * it does not — which is the reactive shape of an {@code Optional}. Both
 * complete after their single emission, because a trail read is a
 * point-in-time query, not a subscription.
 * </p>
 *
 * <p>
 * Expressing the reactive contract over {@link java.util.concurrent.Flow}
 * rather than a specific reactive library keeps the application layer free
 * of an infrastructure dependency; an R2DBC store adapts its Reactor
 * publisher to this shape at the boundary, exactly as the blocking
 * {@link HistoryPort} keeps the layer free of a JDBC one.
 * </p>
 *
 * {@snippet :
 * ReactiveHistoryPort history = ...;
 *
 * Flow.Publisher<Page<HistoryRecord>> trail = history.findRevisions(
 *     HistoryQuery.of(AuditedRef.of("Order", orderId.toString())), PageRequest.ofPage(1));
 *
 * Flow.Publisher<HistoryRecord> third
 *     = history.findRevision(HistoryQuery.ofRevision(AuditedRef.of("Order", orderId.toString()), 3));
 * }
 *
 * @author Malcolm Rozé
 * @see    HistoryPort
 * @see    HistoryRecord
 * @see    HistoryQuery
 * @since  0.9.0
 */
public interface ReactiveHistoryPort {

    /**
     * Reads a page of the entity's recorded revisions reactively,
     * newest-revision-first.
     *
     * @param  query   the trail to read, never {@code null}.
     * @param  request the page to read, never {@code null}.
     * @return         a publisher emitting the single page of revisions,
     *                 never {@code null}; the page is empty when the
     *                 entity has no recorded history.
     */
    Flow.Publisher<Page<HistoryRecord>> findRevisions(HistoryQuery query, PageRequest request);

    /**
     * Reads one recorded revision of the entity reactively.
     *
     * @param  query the revision to read — its {@link
     *               HistoryQuery#revision()} must be set, never
     *               {@code null}.
     * @return       a publisher emitting the single revision, or
     *               completing empty when the entity has no such recorded
     *               revision.
     */
    Flow.Publisher<HistoryRecord> findRevision(HistoryQuery query);
}

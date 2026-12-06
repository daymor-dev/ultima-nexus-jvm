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

import java.util.Objects;
import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryQuery;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryRecord;
import dev.daymor.ultimanexus.jvm.application.contract.history.ReactiveHistoryPort;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.history.HistoryDisclosure;

/**
 * Applies the caller's field restrictions to every revision read from a
 * reactive trail.
 *
 * <p>
 * The reactive peer of {@code DisclosingHistoryPort}. It wraps a reactive
 * store and maps each emitted revision through the same
 * {@link HistoryDisclosure} the blocking port uses, so a field is masked or
 * hidden in a reactive trail read under exactly the conditions it is on the
 * blocking one — the disclosure rule lives in one place and cannot drift
 * between the two stacks. Without this, {@code GET /orders/{id}/history} on
 * a reactive application would hand a caller the very field
 * {@code GET /orders/{id}} withholds.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveHistoryPort disclosing
 *     = new ReactiveDisclosingHistoryPort(store, new HistoryDisclosure(decisions, restrictedTypes));
 *
 * Flow.Publisher<Page<HistoryRecord>> visible = disclosing.findRevisions(query, PageRequest.ofPage(1));
 * }
 *
 * @author Malcolm Rozé
 * @see    HistoryDisclosure
 * @since  0.9.0
 */
public class ReactiveDisclosingHistoryPort implements ReactiveHistoryPort {

    /** The reactive store the revisions are actually read from. */
    private final ReactiveHistoryPort delegate;

    /** The shared per-revision disclosure transform. */
    private final HistoryDisclosure disclosure;

    /**
     * Creates a disclosing view over the given reactive store.
     *
     * @param delegate          the reactive store the revisions are read
     *                          from, never {@code null}.
     * @param historyDisclosure the shared per-revision disclosure
     *                          transform, never {@code null}.
     */
    public ReactiveDisclosingHistoryPort(
        final ReactiveHistoryPort delegate, final HistoryDisclosure historyDisclosure) {

        this.delegate = Objects.requireNonNull(delegate, "delegate");
        this.disclosure = Objects.requireNonNull(historyDisclosure, "historyDisclosure");
    }

    @Override
    public Flow.Publisher<Page<HistoryRecord>> findRevisions(final HistoryQuery query, final PageRequest request) {

        return ReactorFlow
            .toFlow(ReactorFlow.toFlux(delegate.findRevisions(query, request)).map(page -> page.map(disclosure)));
    }

    @Override
    public Flow.Publisher<HistoryRecord> findRevision(final HistoryQuery query) {

        return ReactorFlow.toFlow(ReactorFlow.toFlux(delegate.findRevision(query)).map(disclosure));
    }
}

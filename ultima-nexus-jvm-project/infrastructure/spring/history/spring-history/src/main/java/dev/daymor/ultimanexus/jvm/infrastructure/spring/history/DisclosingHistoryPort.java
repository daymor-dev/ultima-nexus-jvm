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

import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryPort;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryQuery;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryRecord;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.security.FieldDisclosureDecisions;

/**
 * Applies the caller's field restrictions to every revision read from a
 * trail.
 *
 * <p>
 * A trail records an entity's real values, because a trail of masked
 * values would be useless to the auditors it exists for. That makes the
 * read path the place restrictions must be enforced — otherwise
 * {@code GET /orders/{id}/history} would hand a caller the very field
 * {@code GET /orders/{id}} withholds, and the audit trail would become a
 * way to read around a field restriction.
 * </p>
 *
 * <p>
 * The decision is made by the shared {@link HistoryDisclosure}, the same
 * transform the reactive port applies, so a field is masked or hidden in
 * history under exactly the conditions it is on the entity — the rule lives
 * in one place and cannot drift between the two surfaces or the two stacks.
 * </p>
 *
 * {@snippet :
 *
 * HistoryPort disclosing = new DisclosingHistoryPort(store, decisions, Map.of("Order", OrderResponse.class));
 *
 * Page<HistoryRecord> visible = disclosing.findRevisions(query, PageRequest.ofPage(1));
 * }
 *
 * @author Malcolm Rozé
 * @see    HistoryDisclosure
 * @since  0.9.0
 */
public class DisclosingHistoryPort implements HistoryPort {

    /** The store the revisions are actually read from. */
    private final HistoryPort delegate;

    /** The shared per-revision disclosure transform. */
    private final HistoryDisclosure disclosure;

    /**
     * Creates a disclosing view over the given store.
     *
     * @param delegate                 the store the revisions are read
     *                                 from, never {@code null}.
     * @param fieldDisclosureDecisions the shared disclosure rule, never
     *                                 {@code null}.
     * @param restrictedTypes          the audited entity simple name to
     *                                 the type carrying its field
     *                                 restrictions, never {@code null}.
     */
    public DisclosingHistoryPort(
        final HistoryPort delegate, final FieldDisclosureDecisions fieldDisclosureDecisions,
        final Map<String, Class<?>> restrictedTypes) {

        this.delegate = Objects.requireNonNull(delegate, "delegate");
        this.disclosure = new HistoryDisclosure(fieldDisclosureDecisions, restrictedTypes);
    }

    @Override
    public Page<HistoryRecord> findRevisions(final HistoryQuery query, final PageRequest request) {

        return delegate.findRevisions(query, request).map(disclosure);
    }

    @Override
    public Optional<HistoryRecord> findRevision(final HistoryQuery query) {

        return delegate.findRevision(query).map(disclosure);
    }
}

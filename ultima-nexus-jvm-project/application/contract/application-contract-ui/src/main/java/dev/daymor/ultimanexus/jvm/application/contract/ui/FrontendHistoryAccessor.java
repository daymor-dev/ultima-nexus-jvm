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

package dev.daymor.ultimanexus.jvm.application.contract.ui;

import java.util.List;

import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryRevisionView;

/**
 * The audit-trail read a generated timeline view needs, independent of how
 * the trail is reached.
 *
 * <p>
 * The history peer of {@link FrontendDataAccessor}, and the seam that keeps
 * a timeline view entity-agnostic and the monorepo / multi-repo split
 * clean. A generated {@code {Entity}HistoryView} supplies an accessor whose
 * implementation either reads the in-process disclosing history port (the
 * {@code ServiceBinding} case) or calls the generated typed client's
 * {@code history} method over HTTP (the {@code ClientBinding} case). The
 * base timeline view calls only this read, so it renders the same
 * regardless of the binding.
 * </p>
 *
 * {@snippet :
 *
 * FrontendHistoryAccessor<UUID> accessor
 *     = id -> historyPort.findRevisions(HistoryQuery.of(AuditedRef.of("Order", id.toString())), PageRequest.ofPage(1))
 *         .content()
 *         .stream()
 *         .map(HistoryRevisionView::from)
 *         .toList();
 * }
 *
 * @param  <I> the identifier type of the audited entity
 * @author     Malcolm Rozé
 * @see        FrontendDataAccessor
 * @since      0.9.0
 */
@FunctionalInterface
public interface FrontendHistoryAccessor<I> {

    /**
     * Returns the recorded revisions of one entity, newest first, already
     * disclosed for the caller.
     *
     * @param  id the identifier of the entity whose trail is read, never
     *            {@code null}.
     * @return    the recorded revisions, never {@code null}; empty when the
     *            entity has no recorded history.
     */
    List<HistoryRevisionView> findRevisions(I id);
}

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

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;

/**
 * Rebuilds the field values an entity held at one recorded revision.
 *
 * <p>
 * Under {@link HistoryStrategy#SNAPSHOT} a revision already records the entity's complete field set, so the state at a
 * revision is that revision's own state. Under {@link HistoryStrategy#DIFF} a revision records only the fields that
 * changed, so the state at revision {@code n} is every revision up to {@code n} applied oldest first: a later value of
 * a field replaces an earlier one, and a field no revision up to {@code n} changed keeps the value it was created with.
 * A delete records no state and changes no field.
 * </p>
 *
 * <p>
 * This is what restoring an earlier revision puts back. The replayed record keeps the revision's own number, kind,
 * author and instant, and carries the rebuilt state.
 * </p>
 *
 * {@snippet :
 *
 * Optional<HistoryRecord> third
 *     = HistoryReplay.stateAt(historyPort, AuditedRef.of("Order", orderId, tenant), 3, HistoryStrategy.DIFF);
 * }
 *
 * @author Malcolm Rozé
 * @see    HistoryStrategy
 * @see    HistoryPort
 * @since  0.9.0
 */
public final class HistoryReplay {

    /** How many revisions one page of a diff replay reads. */
    public static final int REPLAY_PAGE_SIZE = 100;

    private HistoryReplay() {

        // Not instantiable
    }

    /**
     * Reads the entity's field values as they stood at the given revision.
     *
     * @param  port     the trail to read, never {@code null}.
     * @param  ref      the audited entity, never {@code null}.
     * @param  revision the revision to rebuild.
     * @param  strategy what each revision of this entity records, never {@code null}.
     * @return          the revision carrying the rebuilt state, or {@link Optional#empty()} when the entity has no such
     *                  recorded revision.
     */
    public static Optional<HistoryRecord> stateAt(
        final HistoryPort port, final AuditedRef ref, final long revision, final HistoryStrategy strategy) {

        Objects.requireNonNull(port, "port");
        Objects.requireNonNull(ref, "ref");
        Objects.requireNonNull(strategy, "strategy");
        final Optional<HistoryRecord> target = port.findRevision(HistoryQuery.ofRevision(ref, revision));

        if (target.isEmpty() || strategy == HistoryStrategy.SNAPSHOT) {

            return target;
        }
        return Optional.of(fold(target.get(), upTo(port, ref, revision)));
    }

    /**
     * Applies the recorded revisions up to the target, oldest first, onto an empty state.
     *
     * <p>
     * Shared by the blocking and the reactive replay so both rebuild a diff trail by the same rule. Revisions newer
     * than the target are ignored, whatever order the trail arrives in.
     * </p>
     *
     * {@snippet :
     *
     * HistoryRecord rebuilt = HistoryReplay.fold(third, trail);
     * }
     *
     * @param  target the revision whose state is rebuilt, never {@code null}.
     * @param  trail  the recorded revisions of the same entity, in any order, never {@code null}.
     * @return        the target revision carrying the rebuilt state.
     */
    public static HistoryRecord fold(final HistoryRecord target, final List<HistoryRecord> trail) {

        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(trail, "trail");
        final List<HistoryRecord> ordered = new ArrayList<>(trail);
        ordered.sort(Comparator.comparingLong(HistoryRecord::revision));
        final Map<String, @Nullable Object> state = new LinkedHashMap<>();

        for (final HistoryRecord recorded: ordered) {

            if (recorded.revision() <= target.revision() && recorded.kind() != EventType.DELETED) {

                state.putAll(recorded.state());
            }
        }
        return new HistoryRecord(target.ref(), target.revision(), target.kind(), target.changedBy(), target.changedAt(),
            state);
    }

    /**
     * Returns whether a newest-first page of a trail has older revisions after it.
     *
     * <p>
     * A trail is read newest first, so the page holding the creating revision is the last one a replay needs, even
     * when the store cannot tell whether more rows follow.
     * </p>
     *
     * {@snippet :
     *
     * boolean more = HistoryReplay.hasOlderPage(page);
     * }
     *
     * @param  page a page of one entity's trail, newest first, never {@code null}.
     * @return      {@code true} when an older page may hold more revisions.
     */
    public static boolean hasOlderPage(final Page<HistoryRecord> page) {

        return page.hasNext() && page.content().stream().noneMatch(recorded -> recorded.revision() == 1);
    }

    private static List<HistoryRecord> upTo(final HistoryPort port, final AuditedRef ref, final long revision) {

        final List<HistoryRecord> trail = new ArrayList<>();
        final HistoryQuery query = HistoryQuery.of(ref);
        long pageNumber = 1;
        boolean more = true;

        while (more) {

            final Page<HistoryRecord> page
                = port.findRevisions(query, PageRequest.ofPage(pageNumber, REPLAY_PAGE_SIZE, false));
            page.content().stream().filter(recorded -> recorded.revision() <= revision).forEach(trail::add);
            more = hasOlderPage(page);
            pageNumber++;
        }
        return trail;
    }
}

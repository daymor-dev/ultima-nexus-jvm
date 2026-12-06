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
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPage;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link HistoryReplay}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HistoryReplayTest {

    /** The audited entity every revision belongs to. */
    private static final AuditedRef REF = AuditedRef.of("Order", "42", null);

    /** The instant every revision is recorded at. */
    private static final Instant AT = Instant.parse("2026-11-13T10:00:00Z");

    /** The reference field name. */
    private static final String REFERENCE = "reference";

    /** The note field name. */
    private static final String NOTE = "note";

    /** A note no later revision changes. */
    private static final String KEPT = "kept";

    /** How many revisions past two full pages the long trail records. */
    private static final int BEYOND_TWO_PAGES = 5;

    @Test
    void shouldReturnTheRevisionOwnStateWhenStrategyIsSnapshot() {

        // Arrange
        final HistoryPort port = trail(List.of(revision(1, EventType.CREATED, Map.of(REFERENCE, "A", NOTE, "x")),
            revision(2, EventType.UPDATED, Map.of(REFERENCE, "B"))));

        // Act
        final Optional<HistoryRecord> state = HistoryReplay.stateAt(port, REF, 2, HistoryStrategy.SNAPSHOT);

        // Assert
        assertThat(state)
            .hasValueSatisfying(found -> assertThat(found.state()).containsExactly(Map.entry(REFERENCE, "B")));
    }

    @Test
    void shouldApplyEveryDiffUpToTheRevisionWhenStrategyIsDiff() {

        // Arrange
        final HistoryPort port = trail(List.of(revision(1, EventType.CREATED, Map.of(REFERENCE, "A", NOTE, "x")),
            revision(2, EventType.UPDATED, Map.of(REFERENCE, "B")), revision(3, EventType.UPDATED, Map.of(NOTE, "y"))));

        // Act
        final Optional<HistoryRecord> state = HistoryReplay.stateAt(port, REF, 2, HistoryStrategy.DIFF);

        // Assert
        assertThat(state).hasValueSatisfying(found -> {

            assertThat(found.revision()).isEqualTo(2);
            assertThat(found.kind()).isEqualTo(EventType.UPDATED);
            assertThat(found.state()).containsEntry(REFERENCE, "B").containsEntry(NOTE, "x");
        });
    }

    @Test
    void shouldReadEveryPageWhenDiffTrailIsLongerThanOnePage() {

        // Arrange
        final List<HistoryRecord> revisions = new ArrayList<>();
        revisions.add(revision(1, EventType.CREATED, Map.of(REFERENCE, "first", NOTE, KEPT)));

        for (int number = 2; number <= HistoryReplay.REPLAY_PAGE_SIZE * 2 + BEYOND_TWO_PAGES; number++) {

            revisions.add(revision(number, EventType.UPDATED, Map.of(REFERENCE, "r" + number)));
        }

        // Act
        final Optional<HistoryRecord> state
            = HistoryReplay.stateAt(trail(revisions), REF, HistoryReplay.REPLAY_PAGE_SIZE + 1, HistoryStrategy.DIFF);

        // Assert
        assertThat(state).hasValueSatisfying(
            found -> assertThat(found.state()).containsEntry(REFERENCE, "r" + (HistoryReplay.REPLAY_PAGE_SIZE + 1))
                .containsEntry(NOTE, KEPT));
    }

    @Test
    void shouldReturnEmptyWhenRevisionWasNeverRecorded() {

        // Arrange
        final HistoryPort port = trail(List.of(revision(1, EventType.CREATED, Map.of(REFERENCE, "A"))));

        // Act
        final Optional<HistoryRecord> state = HistoryReplay.stateAt(port, REF, 9, HistoryStrategy.DIFF);

        // Assert
        assertThat(state).isEmpty();
    }

    @Test
    void shouldIgnoreDeletesAndNewerRevisionsWhenFolding() {

        // Arrange
        final HistoryRecord target = revision(2, EventType.UPDATED, Map.of(NOTE, "y"));

        // Act
        final HistoryRecord folded = HistoryReplay.fold(target,
            List.of(revision(4, EventType.UPDATED, Map.of(REFERENCE, "later")), target,
                revision(1, EventType.CREATED, Map.of(REFERENCE, "A", NOTE, "x")),
                HistoryRecord.of(REF, 3, EventType.DELETED, null, AT)));

        // Assert
        assertThat(folded.state()).containsOnly(Map.entry(REFERENCE, "A"), Map.entry(NOTE, "y"));
    }

    private static HistoryRecord revision(final long number, final EventType kind, final Map<String, Object> state) {

        return HistoryRecord.of(REF, number, kind, "alice", AT, state);
    }

    private static HistoryPort trail(final List<HistoryRecord> revisions) {

        final List<HistoryRecord> newestFirst = new ArrayList<>(revisions);
        newestFirst.sort(Comparator.comparingLong(HistoryRecord::revision).reversed());
        return new HistoryPort() {

            @Override
            public Page<HistoryRecord> findRevisions(final HistoryQuery query, final PageRequest request) {

                final OffsetPageRequest offset = (OffsetPageRequest) request;
                final int from = (int) Math.min(newestFirst.size(), (offset.page() - 1) * offset.size());
                final int to = Math.min(newestFirst.size(), from + offset.size());
                return OffsetPage.of(newestFirst.subList(from, to), request, newestFirst.size());
            }

            @Override
            public Optional<HistoryRecord> findRevision(final HistoryQuery query) {

                return newestFirst.stream().filter(found -> found.revision() == query.revision()).findFirst();
            }
        };
    }
}

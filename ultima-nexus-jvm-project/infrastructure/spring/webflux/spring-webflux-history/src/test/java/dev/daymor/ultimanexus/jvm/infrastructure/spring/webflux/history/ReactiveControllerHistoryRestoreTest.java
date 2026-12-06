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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.history;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.application.contract.history.AuditedRef;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryRecord;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryReplay;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.history.ReactiveHistoryPort;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.history.HistoryRestoreRequests;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.rest.ReactiveControllerFindById;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.rest.ReactiveControllerUpdateById;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willReturn;
import static org.mockito.Mockito.never;

/**
 * Unit tests for {@link ReactiveControllerHistoryRestore}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class ReactiveControllerHistoryRestoreTest {

    /** The identifier of the order the tests restore. */
    private static final Long ID = 42L;

    /** The audited entity's name. */
    private static final String ENTITY = "Order";

    /** The order's trail reference. */
    private static final AuditedRef REF = AuditedRef.of(ENTITY, "42", null);

    /** The instant the revisions are recorded at. */
    private static final Instant AT = Instant.parse("2026-11-13T10:00:00Z");

    /** The restorable reference field. */
    private static final String REFERENCE = "reference";

    /** The restorable note field. */
    private static final String NOTE = "note";

    /** The note the creating revision recorded and no later revision changed. */
    private static final String FIRST_NOTE = "first";

    /** How many revisions past two full pages the long trail records. */
    private static final int BEYOND_TWO_PAGES = 3;

    /** Who recorded every revision. */
    private static final String AUTHOR = "alice";

    /** A revision the trail never recorded. */
    private static final long UNRECORDED = 9L;

    /** The creating revision's number. */
    private static final long CREATING = 1L;

    /** The version the caller last read. */
    private static final String IF_MATCH = "\"3\"";

    /** The restore request builder. */
    @Mock
    private HistoryRestoreRequests restoreRequests;

    /** The entity's read. */
    @Mock
    private ReactiveControllerFindById<Long, Order, Order> reader;

    /** The entity's replace. */
    @Mock
    private ReactiveControllerUpdateById<Long, OrderRequest, Order, Order> writer;

    @Test
    void shouldReplaceWithEveryDiffUpToTheRevisionWhenTrailSpansSeveralPages() {

        // Arrange
        final List<HistoryRecord> revisions = new ArrayList<>();
        revisions.add(revision(1, Map.of(REFERENCE, "r1", NOTE, FIRST_NOTE)));
        final int last = HistoryReplay.REPLAY_PAGE_SIZE * 2 + BEYOND_TWO_PAGES;

        for (int number = 2; number <= last; number++) {

            revisions.add(revision(number, Map.of(REFERENCE, "r" + number)));
        }
        final long target = HistoryReplay.REPLAY_PAGE_SIZE + 1L;
        final Order current = new Order(ID, "now");
        final OrderRequest request = new OrderRequest("r" + target);
        final ResponseEntity<Order> replaced = ResponseEntity.ok(new Order(ID, request.reference()));
        given(reader.findById(ID)).willReturn(Mono.just(ResponseEntity.ok(current)));
        given(restoreRequests.restoredRequest(current,
            HistoryRecord.of(REF, target, EventType.UPDATED, AUTHOR, AT,
                Map.of(REFERENCE, "r" + target, NOTE, FIRST_NOTE)),
            Set.of(REFERENCE, NOTE), Set.of(), OrderRequest.class)).willReturn(request);
        willReturn(Mono.just(replaced)).given(writer).updateById(ID, request, IF_MATCH, null);

        // Act
        final ResponseEntity<?> answer
            = new Controller(trail(revisions), HistoryStrategy.DIFF).restoreRevision("42", target, IF_MATCH, null)
                .block();

        // Assert
        assertThat(answer).isSameAs(replaced);
    }

    @Test
    void shouldAnswerNotFoundWithoutWritingWhenRevisionWasNeverRecorded() {

        // Act
        final ResponseEntity<?> answer
            = new Controller(trail(List.of(revision(1, Map.of(REFERENCE, "r1")))), HistoryStrategy.SNAPSHOT)
                .restoreRevision("42", UNRECORDED, null, null)
                .block();

        // Assert
        assertThat(answer).isNotNull();
        assertThat(answer.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        then(writer).should(never()).updateById(any(), any(), any(), any());
    }

    @Test
    void shouldAnswerTheReadWhenEntityCannotBeReadNow() {

        // Arrange
        final ResponseEntity<Order> gone = ResponseEntity.notFound().build();
        given(reader.findById(ID)).willReturn(Mono.just(gone));

        // Act
        final ResponseEntity<?> answer
            = new Controller(trail(List.of(revision(1, Map.of(REFERENCE, "r1")))), HistoryStrategy.SNAPSHOT)
                .restoreRevision("42", 1, null, null)
                .block();

        // Assert
        assertThat(answer).isSameAs(gone);
        then(writer).should(never()).updateById(any(), any(), any(), any());
    }

    private static HistoryRecord revision(final long number, final Map<String, @Nullable Object> state) {

        final EventType kind;

        if (number == CREATING) {

            kind = EventType.CREATED;
        } else {

            kind = EventType.UPDATED;
        }
        return HistoryRecord.of(REF, number, kind, AUTHOR, AT, state);
    }

    private static ReactiveHistoryPort trail(final List<HistoryRecord> revisions) {

        return new InMemoryReactiveTrail(revisions);
    }

    /**
     * The entity.
     *
     * @param id        the identifier.
     * @param reference the reference.
     */
    record Order(Long id, String reference) implements Identifiable<Long> {

        @Override
        public Long getId() {

            return id;
        }

        @Override
        public int compareTo(final Identifiable<Long> other) {

            return id.compareTo(other.getId());
        }
    }

    /**
     * The entity's replace request.
     *
     * @param reference the reference.
     */
    record OrderRequest(String reference) {

    }

    /** A controller over the test's collaborators. */
    private final class Controller implements ReactiveControllerHistoryRestore<Long, OrderRequest> {

        /** The trail. */
        private final ReactiveHistoryPort port;

        /** What each revision records. */
        private final HistoryStrategy strategy;

        Controller(final ReactiveHistoryPort port, final HistoryStrategy strategy) {

            this.port = port;
            this.strategy = strategy;
        }

        @Override
        public ReactiveHistoryPort getReactiveHistoryPort() {

            return port;
        }

        @Override
        public String historyEntityType() {

            return ENTITY;
        }

        @Override
        public HistoryStrategy historyStrategy() {

            return strategy;
        }

        @Override
        public HistoryRestoreRequests getHistoryRestoreRequests() {

            return restoreRequests;
        }

        @Override
        public ReactiveControllerFindById<Long, ?, ?> restoreReader() {

            return reader;
        }

        @Override
        public ReactiveControllerUpdateById<Long, OrderRequest, ?, ?> restoreWriter() {

            return writer;
        }

        @Override
        public Long restoreIdentifier(final String id) {

            return Long.valueOf(id);
        }

        @Override
        public Set<String> restorableFields() {

            return Set.of(REFERENCE, NOTE);
        }

        @Override
        public Set<String> withheldFields() {

            return Set.of();
        }

        @Override
        public Class<OrderRequest> restoreRequestType() {

            return OrderRequest.class;
        }
    }
}

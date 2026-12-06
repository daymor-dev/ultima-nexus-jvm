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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.service;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.writable.ReactiveWriteGuard;
import dev.daymor.ultimanexus.jvm.application.contract.writable.WriteAttempt;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortExistsById;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortUpdateByIdIf;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReactiveServiceUpdateByIdIfTest {

    /** The identifier of the row every test writes. */
    private static final Integer ID = 7;

    /** The note the service's write preparation sets. */
    private static final String PREPARED = "prepared";

    /** The note a caller sends. */
    private static final String SENT = "sent";

    /** The note of a write that lost the race. */
    private static final String LATE = "late";

    /** The note of a guarded write. */
    private static final String GUARDED = "guarded";

    /** The property the field writes name. */
    private static final String NOTE_FIELD = "note";

    /** The condition: the row is not spent yet. */
    private static final FilterRequest UNSPENT = FilterRequest.of(FilterCriterion.of("spentAt", Operator.IS_NULL));

    @Test
    void shouldHandConditionAndPreparedModelToStore() {

        // Arrange
        final RecordingPort port = new RecordingPort(true);
        final PlainService service = new PlainService(port, List.of());

        // Act
        final Row written = ReactorFlow.toMono(service.updateByIdIf(ID, UNSPENT, new Row(ID, SENT, null))).block();

        // Assert
        assertThat(port.expected).as("the condition reaches the store's statement unchanged").containsExactly(UNSPENT);
        assertThat(written).as("the server-owned values are prepared exactly as for a replacement")
            .extracting(Row::note)
            .isEqualTo(PREPARED);
    }

    @Test
    void shouldCompleteEmptyWhenStoreMatchesNoRow() {

        // Arrange
        final PlainService service = new PlainService(new RecordingPort(false), List.of());

        // Act
        final Row written = ReactorFlow.toMono(service.updateByIdIf(ID, UNSPENT, new Row(ID, LATE, null))).block();

        // Assert
        assertThat(written).as("a caller that lost the race gets nothing, not the winner's row").isNull();
    }

    @Test
    void shouldConsultWriteGuardsAsUpdateBeforeWriting() {

        // Arrange
        final List<WriteAttempt<Integer, Row>> seen = new CopyOnWriteArrayList<>();
        final ReactiveWriteGuard<Integer, Row> guard
            = attempt -> ReactorFlow.toFlow(Mono.fromRunnable(() -> seen.add(attempt)));
        final PlainService service = new PlainService(new RecordingPort(true), List.of(guard));

        // Act
        ReactorFlow.toMono(service.updateByIdIf(ID, UNSPENT, new Row(ID, GUARDED, null))).block();

        // Assert
        assertThat(seen).as("a guard vetoing replacements must not be bypassed by a conditional one")
            .singleElement()
            .isInstanceOf(WriteAttempt.Update.class);
    }

    @Test
    void shouldHandOnlyTheNamedFieldsAndConditionToStoreWhenWritingByFieldName() {

        // Arrange
        final RecordingPort port = new RecordingPort(true);
        final PlainService service = new PlainService(port, List.of());
        final Row sent = new Row(ID, SENT, null);

        // Act
        final Row written
            = ReactorFlow.toMono(service.updateFieldsByIdIf(ID, UNSPENT, sent, Set.of(NOTE_FIELD))).block();

        // Assert
        assertThat(port.fields).as("only the named fields reach the statement").containsExactly(Set.of(NOTE_FIELD));
        assertThat(port.expected).containsExactly(UNSPENT);
        assertThat(written).as("a partial write is not a replacement, so nothing is prepared over it").isSameAs(sent);
    }

    @Test
    void shouldCompleteEmptyWhenStoreMatchesNoRowForFieldWrite() {

        // Arrange
        final PlainService service = new PlainService(new RecordingPort(false), List.of());

        // Act
        final Row written
            = ReactorFlow.toMono(service.updateFieldsByIdIf(ID, UNSPENT, new Row(ID, LATE, null), Set.of(NOTE_FIELD)))
                .block();

        // Assert
        assertThat(written).isNull();
    }

    @Test
    void shouldConsultWriteGuardsAsUpdateBeforeWritingFields() {

        // Arrange
        final List<WriteAttempt<Integer, Row>> seen = new CopyOnWriteArrayList<>();
        final ReactiveWriteGuard<Integer, Row> guard
            = attempt -> ReactorFlow.toFlow(Mono.fromRunnable(() -> seen.add(attempt)));
        final PlainService service = new PlainService(new RecordingPort(true), List.of(guard));

        // Act
        ReactorFlow.toMono(service.updateFieldsByIdIf(ID, UNSPENT, new Row(ID, GUARDED, null), Set.of(NOTE_FIELD)))
            .block();

        // Assert
        assertThat(seen).singleElement().isInstanceOf(WriteAttempt.Update.class);
    }

    @Test
    void shouldFailWithoutReachingStoreWhenFieldWriteNamesServerOwnedField() {

        // Arrange
        final RecordingPort port = new RecordingPort(true);
        final Row sent = new Row(ID, SENT, null);

        // Act / Assert
        assertThatThrownBy(() -> ReactorFlow
            .toMono(new ServerOwnedService(port).updateFieldsByIdIf(ID, UNSPENT, sent, Set.of(NOTE_FIELD)))
            .block()).isInstanceOf(InvalidInputException.class);
        assertThat(port.fields).as("a refused selection never reaches the store").isEmpty();
    }

    @Test
    void shouldAnswerAbsentWithoutReachingStoreForRowHiddenFromTheCallerWhenTheReplacementCarriesAnotherId() {

        final RecordingPort port = new RecordingPort(true);
        final Row sent = new Row(ID + 1, SENT, null);

        assertThat(ReactorFlow.toFlux(new PlainService(port, List.of(), false).updateByIdIf(ID, UNSPENT, sent))
            .collectList()
            .block()).isEmpty();
        assertThat(port.expected).as("the store is never asked").isEmpty();
    }

    @Test
    void shouldRefuseTheOtherIdForRowTheCallerCanSee() {

        final RecordingPort port = new RecordingPort(true);
        final PlainService plain = new PlainService(port, List.of());

        assertThatThrownBy(
            () -> ReactorFlow.toMono(plain.updateByIdIf(ID, UNSPENT, new Row(ID + 1, SENT, null))).block())
            .isInstanceOf(InvalidInputException.class);
        assertThat(port.expected).isEmpty();
    }

    @Test
    void shouldFailWhenFieldWriteNamesNoField() {

        // Arrange
        final RecordingPort port = new RecordingPort(true);
        final PlainService service = new PlainService(port, List.of());
        final Row sent = new Row(ID, SENT, null);

        // Act / Assert
        assertThatThrownBy(() -> ReactorFlow.toMono(service.updateFieldsByIdIf(ID, UNSPENT, sent, Set.of())).block())
            .isInstanceOf(InvalidInputException.class);
        assertThat(port.fields).isEmpty();
    }

    /**
     * A store that records the condition and answers as if the row matched,
     * or not.
     */
    private static final class RecordingPort implements ReactiveOutputPortUpdateByIdIf<Integer, Row> {

        /** The conditions the store was handed. */
        private final List<FilterRequest> expected = new CopyOnWriteArrayList<>();

        /** The field selections the store was handed. */
        private final List<Set<String>> fields = new CopyOnWriteArrayList<>();

        /** Whether the store answers as if the row matched. */
        private final boolean matches;

        RecordingPort(final boolean rowMatches) {

            this.matches = rowMatches;
        }

        @Override
        public Flow.Publisher<Row> updateByIdIf(final Integer id, final FilterRequest condition, final Row model) {

            expected.add(condition);

            if (matches) {

                return ReactorFlow.toFlow(Mono.just(model));
            }

            return ReactorFlow.toFlow(Mono.empty());
        }

        @Override
        public Flow.Publisher<Row> updateFieldsByIdIf(
            final Integer id, final FilterRequest condition, final Row model, final Set<String> selected) {

            expected.add(condition);
            fields.add(selected);

            if (matches) {

                return ReactorFlow.toFlow(Mono.just(model));
            }

            return ReactorFlow.toFlow(Mono.empty());
        }
    }

    /**
     * An unowned service whose preparation stamps a server-owned value.
     *
     * @param port    the store.
     * @param guards  the write guards.
     * @param visible whether the addressed row is visible to the caller.
     */
    private record PlainService(
        ReactiveOutputPortUpdateByIdIf<Integer, Row> port, List<ReactiveWriteGuard<Integer, Row>> guards,
        boolean visible) implements ReactiveServiceUpdateByIdIf<Integer, Row> {

        PlainService(
            final ReactiveOutputPortUpdateByIdIf<Integer, Row> port,
            final List<ReactiveWriteGuard<Integer, Row>> guards) {

            this(port, guards, true);
        }

        @Override
        public ReactiveOutputPortExistsById<Integer> getReactiveOutputPortExistsById() {

            return id -> ReactorFlow.toFlow(Mono.just(visible));
        }

        @Override
        public ReactiveOutputPortUpdateByIdIf<Integer, Row> getReactiveOutputPortUpdateByIdIf() {

            return port;
        }

        @Override
        public List<ReactiveWriteGuard<Integer, Row>> getReactiveWriteGuards() {

            return guards;
        }

        @Override
        public Flow.Publisher<Row> prepareUpdate(final Integer id, final Row model) {

            return ReactorFlow.toFlow(Mono.just(new Row(model.id(), PREPARED, model.owner())));
        }

        @Override
        public ReactiveWriteTransaction getWriteTransaction() {

            return new ReactiveWriteTransaction(null);
        }
    }

    /**
     * A service whose {@code note} is written by the server only.
     *
     * @param port the store.
     */
    private record ServerOwnedService(ReactiveOutputPortUpdateByIdIf<Integer, Row> port)
        implements ReactiveServiceUpdateByIdIf<Integer, Row> {

        @Override
        public ReactiveOutputPortExistsById<Integer> getReactiveOutputPortExistsById() {

            return id -> ReactorFlow.toFlow(Mono.just(true));
        }

        @Override
        public ReactiveOutputPortUpdateByIdIf<Integer, Row> getReactiveOutputPortUpdateByIdIf() {

            return port;
        }

        @Override
        public Set<String> serverOwnedFields() {

            return Set.of(NOTE_FIELD);
        }

        @Override
        public ReactiveWriteTransaction getWriteTransaction() {

            return new ReactiveWriteTransaction(null);
        }
    }

    /**
     * A row with an identifier, a note and an optional owner.
     *
     * @param id    the identifier.
     * @param note  what the write says.
     * @param owner the owner, or {@code null} for a shared row.
     */
    private record Row(Integer id, String note, @Nullable String owner) implements Identifiable<Integer> {

        @Override
        public Integer getId() {

            return id;
        }
    }
}

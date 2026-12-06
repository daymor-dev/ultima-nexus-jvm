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

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Flow;
import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.exception.PreconditionFailedException;
import dev.daymor.ultimanexus.jvm.application.exception.PreconditionNotSupportedException;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortExistsById;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortFindById;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortUpdateById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests the update-by-id of the reactive services under a conditional request (RFC 9110 section 13.1.4): the stored
 * row is loaded and tested before the write, so a stale {@code If-Unmodified-Since} writes nothing.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveServiceUpdateByIdPreconditionTest {

    /** The identifier of the row every test writes. */
    private static final Integer ID = 7;

    /** The instant the stored row was last modified. */
    private static final Instant STORED_AT = Instant.parse("2025-06-01T12:00:00Z");

    /** The note of the stored row. */
    private static final String STORED = "stored";

    /** The note a caller sends. */
    private static final String SENT = "sent";

    /** A precondition that holds while the stored row is not newer than the caller's copy. */
    private static final Predicate<VersionSnapshot> NOT_NEWER
        = snapshot -> !snapshot.lastModifiedAt().isAfter(STORED_AT);

    /** A precondition the stored row cannot satisfy. */
    private static final Predicate<VersionSnapshot> NEVER = snapshot -> false;

    @Test
    void shouldWriteWhenThePreconditionHoldsForTheStoredRow() {

        final Store store = new Store(true);

        final Row written = ReactorFlow.toMono(
            new PlainService(store).updateById(OwnershipScope.closed(), ID, new Row(ID, SENT, null, null), NOT_NEWER))
            .block();

        assertThat(written).isNotNull();
        assertThat(store.writes).as("the row is written once, after the check").hasSize(1);
    }

    @Test
    void shouldSignalPreconditionFailedAndWriteNothingWhenThePreconditionRejectsTheStoredRow() {

        final Store store = new Store(true);
        final PlainService service = new PlainService(store);

        assertThatThrownBy(() -> ReactorFlow
            .toMono(service.updateById(OwnershipScope.closed(), ID, new Row(ID, SENT, null, null), NEVER))
            .block()).isInstanceOf(PreconditionFailedException.class);
        assertThat(store.writes).as("a stale request must leave the row alone").isEmpty();
    }

    @Test
    void shouldSignalNotFoundWhenTheIdAddressesNoRow() {

        final Store store = new Store(false);
        final PlainService service = new PlainService(store);

        assertThatThrownBy(() -> ReactorFlow
            .toMono(service.updateById(OwnershipScope.closed(), ID, new Row(ID, SENT, null, null), NOT_NEWER))
            .block()).isInstanceOf(NotFoundException.class);
        assertThat(store.writes).isEmpty();
    }

    @Test
    void shouldSignalTypedRefusalWhenTheStoreHasNoReadPort() {

        final Store store = new Store(true);
        final ReadlessService service = new ReadlessService(store);

        assertThatThrownBy(() -> ReactorFlow
            .toMono(service.updateById(OwnershipScope.closed(), ID, new Row(ID, SENT, null, null), NOT_NEWER))
            .block()).isInstanceOf(PreconditionNotSupportedException.class)
            .hasMessageContaining("Row")
            .hasMessageNotContaining("ReadlessService");
        assertThat(store.writes).as("a refused conditional write writes nothing").isEmpty();
    }

    @Test
    void shouldStillWriteUnconditionallyWhenTheStoreHasNoReadPort() {

        final Store store = new Store(true);

        ReactorFlow.toMono(new ReadlessService(store).updateById(ID, new Row(ID, SENT, null, null))).block();

        assertThat(store.writes).hasSize(1);
    }

    @Test
    void shouldRefuseAndWriteNothingWhenTheBodyCarriesAnotherId() {

        final Store store = new Store(true);
        final PlainService service = new PlainService(store);

        assertThatThrownBy(() -> ReactorFlow.toMono(service.updateById(ID, new Row(ID + 1, SENT, null, null))).block())
            .isInstanceOf(InvalidInputException.class)
            .hasMessageContaining("different ID");
        assertThat(store.writes).as("a body naming another resource writes nothing").isEmpty();
    }

    @Test
    void shouldAnswerNotFoundNotInvalidInputForRowTheCallerCannotReachWhenTheBodyCarriesAnotherId() {

        final Store store = new Store(false);
        final PlainService service = new PlainService(store);

        assertThatThrownBy(() -> ReactorFlow.toMono(service.updateById(ID, new Row(ID + 1, SENT, null, null))).block())
            .isInstanceOf(NotFoundException.class);
        assertThat(store.writes).isEmpty();
    }

    @Test
    void shouldWriteTheAddressedRowWhenTheBodyOmitsItsId() {

        final Store store = new Store(true);

        ReactorFlow.toMono(new PlainService(store).updateById(ID, new Row(null, SENT, null, null))).block();

        assertThat(store.writes).hasSize(1);
    }

    /** An unowned store that holds the row, or none, and records the writes. */
    private static final class Store
        implements ReactiveOutputPortFindById<Integer, Row>, ReactiveOutputPortUpdateById<Integer, Row>,
        ReactiveOutputPortExistsById<Integer> {

        /** The rows written. */
        private final List<Row> writes = new CopyOnWriteArrayList<>();

        /** Whether the store holds the row. */
        private final boolean present;

        Store(final boolean holdsRow) {

            this.present = holdsRow;
        }

        @Override
        public Flow.Publisher<Row> findById(final Integer id) {

            if (present) {

                return ReactorFlow.toFlow(Mono.just(new Row(id, STORED, STORED_AT, null)));
            }
            return ReactorFlow.toFlow(Mono.empty());
        }

        @Override
        public Flow.Publisher<Row> updateById(final Integer id, final Row model) {

            writes.add(model);

            return ReactorFlow.toFlow(Mono.just(model));
        }

        @Override
        public Flow.Publisher<Boolean> existsById(final Integer id) {

            return ReactorFlow.toFlow(Mono.just(present));
        }
    }

    /**
     * An unowned service over the store, reading the audit instant as the snapshot.
     *
     * @param store the store.
     */
    private record PlainService(Store store) implements ReactiveServiceUpdateById<Integer, Row> {

        @Override
        public ReactiveOutputPortUpdateById<Integer, Row> getReactiveOutputPortUpdateById() {

            return store;
        }

        @Override
        public ReactiveOutputPortExistsById<Integer> getReactiveOutputPortExistsById() {

            return store;
        }

        @Override
        public ReactiveOutputPortFindById<Integer, Row> getReactiveOutputPortFindById() {

            return store;
        }

        @Override
        public Class<Row> getModelClass() {

            return Row.class;
        }

        @Override
        public VersionSnapshot versionSnapshotOf(final Row model) {

            return new VersionSnapshot(null, model.modifiedAt());
        }

        @Override
        public ReactiveWriteTransaction getWriteTransaction() {

            return new ReactiveWriteTransaction(null);
        }
    }

    /**
     * An unowned service over a store with no read port, as a messaging output adapter is.
     *
     * @param store the store, written but never read back.
     */
    private record ReadlessService(Store store) implements ReactiveServiceUpdateById<Integer, Row> {

        @Override
        public ReactiveOutputPortUpdateById<Integer, Row> getReactiveOutputPortUpdateById() {

            return store;
        }

        @Override
        public ReactiveOutputPortExistsById<Integer> getReactiveOutputPortExistsById() {

            return store;
        }

        @Override
        public Class<Row> getModelClass() {

            return Row.class;
        }

        @Override
        public ReactiveWriteTransaction getWriteTransaction() {

            return new ReactiveWriteTransaction(null);
        }
    }

    /**
     * A row with an identifier, a note, a last-modified instant and an optional owner.
     *
     * @param id         the identifier.
     * @param note       what the write says.
     * @param modifiedAt when the stored row was last modified, or {@code null} for a request body.
     * @param owner      the owner, or {@code null} for a shared row.
     */
    private record Row(Integer id, String note, @Nullable Instant modifiedAt, @Nullable String owner)
        implements Identifiable<Integer> {

        @Override
        public Integer getId() {

            return id;
        }
    }
}

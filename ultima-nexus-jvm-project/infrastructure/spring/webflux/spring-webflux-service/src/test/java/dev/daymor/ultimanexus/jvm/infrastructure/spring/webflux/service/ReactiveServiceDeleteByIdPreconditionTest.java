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
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.exception.PreconditionFailedException;
import dev.daymor.ultimanexus.jvm.application.exception.PreconditionNotSupportedException;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortDeleteById;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortExistsById;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortFindById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests the delete-by-id of the reactive services under a conditional request (RFC 9110 section 13.1): the stored row
 * is loaded and tested before the delete, so a stale {@code If-Match} or {@code If-Unmodified-Since} deletes nothing,
 * an unknown id is not found, and a store with no read port refuses with a typed error.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveServiceDeleteByIdPreconditionTest {

    /** The identifier of the row every test deletes. */
    private static final Integer ID = 7;

    /** The version of the stored row. */
    private static final long STORED_VERSION = 5L;

    /** The instant the stored row was last modified. */
    private static final Instant STORED_AT = Instant.parse("2025-06-01T12:00:00Z");

    /** A precondition that holds while the stored row is at the version the caller read. */
    private static final Predicate<VersionSnapshot> AT_VERSION = snapshot -> snapshot.version() == STORED_VERSION;

    /** A precondition the stored row cannot satisfy. */
    private static final Predicate<VersionSnapshot> NEVER = snapshot -> false;

    @Test
    void shouldDeleteWhenThePreconditionHoldsForTheStoredRow() {

        final Store store = new Store(true);

        ReactorFlow.toMono(new PlainService(store).deleteById(OwnershipScope.closed(), ID, AT_VERSION)).block();

        assertThat(store.deletes).as("the row is deleted once, after the check").containsExactly(ID);
    }

    @Test
    void shouldSignalPreconditionFailedAndDeleteNothingWhenThePreconditionRejectsTheStoredRow() {

        final Store store = new Store(true);
        final PlainService service = new PlainService(store);

        assertThatThrownBy(() -> ReactorFlow.toMono(service.deleteById(OwnershipScope.closed(), ID, NEVER)).block())
            .isInstanceOf(PreconditionFailedException.class);
        assertThat(store.deletes).as("a stale request must leave the row alone").isEmpty();
    }

    @Test
    void shouldSignalNotFoundWhenTheIdAddressesNoRow() {

        final Store store = new Store(false);
        final PlainService service = new PlainService(store);

        assertThatThrownBy(
            () -> ReactorFlow.toMono(service.deleteById(OwnershipScope.closed(), ID, AT_VERSION)).block())
            .isInstanceOf(NotFoundException.class);
        assertThat(store.deletes).isEmpty();
    }

    @Test
    void shouldSignalTypedRefusalWhenTheStoreHasNoReadPort() {

        final Store store = new Store(true);
        final ReadlessService service = new ReadlessService(store);

        assertThatThrownBy(
            () -> ReactorFlow.toMono(service.deleteById(OwnershipScope.closed(), ID, AT_VERSION)).block())
            .isInstanceOf(PreconditionNotSupportedException.class)
            .hasMessageContaining("Row")
            .hasMessageNotContaining("ReadlessService");
        assertThat(store.deletes).as("a refused conditional delete deletes nothing").isEmpty();
    }

    @Test
    void shouldStillDeleteUnconditionallyWhenTheStoreHasNoReadPort() {

        final Store store = new Store(true);

        ReactorFlow.toMono(new ReadlessService(store).deleteById(ID)).block();

        assertThat(store.deletes).containsExactly(ID);
    }

    // A decoration of deleteById (an event published after the delete, say) must reach the conditional delete too.
    @Test
    void shouldRunTheServicesOwnDeleteWhenThePreconditionHolds() {

        final Store store = new Store(true);
        final DecoratedService service = new DecoratedService(new PlainService(store));

        ReactorFlow.toMono(service.deleteById(OwnershipScope.closed(), ID, AT_VERSION)).block();

        assertThat(service.decorated).as("the conditional delete went through the decorated deleteById").hasValue(1);
        assertThat(store.deletes).containsExactly(ID);
    }

    /** An unowned store that holds the row, or none, and records the deletes. */
    private static final class Store
        implements ReactiveOutputPortFindById<Integer, Row>, ReactiveOutputPortDeleteById<Integer>,
        ReactiveOutputPortExistsById<Integer> {

        /** The ids deleted. */
        private final List<Integer> deletes = new CopyOnWriteArrayList<>();

        /** Whether the store holds the row. */
        private final boolean present;

        Store(final boolean holdsRow) {

            this.present = holdsRow;
        }

        @Override
        public Flow.Publisher<Row> findById(final Integer id) {

            if (present) {

                return ReactorFlow.toFlow(Mono.just(new Row(id, STORED_VERSION, STORED_AT)));
            }
            return ReactorFlow.toFlow(Mono.empty());
        }

        @Override
        public Flow.Publisher<Void> deleteById(final Integer id) {

            deletes.add(id);

            return ReactorFlow.toFlow(Mono.empty());
        }

        @Override
        public Flow.Publisher<Boolean> existsById(final Integer id) {

            return ReactorFlow.toFlow(Mono.just(present));
        }
    }

    /**
     * An unowned service over a store that can be read back.
     *
     * @param store the store.
     */
    private record PlainService(Store store) implements ReactiveServiceDeleteById<Integer, Row> {

        @Override
        public ReactiveOutputPortDeleteById<Integer> getReactiveOutputPortDeleteById() {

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

            return new VersionSnapshot(model.version(), model.modifiedAt());
        }

        @Override
        public ReactiveWriteTransaction getWriteTransaction() {

            return new ReactiveWriteTransaction(null);
        }
    }

    /**
     * A service whose plain delete is decorated, as the event weave of the generated service does.
     *
     * @param delegate  the service whose ports it uses.
     * @param decorated how many times the decorated delete ran.
     */
    private record DecoratedService(PlainService delegate, AtomicInteger decorated)
        implements ReactiveServiceDeleteById<Integer, Row> {

        DecoratedService(final PlainService plain) {

            this(plain, new AtomicInteger());
        }

        @Override
        public ReactiveOutputPortDeleteById<Integer> getReactiveOutputPortDeleteById() {

            return delegate.getReactiveOutputPortDeleteById();
        }

        @Override
        public ReactiveOutputPortExistsById<Integer> getReactiveOutputPortExistsById() {

            return delegate.getReactiveOutputPortExistsById();
        }

        @Override
        public ReactiveOutputPortFindById<Integer, Row> getReactiveOutputPortFindById() {

            return delegate.getReactiveOutputPortFindById();
        }

        @Override
        public Class<Row> getModelClass() {

            return Row.class;
        }

        @Override
        public VersionSnapshot versionSnapshotOf(final Row model) {

            return delegate.versionSnapshotOf(model);
        }

        @Override
        public ReactiveWriteTransaction getWriteTransaction() {

            return delegate.getWriteTransaction();
        }

        @Override
        public Flow.Publisher<Void> deleteById(final Integer id) {

            decorated.incrementAndGet();

            return ReactiveServiceDeleteById.super.deleteById(id);
        }
    }

    /**
     * An unowned service over a store with no read port, as a messaging output adapter is.
     *
     * @param store the store, written but never read back.
     */
    private record ReadlessService(Store store) implements ReactiveServiceDeleteById<Integer, Row> {

        @Override
        public ReactiveOutputPortDeleteById<Integer> getReactiveOutputPortDeleteById() {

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
     * A row with an identifier, a version and a last-modified instant.
     *
     * @param id         the identifier.
     * @param version    the optimistic-lock version.
     * @param modifiedAt when the row was last modified.
     */
    private record Row(Integer id, @Nullable Long version, @Nullable Instant modifiedAt)
        implements Identifiable<Integer> {

        @Override
        public Integer getId() {

            return id;
        }
    }
}

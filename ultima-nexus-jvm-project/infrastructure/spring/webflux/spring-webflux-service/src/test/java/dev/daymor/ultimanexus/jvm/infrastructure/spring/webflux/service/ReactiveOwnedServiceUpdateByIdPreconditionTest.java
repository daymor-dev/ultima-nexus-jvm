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
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.exception.PreconditionFailedException;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortFindByIdOwned;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortWriteByIdOwned;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.security.reactive.ReactiveOwnershipScopeSource;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.security.reactive.ReactiveScopeResolver;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests the owned update-by-id of the reactive services under a conditional request (RFC 9110 section 13.1.4): the
 * stored row is loaded through the scope the write uses, so a row the caller may not change is absent to the check
 * too.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveOwnedServiceUpdateByIdPreconditionTest {

    /** The owner property. */
    private static final String OWNER = "owner";

    /** The identifier of the row every test writes. */
    private static final Integer ID = 7;

    /** An identifier other than the addressed one. */
    private static final Integer OTHER_ID = 8;

    /** The subject owning the row. */
    private static final String ALICE = "alice";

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
    void shouldLoadAndWriteThroughTheWritableScopeWhenOwned() {

        final OwnedStore store = new OwnedStore();
        final OwnershipScope scope = OwnershipScope.ownedAndShared(ALICE);

        ReactorFlow.toMono(new OwnedService(store).updateById(scope, ID, new Row(ID, SENT, null, null), NOT_NEWER))
            .block();

        assertThat(store.loadScopes).as("the check sees the rows the write may change, no more")
            .containsExactly(scope.writable());
        assertThat(store.writeScopes).containsExactly(scope.writable());
    }

    @Test
    void shouldWriteNothingWhenTheOwnedPreconditionRejectsTheStoredRow() {

        final OwnedStore store = new OwnedStore();
        final OwnedService service = new OwnedService(store);
        final OwnershipScope scope = OwnershipScope.ownedAndShared(ALICE);

        assertThatThrownBy(
            () -> ReactorFlow.toMono(service.updateById(scope, ID, new Row(ID, SENT, null, null), NEVER)).block())
            .isInstanceOf(PreconditionFailedException.class);
        assertThat(store.writeScopes).isEmpty();
    }

    @Test
    void shouldLoadAndDeleteThroughTheWritableScopeWhenTheDeletePreconditionHolds() {

        final OwnedStore store = new OwnedStore();
        final OwnershipScope scope = OwnershipScope.ownedAndShared(ALICE);

        ReactorFlow.toMono(new OwnedService(store).deleteById(scope, ID, NOT_NEWER)).block();

        assertThat(store.loadScopes).as("the check sees the rows the delete may remove, no more")
            .containsExactly(scope.writable());
        assertThat(store.deleteScopes).containsExactly(scope.writable());
    }

    @Test
    void shouldDeleteNothingWhenTheOwnedDeletePreconditionRejectsTheStoredRow() {

        final OwnedStore store = new OwnedStore();
        final OwnedService service = new OwnedService(store);
        final OwnershipScope scope = OwnershipScope.ownedAndShared(ALICE);

        assertThatThrownBy(() -> ReactorFlow.toMono(service.deleteById(scope, ID, NEVER)).block())
            .isInstanceOf(PreconditionFailedException.class);
        assertThat(store.deleteScopes).isEmpty();
    }

    @Test
    void shouldSignalNotFoundForRowOutsideTheWritableScopeWhenDeleting() {

        final OwnedStore store = new OwnedStore();
        store.hidden = true;
        final OwnedService service = new OwnedService(store);

        assertThatThrownBy(
            () -> ReactorFlow.toMono(service.deleteById(OwnershipScope.ownedAndShared(ALICE), ID, NOT_NEWER)).block())
            .isInstanceOf(NotFoundException.class);
        assertThat(store.deleteScopes).isEmpty();
    }

    @Test
    void shouldAnswerNotFoundNotInvalidInputForRowOutsideTheWritableScopeWhenTheBodyCarriesAnotherId() {

        final OwnedStore store = new OwnedStore();
        store.hidden = true;
        final OwnedService service = new OwnedService(store);
        final OwnershipScope scope = OwnershipScope.ownedAndShared(ALICE);

        assertThatThrownBy(
            () -> ReactorFlow.toMono(service.updateById(scope, ID, new Row(OTHER_ID, SENT, null, null))).block())
            .isInstanceOf(NotFoundException.class);
        assertThat(store.writeScopes).isEmpty();
    }

    @Test
    void shouldRefuseTheOtherIdOfTheBodyForRowInsideTheWritableScope() {

        final OwnedStore store = new OwnedStore();
        final OwnedService service = new OwnedService(store);
        final OwnershipScope scope = OwnershipScope.ownedAndShared(ALICE);

        assertThatThrownBy(
            () -> ReactorFlow.toMono(service.updateById(scope, ID, new Row(OTHER_ID, SENT, null, null))).block())
            .isInstanceOf(InvalidInputException.class);
        assertThat(store.writeScopes).isEmpty();
    }

    /** An owned store that records the scope of the load and of the write. */
    private static final class OwnedStore
        implements ReactiveOutputPortFindByIdOwned<Integer, Row>, ReactiveOutputPortWriteByIdOwned<Integer, Row> {

        /** The scopes the load was handed. */
        private final List<OwnershipScope> loadScopes = new CopyOnWriteArrayList<>();

        /** The scopes the write was handed. */
        private final List<OwnershipScope> writeScopes = new CopyOnWriteArrayList<>();

        /** The scopes the delete was handed. */
        private final List<OwnershipScope> deleteScopes = new CopyOnWriteArrayList<>();

        /** Whether the row lies outside every scope: the load finds nothing. */
        private boolean hidden;

        @Override
        public Flow.Publisher<Row> findById(final OwnershipScope scope, final Integer id) {

            loadScopes.add(scope);

            if (hidden) {

                return ReactorFlow.toFlow(Mono.empty());
            }
            return ReactorFlow.toFlow(Mono.just(new Row(id, STORED, STORED_AT, ALICE)));
        }

        @Override
        public Flow.Publisher<Row> updateById(final OwnershipScope scope, final Integer id, final Row model) {

            writeScopes.add(scope);

            return ReactorFlow.toFlow(Mono.just(model));
        }

        @Override
        public Flow.Publisher<Void> deleteById(final OwnershipScope scope, final Integer id) {

            deleteScopes.add(scope);

            return ReactorFlow.toFlow(Mono.empty());
        }

        @Override
        public Flow.Publisher<Boolean> existsById(final OwnershipScope scope, final Integer id) {

            return ReactorFlow.toFlow(Mono.just(true));
        }
    }

    /**
     * An owned service over the owned store.
     *
     * @param store the store.
     */
    private record OwnedService(OwnedStore store)
        implements ReactiveServiceWriteByIdOwned<Integer, Row>, ReactiveServiceOwnerClaims<Row> {

        @Override
        public ReactiveOutputPortWriteByIdOwned<Integer, Row> getReactiveOutputPortWriteByIdOwned() {

            return store;
        }

        @Override
        public ReactiveOutputPortFindByIdOwned<Integer, Row> getReactiveOutputPortFindByIdOwned() {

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
        public ReactiveScopeResolver getOwnershipScopeResolver() {

            return new ReactiveOwnershipScopeSource();
        }

        @Override
        public OwnershipPolicy getOwnershipPolicy() {

            return OwnershipPolicy.direct(OWNER, OWNER, List.of(), true, "");
        }

        @Override
        public @Nullable Object ownerOf(final Row model) {

            return model.owner();
        }

        @Override
        public Row withOwner(final Row model, final Object owner) {

            return new Row(model.id(), model.note(), model.modifiedAt(), (String) owner);
        }

        @Override
        public String getModelName() {

            return "Row";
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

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
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortExistsById;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortUpdateByIdIfOwned;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.security.reactive.ReactiveOwnershipScopeSource;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.security.reactive.ReactiveScopeResolver;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ReactiveServiceUpdateByIdIfOwned}: the conditional replace joins the writable scope, claims the
 * row for the caller, and refuses a body naming another id only for a row the caller can reach.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveOwnedServiceUpdateByIdIfTest {

    /** The owner property. */
    private static final String OWNER = "owner";

    /** The identifier of the row every test writes. */
    private static final Integer ID = 7;

    /** The subject owning the row. */
    private static final String ALICE = "alice";

    /** The note a caller sends. */
    private static final String SENT = "sent";

    /** The note of an owned write. */
    private static final String MINE = "mine";

    /** The note of a write stating no scope. */
    private static final String ANYONE = "anyone";

    /** The property the field writes name. */
    private static final String NOTE_FIELD = "note";

    /** The condition: the row is not spent yet. */
    private static final FilterRequest UNSPENT = FilterRequest.of(FilterCriterion.of("spentAt", Operator.IS_NULL));

    @Test
    void shouldJoinWritableScopeAndClaimRowWhenOwned() {

        // Arrange
        final OwnedPort port = new OwnedPort();
        final OwnershipScope scope = OwnershipScope.ownedAndShared(ALICE);

        // Act
        ReactorFlow.toMono(new OwnedService(port).updateByIdIf(scope, ID, UNSPENT, new Row(ID, MINE, null))).block();

        // Assert
        assertThat(port.scopes).as("the store narrows on the part of the scope the caller may write")
            .containsExactly(scope.writable());
        assertThat(port.models).as("an owner-less replacement is claimed for the caller, as an owned update is")
            .extracting(Row::owner)
            .containsExactly(ALICE);
    }

    @Test
    void shouldDenyRatherThanWidenWhenOwnedWriteStatesNoScope() {

        // Arrange
        final OwnedPort port = new OwnedPort();

        // Act
        ReactorFlow.toMono(new OwnedService(port).updateByIdIf(ID, UNSPENT, new Row(ID, ANYONE, null))).block();

        // Assert
        assertThat(port.scopes).as("a call site passing no scope reaches no row")
            .containsExactly(OwnershipScope.closed());
    }

    @Test
    void shouldJoinWritableScopeAndClaimRowWhenOwnedFieldWrite() {

        // Arrange
        final OwnedPort port = new OwnedPort();
        final OwnershipScope scope = OwnershipScope.ownedAndShared(ALICE);

        // Act
        ReactorFlow.toMono(
            new OwnedService(port).updateFieldsByIdIf(scope, ID, UNSPENT, new Row(ID, MINE, null), Set.of(NOTE_FIELD)))
            .block();

        // Assert
        assertThat(port.scopes).containsExactly(scope.writable());
        assertThat(port.fields).containsExactly(Set.of(NOTE_FIELD));
        assertThat(port.models).extracting(Row::owner).containsExactly(ALICE);
    }

    @Test
    void shouldDenyRatherThanWidenWhenOwnedFieldWriteStatesNoScope() {

        // Arrange
        final OwnedPort port = new OwnedPort();

        // Act
        ReactorFlow
            .toMono(
                new OwnedService(port).updateFieldsByIdIf(ID, UNSPENT, new Row(ID, ANYONE, null), Set.of(NOTE_FIELD)))
            .block();

        // Assert
        assertThat(port.scopes).containsExactly(OwnershipScope.closed());
    }

    @Test
    void shouldAnswerAbsentWithoutReachingStoreForRowHiddenFromTheCallerWhenTheReplacementCarriesAnotherId() {

        final OwnedPort port = new OwnedPort();

        assertThat(
            ReactorFlow.toFlux(new OwnedService(port, false).updateByIdIf(ID, UNSPENT, new Row(ID + 1, SENT, ALICE)))
                .collectList()
                .block())
            .isEmpty();
        assertThat(port.models).as("the store is never asked").isEmpty();
    }

    @Test
    void shouldRefuseTheOtherIdForRowTheCallerCanSee() {

        final OwnedPort port = new OwnedPort();
        final OwnedService owned = new OwnedService(port);

        assertThatThrownBy(
            () -> ReactorFlow.toMono(owned.updateByIdIf(ID, UNSPENT, new Row(ID + 1, SENT, ALICE))).block())
            .isInstanceOf(InvalidInputException.class);
        assertThat(port.models).isEmpty();
    }

    /**
     * An owned store recording the scope and the replacement it was handed.
     */
    private static final class OwnedPort implements ReactiveOutputPortUpdateByIdIfOwned<Integer, Row> {

        /** The scopes the store was handed. */
        private final List<OwnershipScope> scopes = new CopyOnWriteArrayList<>();

        /** The replacements the store was handed. */
        private final List<Row> models = new CopyOnWriteArrayList<>();

        /** The field selections the store was handed. */
        private final List<Set<String>> fields = new CopyOnWriteArrayList<>();

        @Override
        public Flow.Publisher<Row> updateByIdIf(
            final OwnershipScope scope, final Integer id, final FilterRequest condition, final Row model) {

            scopes.add(scope);
            models.add(model);

            return ReactorFlow.toFlow(Mono.just(model));
        }

        @Override
        public Flow.Publisher<Row> updateFieldsByIdIf(
            final OwnershipScope scope, final Integer id, final FilterRequest condition, final Row model,
            final Set<String> selected) {

            scopes.add(scope);
            models.add(model);
            fields.add(selected);

            return ReactorFlow.toFlow(Mono.just(model));
        }
    }

    /**
     * An owned service over the recording owned store.
     *
     * @param port    the store.
     * @param visible whether the addressed row is visible to the caller.
     */
    private record OwnedService(ReactiveOutputPortUpdateByIdIfOwned<Integer, Row> port, boolean visible)
        implements ReactiveServiceUpdateByIdIfOwned<Integer, Row>, ReactiveServiceOwnerClaims<Row> {

        OwnedService(final ReactiveOutputPortUpdateByIdIfOwned<Integer, Row> port) {

            this(port, true);
        }

        @Override
        public ReactiveOutputPortExistsById<Integer> getReactiveOutputPortExistsById() {

            return id -> ReactorFlow.toFlow(Mono.just(visible));
        }

        @Override
        public ReactiveOutputPortUpdateByIdIfOwned<Integer, Row> getReactiveOutputPortUpdateByIdIfOwned() {

            return port;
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

            return new Row(model.id(), model.note(), (String) owner);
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

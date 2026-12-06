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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.messaging;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundEventMessageMapper;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundTenantBinder;
import dev.daymor.ultimanexus.jvm.application.contract.event.MessagingPrincipal;
import dev.daymor.ultimanexus.jvm.application.contract.event.ReactiveInboundPrincipalBinder;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.contract.writable.CommandWriteCheck;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortDeleteAllById;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortSaveAllOwned;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortUpdateAll;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.event.consumer.messaging.BulkDispatchPolicy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

/**
 * Unit tests proving {@link ReactiveBulkCommandDispatcher} drives an owned entity's scope-taking bulk ports in the
 * scope it was given, never the unscoped ones.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class ReactiveBulkCommandDispatcherOwnedTest {

    /** The subject the dispatcher acts as. */
    private static final String IMPORTER = "importer";

    /** The scope every command must be handed. */
    private static final OwnershipScope SCOPE = OwnershipScope.ownedOnly(IMPORTER);

    /** The resolved per-entity bulk limits passed to the ports. */
    private static final BulkLimits LIMITS = BulkLimits.of(100, 10_000, Map.of(), BulkSafety.OFF);

    /** The identifier the update and delete messages name. */
    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-000000000042");

    /** Inbound mapper rebuilding the item list from a payload. */
    @Mock
    private InboundEventMessageMapper mapper;

    /** The scope-taking save-all use case. */
    @Mock
    private ReactiveInputPortSaveAllOwned<UUID, NoteModel> saveAllPort;

    /** The update-all use case. */
    @Mock
    private ReactiveInputPortUpdateAll<UUID, NoteModel> updateAllPort;

    /** The delete-all use case. */
    @Mock
    private ReactiveInputPortDeleteAllById<UUID> deleteAllPort;

    @Test
    void shouldSaveTheBatchInTheGivenScope() {

        final EventMessage message = message(EventType.CREATED);
        final List<NoteModel> items = List.of(new NoteModel(null));
        given(mapper.toModels(message, NoteModel.class)).willReturn(items);
        given(saveAllPort.saveAll(SCOPE, BulkRequest.of(items, BulkStrategy.ALL_OR_NOTHING), LIMITS))
            .willReturn(publisher(result()));

        StepVerifier.create(dispatcher().onSaveAll(message)).verifyComplete();

        then(saveAllPort).should().saveAll(SCOPE, BulkRequest.of(items, BulkStrategy.ALL_OR_NOTHING), LIMITS);
    }

    @Test
    void shouldUpdateTheBatchInTheGivenScope() {

        final EventMessage message = message(EventType.UPDATED);
        final List<NoteModel> items = List.of(new NoteModel(ID));
        given(mapper.toModels(message, NoteModel.class)).willReturn(items);
        given(updateAllPort.updateAll(SCOPE, BulkRequest.of(items, BulkStrategy.ALL_OR_NOTHING), LIMITS))
            .willReturn(publisher(result()));

        StepVerifier.create(dispatcher().onUpdateAll(message)).verifyComplete();

        then(updateAllPort).should().updateAll(SCOPE, BulkRequest.of(items, BulkStrategy.ALL_OR_NOTHING), LIMITS);
    }

    @Test
    void shouldDeleteTheBatchInTheGivenScope() {

        final EventMessage message = message(EventType.DELETED);
        given(mapper.toModels(message, String.class)).willReturn(List.of(ID.toString()));
        given(deleteAllPort.deleteAllById(SCOPE, List.of(ID), LIMITS)).willReturn(publisher(result()));

        StepVerifier.create(dispatcher().onDeleteAll(message)).verifyComplete();

        then(deleteAllPort).should().deleteAllById(SCOPE, List.of(ID), LIMITS);
    }

    @Test
    void shouldRefuseToActForOwnedEntityWithoutScope() {

        final ReactiveInboundActing unscoped = new ReactiveInboundActing(InboundTenantBinder.noop(),
            ReactiveInboundPrincipalBinder.noop(), MessagingPrincipal.anonymous());
        final ReactiveOwnedBulkPorts<UUID, NoteModel> ports
            = new ReactiveOwnedBulkPorts<>(saveAllPort, updateAllPort, deleteAllPort);
        final BulkDispatchPolicy policy = new BulkDispatchPolicy(LIMITS, BulkDeliverySemantic.ATOMIC);

        assertThatThrownBy(() -> new ReactiveBulkCommandDispatcher<>(mapper, NoteModel.class, UUID::fromString, ports,
            policy, unscoped, CommandWriteCheck.<NoteModel>none())).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("ownership scope");
        assertThat(SCOPE.boundOwner()).contains(IMPORTER);
    }

    private ReactiveBulkCommandDispatcher<UUID, NoteModel> dispatcher() {

        return new ReactiveBulkCommandDispatcher<>(mapper, NoteModel.class, UUID::fromString,
            new ReactiveOwnedBulkPorts<>(saveAllPort, updateAllPort, deleteAllPort),
            new BulkDispatchPolicy(LIMITS, BulkDeliverySemantic.ATOMIC),
            new ReactiveInboundActing(InboundTenantBinder.noop(), ReactiveInboundPrincipalBinder.noop(),
                MessagingPrincipal.anonymous(), SCOPE),
            CommandWriteCheck.none());
    }

    private static <T> Flow.Publisher<BulkResult<T>> publisher(final BulkResult<T> result) {

        return JdkFlowAdapter.publisherToFlowPublisher(Mono.just(result));
    }

    private static <T> BulkResult<T> result() {

        return new BulkResult<>(List.of(), 1, 0, 1, null);
    }

    private static EventMessage message(final EventType type) {

        return new EventMessage(type, "NoteEntity", "", "payload", Instant.parse("2026-02-03T10:15:30Z"));
    }

    private record NoteModel(@Nullable UUID id) implements Identifiable<UUID> {

        @Override
        public @Nullable UUID getId() {

            return id;
        }

        @Override
        public int compareTo(final Identifiable<UUID> other) {

            return String.valueOf(id).compareTo(String.valueOf(other.getId()));
        }
    }
}

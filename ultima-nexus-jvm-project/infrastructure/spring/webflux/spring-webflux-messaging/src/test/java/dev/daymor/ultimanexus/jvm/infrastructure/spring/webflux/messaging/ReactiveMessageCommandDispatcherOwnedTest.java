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
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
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

import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundEventMessageMapper;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundPrincipal;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundTenantBinder;
import dev.daymor.ultimanexus.jvm.application.contract.event.MessagingPrincipal;
import dev.daymor.ultimanexus.jvm.application.contract.event.ReactiveInboundPrincipalBinder;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.contract.writable.CommandWriteCheck;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortRestoreByIdOwned;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortSaveOwned;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortWriteByIdOwned;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

/**
 * Unit tests proving {@link ReactiveMessageCommandDispatcher} drives an owned entity's scope-taking ports in the
 * scope it was given, never the unscoped ones.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class ReactiveMessageCommandDispatcherOwnedTest {

    /** The subject the dispatcher acts as. */
    private static final String IMPORTER = "importer";

    /** The scope every command must be handed. */
    private static final OwnershipScope SCOPE = OwnershipScope.ownedOnly(IMPORTER);

    /** The identifier the update and delete messages name. */
    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-000000000042");

    /** Inbound mapper rebuilding the model from a payload. */
    @Mock
    private InboundEventMessageMapper mapper;

    /** The scope-taking save use case. */
    @Mock
    private ReactiveInputPortSaveOwned<UUID, NoteModel> savePort;

    /** The scope-taking update and delete use cases. */
    @Mock
    private ReactiveInputPortWriteByIdOwned<UUID, NoteModel> writePort;

    /** The scope-taking restore use case. */
    @Mock
    private ReactiveInputPortRestoreByIdOwned<UUID> restorePort;

    @Test
    void shouldSaveInTheGivenScope() {

        final NoteModel note = new NoteModel(null);
        final EventMessage message = message(EventType.CREATED, "");
        given(mapper.toModel(message, NoteModel.class)).willReturn(note);
        given(savePort.save(SCOPE, note)).willReturn(JdkFlowAdapter.publisherToFlowPublisher(Mono.just(note)));

        StepVerifier.create(dispatcher(new ReactiveOwnedWritePorts<>(savePort, writePort, writePort)).onSave(message))
            .verifyComplete();

        then(savePort).should().save(SCOPE, note);
    }

    @Test
    void shouldUpdateInTheGivenScope() {

        final NoteModel note = new NoteModel(ID);
        final EventMessage message = message(EventType.UPDATED, ID.toString());
        given(mapper.toModel(message, NoteModel.class)).willReturn(note);
        given(writePort.updateById(SCOPE, ID, note))
            .willReturn(JdkFlowAdapter.publisherToFlowPublisher(Mono.just(note)));

        StepVerifier.create(dispatcher(new ReactiveOwnedWritePorts<>(savePort, writePort, writePort)).onUpdate(message))
            .verifyComplete();

        then(writePort).should().updateById(SCOPE, ID, note);
    }

    @Test
    void shouldDeleteInTheGivenScope() {

        final EventMessage message = message(EventType.DELETED, ID.toString());
        given(writePort.deleteById(SCOPE, ID)).willReturn(JdkFlowAdapter.publisherToFlowPublisher(Mono.<Void>empty()));

        StepVerifier.create(dispatcher(new ReactiveOwnedWritePorts<>(savePort, writePort, writePort)).onDelete(message))
            .verifyComplete();

        then(writePort).should().deleteById(SCOPE, ID);
    }

    @Test
    void shouldRestoreInTheGivenScopeAndNeverTheUnscopedRestore() {

        final EventMessage message = message(EventType.CREATED, ID.toString());
        given(restorePort.restoreById(SCOPE, ID))
            .willReturn(JdkFlowAdapter.publisherToFlowPublisher(Mono.<Void>empty()));

        StepVerifier
            .create(dispatcher(new ReactiveOwnedWritePorts<>(savePort, writePort, writePort, restorePort))
                .onRestore(message))
            .verifyComplete();

        then(restorePort).should().restoreById(SCOPE, ID);
        then(restorePort).should(never()).restoreById(ID);
    }

    @Test
    void shouldActAsThePrincipalForEveryOwnedCommand() {

        final NoteModel note = new NoteModel(ID);
        final List<String> principals = new ArrayList<>();
        final ReactiveInboundPrincipalBinder binder = new ReactiveInboundPrincipalBinder() {

            @Override
            public <T> Flow.Publisher<T> bind(final InboundPrincipal principal, final Flow.Publisher<T> work) {

                principals.add(principal.name());
                return work;
            }
        };
        given(mapper.toModel(any(EventMessage.class), eq(NoteModel.class))).willReturn(note);
        given(savePort.save(SCOPE, note)).willReturn(JdkFlowAdapter.publisherToFlowPublisher(Mono.just(note)));
        given(writePort.updateById(SCOPE, ID, note))
            .willReturn(JdkFlowAdapter.publisherToFlowPublisher(Mono.just(note)));
        given(writePort.deleteById(SCOPE, ID)).willReturn(JdkFlowAdapter.publisherToFlowPublisher(Mono.<Void>empty()));
        final ReactiveMessageCommandDispatcher<UUID,
            NoteModel> dispatcher = new ReactiveMessageCommandDispatcher<>(mapper, NoteModel.class, UUID::fromString,
                new ReactiveOwnedWritePorts<>(savePort, writePort, writePort),
                new ReactiveInboundActing(InboundTenantBinder.noop(), binder,
                    new MessagingPrincipal(IMPORTER, Set.of("COURIER")), SCOPE),
                CommandWriteCheck.none());

        StepVerifier.create(dispatcher.onSave(message(EventType.CREATED, ""))).verifyComplete();
        StepVerifier.create(dispatcher.onUpdate(message(EventType.UPDATED, ID.toString()))).verifyComplete();
        StepVerifier.create(dispatcher.onDelete(message(EventType.DELETED, ID.toString()))).verifyComplete();

        assertThat(principals).as("every owned command acts as the principal")
            .containsExactly(IMPORTER, IMPORTER, IMPORTER);
    }

    @Test
    void shouldRejectOwnedPortsWithNoScopeInTheActingContext() {

        final ReactiveOwnedWritePorts<UUID, NoteModel> ports = new ReactiveOwnedWritePorts<>(savePort, null, null);
        final ReactiveInboundActing unscoped = new ReactiveInboundActing(InboundTenantBinder.noop(),
            ReactiveInboundPrincipalBinder.noop(), MessagingPrincipal.anonymous());

        assertThatThrownBy(() -> new ReactiveMessageCommandDispatcher<>(mapper, NoteModel.class, UUID::fromString,
            ports, unscoped, CommandWriteCheck.none())).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("scope");
    }

    @Test
    void shouldRejectCommandTheBindingDoesNotCarry() {

        final ReactiveMessageCommandDispatcher<UUID, NoteModel> dispatcher
            = dispatcher(new ReactiveOwnedWritePorts<>(savePort, null, null));

        assertThatThrownBy(() -> dispatcher.onDelete(message(EventType.DELETED, ID.toString())))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("delete");
        assertThat(SCOPE.boundOwner()).contains(IMPORTER);
    }

    private ReactiveMessageCommandDispatcher<UUID, NoteModel> dispatcher(
        final ReactiveOwnedWritePorts<UUID, NoteModel> ports) {

        return new ReactiveMessageCommandDispatcher<>(
            mapper, NoteModel.class, UUID::fromString, ports, new ReactiveInboundActing(InboundTenantBinder.noop(),
                ReactiveInboundPrincipalBinder.noop(), MessagingPrincipal.anonymous(), SCOPE),
            CommandWriteCheck.none());
    }

    private static EventMessage message(final EventType type, final String id) {

        return new EventMessage(type, "NoteEntity", id, "payload", Instant.parse("2026-02-03T10:15:30Z"));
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

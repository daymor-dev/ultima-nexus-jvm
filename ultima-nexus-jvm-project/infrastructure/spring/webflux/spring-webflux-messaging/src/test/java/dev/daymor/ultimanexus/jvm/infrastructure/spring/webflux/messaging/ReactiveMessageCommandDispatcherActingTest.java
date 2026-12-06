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
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicInteger;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundEventMessageMapper;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundPrincipal;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundTenantBinder;
import dev.daymor.ultimanexus.jvm.application.contract.event.MessagingPrincipal;
import dev.daymor.ultimanexus.jvm.application.contract.event.ReactiveInboundPrincipalBinder;
import dev.daymor.ultimanexus.jvm.application.contract.writable.CommandWriteCheck;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortDeleteById;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortSave;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortUpdateById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

/**
 * Unit tests proving {@link ReactiveMessageCommandDispatcher} runs save, update and delete as the principal, in the
 * tenant and in the scope its {@link ReactiveInboundActing} carries, so an audit stamp or a history revision written
 * under the command records that principal and no other.
 *
 * <p>
 * The binder under test writes the principal's name into the Reactor context of the work it wraps, the way the
 * reactive security binder does; each port reads that context when its publisher is subscribed, which is where the
 * history bridge and the auditor read the acting user.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class ReactiveMessageCommandDispatcherActingTest {

    /** The Reactor context key the test binder writes the acting subject under. */
    private static final String ACTING_KEY = "acting";

    /** The context value a port reads when no principal was bound. */
    private static final String NOBODY = "nobody";

    /** The subject the dispatcher acts as. */
    private static final String IMPORTER = "importer";

    /** The tenant the tenant-bearing message names. */
    private static final String TENANT = "acme";

    /** The identifier the update and delete messages name. */
    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-000000000042");

    /** The principal the dispatcher acts as. */
    private static final MessagingPrincipal PRINCIPAL = new MessagingPrincipal(IMPORTER, Set.of("COURIER"));

    /** Inbound mapper rebuilding the model from a payload. */
    @Mock
    private InboundEventMessageMapper mapper;

    /** The save use case. */
    @Mock
    private ReactiveInputPortSave<UUID, NoteModel> savePort;

    /** The update use case. */
    @Mock
    private ReactiveInputPortUpdateById<UUID, NoteModel> updatePort;

    /** The delete use case. */
    @Mock
    private ReactiveInputPortDeleteById<UUID> deletePort;

    /** The subjects the ports saw in their subscription context, in call order. */
    private final List<String> seen = new CopyOnWriteArrayList<>();

    @Test
    void shouldSaveAsTheConfiguredPrincipal() {

        final NoteModel note = new NoteModel(null);
        final EventMessage message = message(EventType.CREATED, "", null);
        given(mapper.toModel(message, NoteModel.class)).willReturn(note);
        given(savePort.save(note)).willReturn(recording(note));

        StepVerifier.create(unscoped(acting(binder())).onSave(message)).verifyComplete();

        assertThat(seen).as("the save runs as the principal").containsExactly(IMPORTER);
    }

    @Test
    void shouldUpdateAsTheConfiguredPrincipal() {

        final NoteModel note = new NoteModel(ID);
        final EventMessage message = message(EventType.UPDATED, ID.toString(), null);
        given(mapper.toModel(message, NoteModel.class)).willReturn(note);
        given(updatePort.updateById(ID, note)).willReturn(recording(note));

        StepVerifier.create(unscoped(acting(binder())).onUpdate(message)).verifyComplete();

        assertThat(seen).as("the update runs as the principal").containsExactly(IMPORTER);
    }

    @Test
    void shouldDeleteAsTheConfiguredPrincipal() {

        final EventMessage message = message(EventType.DELETED, ID.toString(), null);
        given(deletePort.deleteById(ID)).willReturn(recordingVoid());

        StepVerifier.create(unscoped(acting(binder())).onDelete(message)).verifyComplete();

        assertThat(seen).as("the delete runs as the principal").containsExactly(IMPORTER);
    }

    @Test
    void shouldBindAndReleaseTheTenantAroundTheCommand() {

        final NoteModel note = new NoteModel(null);
        final EventMessage message = message(EventType.CREATED, "", TENANT);
        given(mapper.toModel(message, NoteModel.class)).willReturn(note);
        given(savePort.save(note)).willReturn(recording(note));
        final List<String> bound = new CopyOnWriteArrayList<>();
        final AtomicInteger closed = new AtomicInteger();
        final InboundTenantBinder tenants = tenant -> {

            bound.add(tenant);
            return closed::incrementAndGet;
        };

        StepVerifier.create(unscoped(new ReactiveInboundActing(tenants, binder(), PRINCIPAL)).onSave(message))
            .verifyComplete();

        assertThat(bound).as("the message tenant is bound").containsExactly(TENANT);
        assertThat(closed).as("the binding is released").hasValue(1);
    }

    @Test
    void shouldActAsNobodyWhenNoPrincipalIsConfigured() {

        final NoteModel note = new NoteModel(null);
        final EventMessage message = message(EventType.CREATED, "", null);
        given(mapper.toModel(message, NoteModel.class)).willReturn(note);
        given(savePort.save(note)).willReturn(recording(note));
        final ReactiveInboundActing anonymous
            = new ReactiveInboundActing(InboundTenantBinder.noop(), binder(), MessagingPrincipal.anonymous());

        StepVerifier.create(unscoped(anonymous).onSave(message)).verifyComplete();

        assertThat(seen).as("an unconfigured principal binds nothing").containsExactly(NOBODY);
    }

    private ReactiveInboundActing acting(final ReactiveInboundPrincipalBinder binder) {

        return new ReactiveInboundActing(InboundTenantBinder.noop(), binder, PRINCIPAL);
    }

    private ReactiveMessageCommandDispatcher<UUID, NoteModel> unscoped(final ReactiveInboundActing acting) {

        return new ReactiveMessageCommandDispatcher<>(mapper, NoteModel.class, UUID::fromString,
            new ReactiveWritePorts<>(savePort, updatePort, deletePort), acting, CommandWriteCheck.none());
    }

    private static ReactiveInboundPrincipalBinder binder() {

        return new ReactiveInboundPrincipalBinder() {

            @Override
            public <T> Flow.Publisher<T> bind(final InboundPrincipal principal, final Flow.Publisher<T> work) {

                return ReactorFlow.toFlow(
                    ReactorFlow.toFlux(work).contextWrite(context -> context.put(ACTING_KEY, principal.name())));
            }
        };
    }

    private Flow.Publisher<NoteModel> recording(final NoteModel note) {

        return ReactorFlow.toFlow(Mono.deferContextual(context -> {

            seen.add(context.getOrDefault(ACTING_KEY, NOBODY));
            return Mono.just(note);
        }));
    }

    private Flow.Publisher<Void> recordingVoid() {

        return ReactorFlow.toFlow(Mono.deferContextual(context -> {

            seen.add(context.getOrDefault(ACTING_KEY, NOBODY));
            return Mono.<Void>empty();
        }));
    }

    private static EventMessage message(final EventType type, final String id, final @Nullable String tenant) {

        return new EventMessage(type, "NoteEntity", id, "payload", Instant.parse("2026-02-03T10:15:30Z"), tenant);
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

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
import java.util.concurrent.atomic.AtomicInteger;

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
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchApplier;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchBinding;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.contract.writable.CommandWriteCheck;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortApplyPatchById;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortApplyPatchByIdOwned;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

/**
 * Unit tests proving {@link ReactivePatchCommandDispatcher} patches in the tenant, principal and ownership scope its
 * {@link ReactiveInboundActing} carries.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class ReactivePatchCommandDispatcherActingTest {

    /** The subject the dispatcher acts as. */
    private static final String IMPORTER = "importer";

    /** The identifier the patch messages name. */
    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-000000000042");

    /** Sample tenant carried by the tenant-bearing message. */
    private static final String TENANT = "acme";

    /** The scope an owned entity's patch must be handed. */
    private static final OwnershipScope SCOPE = OwnershipScope.ownedOnly(IMPORTER);

    /** Inbound mapper rebuilding the model from a payload. */
    @Mock
    private InboundEventMessageMapper mapper;

    /** The unscoped patch use case. */
    @Mock
    private ReactiveInputPortApplyPatchById<UUID, NoteModel> port;

    /** The scope-taking patch use case. */
    @Mock
    private ReactiveInputPortApplyPatchByIdOwned<UUID, NoteModel> ownedPort;

    /** The per-entity patch applier. */
    @Mock
    private PatchApplier<NoteModel> applier;

    @Test
    void shouldPatchInTheGivenScopeForAnOwnedEntity() {

        final EventMessage message = message(null);
        final NoteModel model = stubMapper(message);
        given(ownedPort.applyPatchById(eq(SCOPE), eq(ID), any(Patch.class), eq(applier), any()))
            .willReturn(JdkFlowAdapter.publisherToFlowPublisher(Mono.just(model)));
        final ReactiveInboundActing acting = new ReactiveInboundActing(InboundTenantBinder.noop(),
            ReactiveInboundPrincipalBinder.noop(), MessagingPrincipal.anonymous(), SCOPE);

        StepVerifier.create(dispatcher(ownedPort, acting).onPatch(message)).verifyComplete();

        then(ownedPort).should().applyPatchById(eq(SCOPE), eq(ID), any(Patch.class), eq(applier), any());
    }

    @Test
    void shouldBindTheMessageTenantAndReleaseItAfterThePatch() {

        final EventMessage message = message(TENANT);
        final NoteModel model = stubMapper(message);
        given(port.applyPatchById(eq(ID), any(Patch.class), eq(applier), any()))
            .willReturn(JdkFlowAdapter.publisherToFlowPublisher(Mono.just(model)));
        final List<String> bound = new ArrayList<>();
        final AtomicInteger closed = new AtomicInteger();
        final InboundTenantBinder tenants = tenant -> {

            bound.add(tenant);
            return closed::incrementAndGet;
        };
        final ReactiveInboundActing acting
            = new ReactiveInboundActing(tenants, ReactiveInboundPrincipalBinder.noop(), MessagingPrincipal.anonymous());

        StepVerifier.create(dispatcher(port, acting).onPatch(message)).verifyComplete();

        assertThat(bound).as("the message tenant is bound").containsExactly(TENANT);
        assertThat(closed).as("the binding is released").hasValue(1);
    }

    @Test
    void shouldPatchAsTheConfiguredPrincipal() {

        final EventMessage message = message(null);
        final NoteModel model = stubMapper(message);
        given(port.applyPatchById(eq(ID), any(Patch.class), eq(applier), any()))
            .willReturn(JdkFlowAdapter.publisherToFlowPublisher(Mono.just(model)));
        final MessagingPrincipal importer = new MessagingPrincipal(IMPORTER, Set.of("COURIER"));
        final List<InboundPrincipal> principals = new ArrayList<>();
        final ReactiveInboundPrincipalBinder binder = new ReactiveInboundPrincipalBinder() {

            @Override
            public <T> Flow.Publisher<T> bind(final InboundPrincipal principal, final Flow.Publisher<T> work) {

                principals.add(principal);
                return work;
            }
        };
        final ReactiveInboundActing acting = new ReactiveInboundActing(InboundTenantBinder.noop(), binder, importer);

        StepVerifier.create(dispatcher(port, acting).onPatch(message)).verifyComplete();

        assertThat(principals).as("the patch acts as the configured principal").containsExactly(importer);
    }

    private NoteModel stubMapper(final EventMessage message) {

        final NoteModel model = new NoteModel(null);
        given(mapper.toModel(message, NoteModel.class)).willReturn(model);
        given(mapper.toModel(message, NotePartial.class)).willReturn(new NotePartial("x"));
        return model;
    }

    private ReactivePatchCommandDispatcher<UUID, NoteModel> dispatcher(
        final ReactiveInputPortApplyPatchById<UUID, NoteModel> patchPort, final ReactiveInboundActing acting) {

        return new ReactivePatchCommandDispatcher<>(mapper, NoteModel.class, UUID::fromString, patchPort,
            new PatchBinding<>(applier, NotePartial.class), acting, CommandWriteCheck.none());
    }

    private static EventMessage message(final @Nullable String tenant) {

        return new EventMessage(EventType.UPDATED, "NoteEntity", ID.toString(), "payload",
            Instant.parse("2026-02-03T10:15:30Z"), tenant);
    }

    /**
     * The partial body a patch message carries.
     *
     * @param title the new title.
     */
    private record NotePartial(String title) {}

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

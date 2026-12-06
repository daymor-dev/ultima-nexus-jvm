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
import java.util.UUID;
import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.support.MessageBuilder;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundEventMessageMapper;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundTenantBinder;
import dev.daymor.ultimanexus.jvm.application.contract.event.MessagingPrincipal;
import dev.daymor.ultimanexus.jvm.application.contract.event.ReactiveInboundPrincipalBinder;
import dev.daymor.ultimanexus.jvm.application.contract.patch.MergeDtoPatch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchApplier;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchBinding;
import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.application.contract.writable.CommandWriteCheck;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortApplyPatchById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

/**
 * Unit tests for {@link ReactivePatchCommandDispatcher}: what a patch message does to the use case, and how a refused
 * one is handled.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class ReactivePatchCommandDispatcherTest {

    /** The identifier the patch messages name. */
    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-000000000042");

    /** An id the dispatcher cannot parse. */
    private static final String BAD_ID = "not-a-uuid";

    /** The failure text of the refused write. */
    private static final String REFUSED = "refused";

    /** The version of the snapshot the precondition is evaluated against. */
    private static final long VERSION = 7L;

    /** Inbound mapper rebuilding the model from a payload. */
    @Mock
    private InboundEventMessageMapper mapper;

    /** The patch use case. */
    @Mock
    private ReactiveInputPortApplyPatchById<UUID, NoteModel> port;

    /** The per-entity patch applier. */
    @Mock
    private PatchApplier<NoteModel> applier;

    /** Captures the precondition the dispatcher hands the use case. */
    @Captor
    private ArgumentCaptor<Predicate<VersionSnapshot>> precondition;

    @Test
    void shouldMergePatchTheTargetedEntityWithThePartialBody() {

        final EventMessage message = message(ID.toString());
        final NoteModel model = new NoteModel(null);
        final NotePartial partial = new NotePartial("renamed");
        given(mapper.toModel(message, NoteModel.class)).willReturn(model);
        given(mapper.toModel(message, NotePartial.class)).willReturn(partial);
        given(port.applyPatchById(eq(ID), any(Patch.class), eq(applier), any()))
            .willReturn(JdkFlowAdapter.publisherToFlowPublisher(Mono.just(model)));

        StepVerifier.create(dispatcher(CommandWriteCheck.none()).onPatch(message)).verifyComplete();

        final ArgumentCaptor<Patch> patch = ArgumentCaptor.forClass(Patch.class);
        then(port).should().applyPatchById(eq(ID), patch.capture(), eq(applier), any());
        assertThat(patch.getValue()).as("the partial body travels as a merge patch")
            .isEqualTo(MergeDtoPatch.of(partial));
    }

    @Test
    void shouldApplyThePatchUnconditionally() {

        final EventMessage message = message(ID.toString());
        given(mapper.toModel(message, NoteModel.class)).willReturn(new NoteModel(null));
        given(mapper.toModel(message, NotePartial.class)).willReturn(new NotePartial("x"));
        given(port.applyPatchById(eq(ID), any(Patch.class), eq(applier), precondition.capture()))
            .willReturn(JdkFlowAdapter.publisherToFlowPublisher(Mono.empty()));

        StepVerifier.create(dispatcher(CommandWriteCheck.none()).onPatch(message)).verifyComplete();

        assertThat(precondition.getValue().test(new VersionSnapshot(VERSION, Instant.EPOCH)))
            .as("a message carries no If-Match, so every version is accepted")
            .isTrue();
    }

    @Test
    void shouldRefuseTheMessageAndWriteNothingWhenTheWriteCheckRefusesIt() {

        final EventMessage message = message(ID.toString());
        given(mapper.toModel(message, NoteModel.class)).willReturn(new NoteModel(null));
        final CommandWriteCheck<NoteModel> refusing = new CommandWriteCheck<>() {

            @Override
            public void checkCreate(final NoteModel candidate) {

                // Not the check a patch passes.
            }

            @Override
            public void checkReplace(final NoteModel candidate) {

                // Not the check a patch passes.
            }

            @Override
            public void checkPatch(final NoteModel candidate) {

                throw new IllegalStateException(REFUSED);
            }
        };

        StepVerifier.create(dispatcher(refusing).onPatch(message)).expectErrorMessage(REFUSED).verify();

        then(port).should(never()).applyPatchById(any(), any(Patch.class), any(), any());
    }

    @Test
    void shouldErrorTheMonoWhenTheUseCaseFails() {

        final EventMessage message = message(ID.toString());
        given(mapper.toModel(message, NoteModel.class)).willReturn(new NoteModel(null));
        given(mapper.toModel(message, NotePartial.class)).willReturn(new NotePartial("x"));
        given(port.applyPatchById(eq(ID), any(Patch.class), eq(applier), any())).willReturn(
            JdkFlowAdapter.publisherToFlowPublisher(Mono.<NoteModel>error(new IllegalStateException(REFUSED))));

        StepVerifier.create(dispatcher(CommandWriteCheck.none()).onPatch(message)).expectErrorMessage(REFUSED).verify();
    }

    @Test
    void shouldErrorTheMonoWhenTheIdIsNotParseable() {

        final EventMessage message = message(BAD_ID);
        given(mapper.toModel(message, NoteModel.class)).willReturn(new NoteModel(null));
        given(mapper.toModel(message, NotePartial.class)).willReturn(new NotePartial("x"));

        StepVerifier.create(dispatcher(CommandWriteCheck.none()).onPatch(message))
            .expectError(IllegalArgumentException.class)
            .verify();
    }

    @Test
    void shouldKeepConsumingAfterRefusingOnePatchMessage() {

        final EventMessage refused = message(BAD_ID);
        final EventMessage admitted = message(ID.toString());
        final NoteModel model = new NoteModel(null);
        given(mapper.toModel(refused, NoteModel.class)).willReturn(model);
        given(mapper.toModel(refused, NotePartial.class)).willReturn(new NotePartial("x"));
        given(mapper.toModel(admitted, NoteModel.class)).willReturn(model);
        given(mapper.toModel(admitted, NotePartial.class)).willReturn(new NotePartial("y"));
        given(port.applyPatchById(eq(ID), any(Patch.class), eq(applier), any()))
            .willReturn(JdkFlowAdapter.publisherToFlowPublisher(Mono.just(model)));

        StepVerifier.create(dispatcher(CommandWriteCheck.none()).function()
            .apply(
                Flux.just(MessageBuilder.withPayload(refused).build(), MessageBuilder.withPayload(admitted).build())))
            .verifyComplete();

        then(port).should().applyPatchById(eq(ID), any(Patch.class), eq(applier), any());
    }

    private ReactivePatchCommandDispatcher<UUID, NoteModel> dispatcher(final CommandWriteCheck<NoteModel> checks) {

        return new ReactivePatchCommandDispatcher<>(mapper, NoteModel.class, UUID::fromString, port,
            new PatchBinding<>(applier, NotePartial.class), new ReactiveInboundActing(InboundTenantBinder.noop(),
                ReactiveInboundPrincipalBinder.noop(), MessagingPrincipal.anonymous()),
            checks);
    }

    private static EventMessage message(final String id) {

        return new EventMessage(EventType.UPDATED, "NoteEntity", id, "payload", Instant.parse("2026-02-03T10:15:30Z"));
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

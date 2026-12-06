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
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
import dev.daymor.ultimanexus.jvm.application.contract.writable.CommandWriteCheck;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortDeleteById;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortRestoreById;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortSave;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortUpdateById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

/**
 * Unit tests for {@link ReactiveMessageCommandDispatcher}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class ReactiveMessageCommandDispatcherTest {

    /** Serialized payload carried by the inbound messages. */
    private static final String PAYLOAD = "serialized-payload";

    /** Entity-type routing discriminator carried by the messages. */
    private static final String ENTITY_TYPE = "OrderEntity";

    /** Fixed publish instant carried by the messages. */
    private static final Instant WHEN = Instant.parse("2026-02-03T10:15:30Z");

    /** The id and failure text of the message the consumer refuses. */
    private static final String REFUSED = "refused";

    /** Sample tenant carried by the tenant-bearing message. */
    private static final String TENANT = "acme";

    /** The id the update / delete messages target. */
    private static final UUID ID = UUID.fromString("123e4567-e89b-12d3-a456-426614174000");

    /** The sample sku carried by the rebuilt order models. */
    private static final String SKU = "ABC";

    /** Inbound mapper rebuilding the model from a payload. */
    @Mock
    private InboundEventMessageMapper mapper;

    /** The reactive save use case. */
    @Mock
    private ReactiveInputPortSave<UUID, OrderModel> savePort;

    /** The reactive update use case. */
    @Mock
    private ReactiveInputPortUpdateById<UUID, OrderModel> updatePort;

    /** The reactive delete use case. */
    @Mock
    private ReactiveInputPortDeleteById<UUID> deletePort;

    /** The restore use case. */
    @Mock
    private ReactiveInputPortRestoreById<UUID> restorePort;

    @Test
    void shouldSaveWhenSaveCommandReceived() {

        final OrderModel model = new OrderModel(null, SKU);
        final EventMessage message = message(EventType.CREATED, "");
        given(mapper.toModel(message, OrderModel.class)).willReturn(model);
        given(savePort.save(model)).willReturn(JdkFlowAdapter.publisherToFlowPublisher(Mono.just(model)));

        StepVerifier.create(dispatcher().onSave(message)).verifyComplete();

        then(savePort).should().save(model);
    }

    @Test
    void shouldUpdateByParsedIdWhenUpdateCommandReceived() {

        final OrderModel model = new OrderModel(ID, SKU);
        final EventMessage message = message(EventType.UPDATED, ID.toString());
        given(mapper.toModel(message, OrderModel.class)).willReturn(model);
        given(updatePort.updateById(ID, model)).willReturn(JdkFlowAdapter.publisherToFlowPublisher(Mono.just(model)));

        StepVerifier.create(dispatcher().onUpdate(message)).verifyComplete();

        then(updatePort).should().updateById(ID, model);
    }

    @Test
    void shouldDeleteByParsedIdWhenDeleteCommandReceived() {

        final EventMessage message = message(EventType.DELETED, ID.toString());
        given(deletePort.deleteById(ID)).willReturn(JdkFlowAdapter.publisherToFlowPublisher(Mono.empty()));

        StepVerifier.create(dispatcher().onDelete(message)).verifyComplete();

        then(deletePort).should().deleteById(ID);
    }

    @Test
    void shouldRestoreByParsedIdWhenRestoreCommandReceived() {

        final EventMessage message = message(EventType.CREATED, ID.toString());
        given(restorePort.restoreById(ID)).willReturn(JdkFlowAdapter.publisherToFlowPublisher(Mono.empty()));

        StepVerifier.create(restoringDispatcher().onRestore(message)).verifyComplete();

        then(restorePort).should().restoreById(ID);
    }

    @Test
    void shouldSurfaceRestoreFailureOnTheMono() {

        final EventMessage message = message(EventType.CREATED, ID.toString());
        given(restorePort.restoreById(ID))
            .willReturn(JdkFlowAdapter.publisherToFlowPublisher(Mono.<Void>error(new IllegalStateException(REFUSED))));

        StepVerifier.create(restoringDispatcher().onRestore(message)).verifyErrorMessage(REFUSED);
    }

    @Test
    void shouldKeepConsumingRestoresAfterOneIsRefused() {

        final UUID other = UUID.fromString("123e4567-e89b-12d3-a456-426614174001");
        given(restorePort.restoreById(ID))
            .willReturn(JdkFlowAdapter.publisherToFlowPublisher(Mono.<Void>error(new IllegalStateException(REFUSED))));
        given(restorePort.restoreById(other)).willReturn(JdkFlowAdapter.publisherToFlowPublisher(Mono.empty()));

        StepVerifier
            .create(restoringDispatcher().restoreFunction()
                .apply(Flux.just(MessageBuilder.withPayload(message(EventType.CREATED, ID.toString())).build(),
                    MessageBuilder.withPayload(message(EventType.CREATED, other.toString())).build())))
            .verifyComplete();

        then(restorePort).should().restoreById(other);
    }

    @Test
    void shouldErrorWhenRestoreNotCarried() {

        assertThatThrownBy(() -> dispatcher().onRestore(message(EventType.CREATED, ID.toString())))
            .as("a binding with no restore port rejects the command")
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("restore");
    }

    @Test
    void shouldErrorWhenOperationNotCarried() {

        final ReactiveMessageCommandDispatcher<UUID, OrderModel> saveOnly = new ReactiveMessageCommandDispatcher<>(
            mapper, OrderModel.class, UUID::fromString, new ReactiveWritePorts<>(savePort, null, null));

        assertThatThrownBy(() -> saveOnly.onDelete(message(EventType.DELETED, ID.toString())))
            .as("disabled operation rejected")
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("delete");
    }

    @Test
    void shouldBindMessageTenantForTheCommandDurationAndClearAfter() {

        final OrderModel model = new OrderModel(null, SKU);
        final EventMessage message = tenantMessage();
        given(mapper.toModel(message, OrderModel.class)).willReturn(model);
        given(savePort.save(model)).willReturn(JdkFlowAdapter.publisherToFlowPublisher(Mono.just(model)));
        final RecordingTenantBinder binder = new RecordingTenantBinder();

        final Mono<Void> work
            = new ReactiveMessageCommandDispatcher<>(mapper, OrderModel.class, UUID::fromString,
                new ReactiveWritePorts<>(savePort, updatePort, deletePort), new ReactiveInboundActing(binder,
                    ReactiveInboundPrincipalBinder.noop(), MessagingPrincipal.anonymous()),
                CommandWriteCheck.none()).onSave(message);

        StepVerifier.create(work).verifyComplete();
        assertThat(binder.bound).as("the message tenant is bound for the command").containsExactly(TENANT);
        assertThat(binder.cleared).as("the binding is cleared after the command").isTrue();
    }

    @Test
    void shouldKeepConsumingAfterOneMessageFails() {

        final OrderModel good = new OrderModel(null, SKU);
        final EventMessage refused = message(EventType.CREATED, REFUSED);
        final EventMessage accepted = message(EventType.CREATED, "");
        given(mapper.toModel(refused, OrderModel.class)).willThrow(new IllegalArgumentException(REFUSED));
        given(mapper.toModel(accepted, OrderModel.class)).willReturn(good);
        given(savePort.save(good)).willReturn(JdkFlowAdapter.publisherToFlowPublisher(Mono.just(good)));

        StepVerifier.create(dispatcher().saveFunction()
            .apply(
                Flux.just(MessageBuilder.withPayload(refused).build(), MessageBuilder.withPayload(accepted).build())))
            .verifyComplete();

        then(savePort).should().save(good);
    }

    private ReactiveMessageCommandDispatcher<UUID, OrderModel> dispatcher() {

        return new ReactiveMessageCommandDispatcher<>(mapper, OrderModel.class, UUID::fromString,
            new ReactiveWritePorts<>(savePort, updatePort, deletePort), noopActing(), CommandWriteCheck.none());
    }

    private ReactiveMessageCommandDispatcher<UUID, OrderModel> restoringDispatcher() {

        return new ReactiveMessageCommandDispatcher<>(mapper, OrderModel.class, UUID::fromString,
            new ReactiveWritePorts<>(savePort, updatePort, deletePort, restorePort), noopActing(),
            CommandWriteCheck.none());
    }

    private static ReactiveInboundActing noopActing() {

        return new ReactiveInboundActing(InboundTenantBinder.noop(), ReactiveInboundPrincipalBinder.noop(),
            MessagingPrincipal.anonymous());
    }

    private static EventMessage message(final EventType type, final String entityId) {

        return new EventMessage(type, ENTITY_TYPE, entityId, PAYLOAD, WHEN);
    }

    private static EventMessage tenantMessage() {

        return new EventMessage(EventType.CREATED, ENTITY_TYPE, "", PAYLOAD, WHEN, TENANT);
    }

    /** Records every tenant bound and whether the scope was closed. */
    private static final class RecordingTenantBinder implements InboundTenantBinder {

        /** The tenants passed to {@link #bind(String)}. */
        private final List<String> bound = new ArrayList<>();

        /** Whether the returned scope was closed. */
        private boolean cleared;

        @Override
        public Scope bind(final @Nullable String tenant) {

            if (tenant != null) {

                bound.add(tenant);
            }
            return () -> cleared = true;
        }
    }

    private record OrderModel(@Nullable UUID id, String sku) implements Identifiable<UUID> {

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

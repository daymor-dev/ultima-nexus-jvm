/*
 * Copyright (C) 2026 daymor.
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
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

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
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundPrincipal;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundTenantBinder;
import dev.daymor.ultimanexus.jvm.application.contract.event.MessagingPrincipal;
import dev.daymor.ultimanexus.jvm.application.contract.event.ReactiveInboundPrincipalBinder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

/**
 * Unit tests for {@link ReactiveActionCommandDispatcher}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class ReactiveActionCommandDispatcherTest {

    /** Serialized payload carried by the inbound messages. */
    private static final String PAYLOAD = "serialized-command";

    /** Entity-type routing discriminator carried by the messages. */
    private static final String ENTITY_TYPE = "TicketEntity";

    /** Fixed publish instant carried by the messages. */
    private static final Instant WHEN = Instant.parse("2026-02-03T10:15:30Z");

    /** Sample tenant carried by the tenant-bearing message. */
    private static final String TENANT = "acme";

    /** The failure text of the message the consumer refuses. */
    private static final String REFUSED = "refused";

    /** The operation label written to the log. */
    private static final String OPERATION = "retitle";

    /** The configured principal the action acts as. */
    private static final MessagingPrincipal ACTING = new MessagingPrincipal("importer", Set.of("COURIER"));

    /** Inbound mapper rebuilding the command from a payload. */
    @Mock
    private InboundEventMessageMapper mapper;

    @Test
    void shouldRebuildCommandAndRunUseCaseWhenCommandReceived() {

        final EventMessage message = message();
        final RetitleCommand command = new RetitleCommand("a");
        given(mapper.toModel(message, RetitleCommand.class)).willReturn(command);
        final List<RetitleCommand> invoked = new ArrayList<>();

        StepVerifier
            .create(dispatcher(recording(invoked), new RecordingBinder(), MessagingPrincipal.anonymous())
                .onCommand(message))
            .verifyComplete();

        assertThat(invoked).as("the use case ran with the rebuilt command").containsExactly(command);
    }

    @Test
    void shouldNotRunUseCaseUntilSubscribed() {

        final EventMessage message = message();
        final List<RetitleCommand> invoked = new ArrayList<>();

        dispatcher(recording(invoked), new RecordingBinder(), MessagingPrincipal.anonymous()).onCommand(message);

        assertThat(invoked).as("nothing runs before subscription").isEmpty();
    }

    @Test
    void shouldRunUseCaseAsConfiguredPrincipal() {

        final EventMessage message = message();
        given(mapper.toModel(message, RetitleCommand.class)).willReturn(new RetitleCommand("a"));
        final RecordingBinder binder = new RecordingBinder();

        StepVerifier.create(dispatcher(recording(new ArrayList<>()), binder, ACTING).onCommand(message))
            .verifyComplete();

        assertThat(binder.principals).as("the action acts as the configured principal").containsExactly(ACTING);
    }

    @Test
    void shouldNotBindAnUnconfiguredPrincipal() {

        final EventMessage message = message();
        given(mapper.toModel(message, RetitleCommand.class)).willReturn(new RetitleCommand("a"));
        final RecordingBinder binder = new RecordingBinder();

        StepVerifier
            .create(dispatcher(recording(new ArrayList<>()), binder, MessagingPrincipal.anonymous()).onCommand(message))
            .verifyComplete();

        assertThat(binder.principals).as("an unconfigured principal binds nothing").isEmpty();
    }

    @Test
    void shouldBindMessageTenantOnlyForTheCommandDuration() {

        final EventMessage message = tenantMessage();
        given(mapper.toModel(message, RetitleCommand.class)).willReturn(new RetitleCommand("a"));
        final List<String> bound = new ArrayList<>();
        final AtomicInteger closed = new AtomicInteger();
        final InboundTenantBinder tenants = tenant -> {

            bound.add(tenant);
            return closed::incrementAndGet;
        };

        StepVerifier
            .create(new ReactiveActionCommandDispatcher<>(mapper, RetitleCommand.class,
                command -> JdkFlowAdapter.publisherToFlowPublisher(Mono.empty()), tenants,
                ReactiveInboundPrincipalBinder.noop(), MessagingPrincipal.anonymous()).onCommand(message))
            .verifyComplete();

        assertThat(bound).as("the message tenant is bound").containsExactly(TENANT);
        assertThat(closed).as("the binding is released on completion").hasValue(1);
    }

    @Test
    void shouldReleaseTenantWhenUseCaseFails() {

        final EventMessage message = tenantMessage();
        given(mapper.toModel(message, RetitleCommand.class)).willReturn(new RetitleCommand("a"));
        final AtomicInteger closed = new AtomicInteger();
        final InboundTenantBinder tenants = tenant -> closed::incrementAndGet;

        StepVerifier
            .create(new ReactiveActionCommandDispatcher<>(mapper, RetitleCommand.class,
                command -> JdkFlowAdapter.publisherToFlowPublisher(Mono.error(new IllegalStateException(REFUSED))),
                tenants, ReactiveInboundPrincipalBinder.noop(), MessagingPrincipal.anonymous()).onCommand(message))
            .expectError(IllegalStateException.class)
            .verify();

        assertThat(closed).as("the binding is released on failure").hasValue(1);
    }

    @Test
    void shouldErrorWhenPayloadCannotBeRebuilt() {

        final EventMessage message = message();
        given(mapper.toModel(message, RetitleCommand.class)).willThrow(new IllegalArgumentException("bad payload"));

        StepVerifier
            .create(dispatcher(recording(new ArrayList<>()), new RecordingBinder(), MessagingPrincipal.anonymous())
                .onCommand(message))
            .expectError(IllegalArgumentException.class)
            .verify();
    }

    @Test
    void shouldKeepConsumingAfterRefusingOneMessage() {

        final EventMessage refused = message();
        final EventMessage admitted = new EventMessage(EventType.UPDATED, ENTITY_TYPE, "2", "other", WHEN);
        given(mapper.toModel(refused, RetitleCommand.class)).willThrow(new IllegalArgumentException(REFUSED));
        given(mapper.toModel(admitted, RetitleCommand.class)).willReturn(new RetitleCommand("b"));
        final List<RetitleCommand> invoked = new ArrayList<>();

        final Mono<Void> consumed
            = dispatcher(recording(invoked), new RecordingBinder(), MessagingPrincipal.anonymous()).function(OPERATION)
                .apply(Flux.just(MessageBuilder.withPayload(refused).build(),
                    MessageBuilder.withPayload(admitted).build()));

        StepVerifier.create(consumed).verifyComplete();

        assertThat(invoked).as("the message after the refused one is still consumed")
            .containsExactly(new RetitleCommand("b"));
    }

    private ReactiveActionCommandDispatcher<RetitleCommand> dispatcher(
        final Function<RetitleCommand, Flow.Publisher<?>> useCase, final ReactiveInboundPrincipalBinder binder,
        final InboundPrincipal principal) {

        return new ReactiveActionCommandDispatcher<>(mapper, RetitleCommand.class, useCase, InboundTenantBinder.noop(),
            binder, principal);
    }

    private static Function<RetitleCommand, Flow.Publisher<?>> recording(final List<RetitleCommand> invoked) {

        return command -> JdkFlowAdapter.publisherToFlowPublisher(Mono.fromRunnable(() -> invoked.add(command)));
    }

    private static EventMessage message() {

        return new EventMessage(EventType.UPDATED, ENTITY_TYPE, "1", PAYLOAD, WHEN);
    }

    private static EventMessage tenantMessage() {

        return new EventMessage(EventType.UPDATED, ENTITY_TYPE, "1", PAYLOAD, WHEN, TENANT);
    }

    /**
     * The sample action command.
     *
     * @param title the new title.
     */
    private record RetitleCommand(String title) {}

    /** Records every principal the work was bound to and passes the work through. */
    private static final class RecordingBinder implements ReactiveInboundPrincipalBinder {

        /** The principals passed to {@link #bind}. */
        private final List<InboundPrincipal> principals = new ArrayList<>();

        @Override
        public <T> Flow.Publisher<T> bind(final InboundPrincipal principal, final Flow.Publisher<T> work) {

            principals.add(principal);
            return work;
        }
    }
}

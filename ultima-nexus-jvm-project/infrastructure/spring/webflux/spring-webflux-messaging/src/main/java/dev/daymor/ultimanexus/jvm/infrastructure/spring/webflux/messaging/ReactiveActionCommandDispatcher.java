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

import java.util.Objects;
import java.util.concurrent.Flow;
import java.util.function.Function;

import org.springframework.messaging.Message;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundEventMessageMapper;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundPrincipal;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundTenantBinder;
import dev.daymor.ultimanexus.jvm.application.contract.event.ReactiveInboundPrincipalBinder;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Drives one reactive business-action use case from inbound {@link EventMessage}s, the non-blocking peer of
 * {@code ActionCommandDispatcher}.
 *
 * <p>
 * A business action a user writes on a domain record is generated as a reactive use case whose {@code invoke}
 * returns a {@link Flow.Publisher}. This dispatcher binds that use case to a message: it deserializes the inbound
 * payload into the action's command record and subscribes to the publisher the use case returns, exactly as the
 * reactive controller does after binding a request body. The result is discarded - a messaging command is
 * fire-and-forget - and the returned {@link Mono} completes when the use case has, so an error reaches it.
 * </p>
 *
 * <p>
 * A message carries no signed-in user and nothing ambient survives Reactor, so the action acts as the configured
 * principal through the {@link ReactiveInboundPrincipalBinder}: the principal is written to the Reactor context of
 * the action's own subscription, where the use case of an {@code @OwnedBy} entity reads the ownership scope it loads
 * and writes in. A row the principal does not own therefore answers as one that does not exist. An unconfigured
 * principal binds nothing and acts as an anonymous caller would. Each message's tenant is restored for the command's
 * reactive duration with {@link Mono#using}, so a pooled event-loop thread never carries one message's tenant into
 * the next.
 * </p>
 *
 * <p>
 * {@link #function(String)} handles an error per message: a refused or failing message is logged at error level and
 * skipped, and the next message is still consumed. A reactive {@code Function} does not take part in the binder's
 * retry, error channel or dead-letter handling, which apply to imperative message handlers only, and an error that
 * escaped it would cancel the binding's subscription and leave it without a consumer until restart.
 * </p>
 *
 * <p>
 * This class knows nothing about Kafka, RabbitMQ or Spring Cloud Stream: a generated per-action function bean
 * unwraps the transport message, so the same logic serves any binder.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveActionCommandDispatcher<TicketRetitleCommand> dispatcher = new ReactiveActionCommandDispatcher<>(mapper,
 *     TicketRetitleCommand.class, retitleUseCase::invoke, tenantBinder, principalBinder, principal);
 *
 * Mono<Void> done = dispatcher.onCommand(retitleMessage); // payload -> command -> use case, as the principal
 * }
 *
 * @param  <C> the action's command type.
 * @author     Malcolm Rozé
 * @see        ReactiveMessageCommandDispatcher
 * @see        ReactiveInboundPrincipalBinder
 * @since      0.9.0
 */
public final class ReactiveActionCommandDispatcher<C> {

    /** The name of the message argument rejected when {@code null}. */
    private static final String MESSAGE_ARG = "message";

    /** Rebuilds the command from a message payload. */
    private final InboundEventMessageMapper mapper;

    /** The command type each payload is deserialized into. */
    private final Class<C> commandClass;

    /** The action use case the deserialized command drives. */
    private final Function<C, Flow.Publisher<?>> useCase;

    /** Re-establishes the message's tenant for the command's duration. */
    private final InboundTenantBinder tenantBinder;

    /** Makes the configured principal the acting one for the command's subscription. */
    private final ReactiveInboundPrincipalBinder principalBinder;

    /** The principal the action acts as. */
    private final InboundPrincipal principal;

    /**
     * Creates a dispatcher for one action's reactive use case.
     *
     * @param mapper          the inbound mapper rebuilding the command, never {@code null}.
     * @param commandClass    the action command type, never {@code null}.
     * @param useCase         the action use case's {@code invoke}, never {@code null}.
     * @param tenantBinder    the binder re-establishing the message's tenant, never {@code null}.
     * @param principalBinder the binder making the principal the acting one, never {@code null}.
     * @param principal       the principal the action acts as, never {@code null}.
     */
    public ReactiveActionCommandDispatcher(
        final InboundEventMessageMapper mapper, final Class<C> commandClass,
        final Function<C, Flow.Publisher<?>> useCase, final InboundTenantBinder tenantBinder,
        final ReactiveInboundPrincipalBinder principalBinder, final InboundPrincipal principal) {

        this.mapper = Objects.requireNonNull(mapper, "mapper");
        this.commandClass = Objects.requireNonNull(commandClass, "commandClass");
        this.useCase = Objects.requireNonNull(useCase, "useCase");
        this.tenantBinder = Objects.requireNonNull(tenantBinder, "tenantBinder");
        this.principalBinder = Objects.requireNonNull(principalBinder, "principalBinder");
        this.principal = Objects.requireNonNull(principal, "principal");
    }

    /**
     * Rebuilds the action command from the message and runs the use case, discarding the result.
     *
     * @param  message the inbound action command, never {@code null}.
     * @return         a {@code Mono} completing when the use case has run, erroring when the payload cannot be
     *                 rebuilt or the use case fails.
     */
    public Mono<Void> onCommand(final EventMessage message) {

        Objects.requireNonNull(message, MESSAGE_ARG);

        return Mono
            .using(() -> tenantBinder.bind(message.tenant()), scope -> run(message), InboundTenantBinder.Scope::close)
            .contextWrite(InboundTenantContext.of(message.tenant()));
    }

    /**
     * Returns a function that unwraps each inbound message and runs the action, for binding to a broker destination
     * as a reactive consumer.
     *
     * @param  operation the action's label written to the log when a message is refused, never {@code null}.
     * @return           the action function.
     */
    public Function<Flux<Message<EventMessage>>, Mono<Void>> function(final String operation) {

        Objects.requireNonNull(operation, "operation");

        return flux -> RefusedMessageSkipper.consume(flux, this::onCommand, operation);
    }

    private Mono<Void> run(final EventMessage message) {

        final Flow.Publisher<?> work = useCase.apply(mapper.toModel(message, commandClass));

        if (!principal.configured()) {

            return ReactorFlow.toFlux(work).then();
        }
        return ReactorFlow.toFlux(principalBinder.bind(principal, work)).then();
    }
}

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

package dev.daymor.ultimanexus.jvm.infrastructure.event.consumer.messaging;

import java.util.Objects;
import java.util.function.Consumer;

import org.springframework.messaging.Message;

import dev.daymor.ultimanexus.jvm.application.contract.action.Invocable;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundEventMessageMapper;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundTenantBinder;

/**
 * Drives one business-action use case from inbound {@link EventMessage}s,
 * the broker-neutral peer of a business-action REST endpoint.
 *
 * <p>
 * A business action a user writes on a domain record — {@code ship},
 * {@code retitle}, {@code approve} — is generated as a transport-neutral
 * {@link Invocable} use case. This dispatcher binds that use case to a
 * message: it deserializes the inbound payload into the action's command
 * record (carrying the action's parameters and, for an instance action,
 * the target id) and calls {@link Invocable#invoke(Object)}, exactly as a
 * controller would after binding a request body. The action's result is
 * discarded — a messaging command is fire-and-forget — so a read-only
 * (query) action does not belong here; only mutating actions are wired.
 * </p>
 *
 * <p>
 * Like {@link MessageCommandDispatcher} it knows nothing about Kafka,
 * RabbitMQ, or Spring Cloud Stream: a generated per-action consumer bean
 * unwraps the transport message and calls {@link #onCommand(EventMessage)}
 * here, so the same logic serves any binder. Each instance is bound to a
 * single action's use case and command type.
 * </p>
 *
 * {@snippet :
 * ActionCommandDispatcher<TicketRetitleCommand> dispatcher
 *     = new ActionCommandDispatcher<>(mapper, TicketRetitleCommand.class, ticketRetitleUseCase);
 *
 * dispatcher.onCommand(retitleMessage); // payload -> TicketRetitleCommand -> use case.invoke
 * }
 *
 * @param  <C> the action's command type.
 * @author     Malcolm Rozé
 * @see        Invocable
 * @see        MessageCommandDispatcher
 * @since      0.9.0
 */
public final class ActionCommandDispatcher<C> {

    /** The name of the message argument rejected when {@code null}. */
    private static final String MESSAGE_ARG = "message";

    /** Rebuilds the command from a message payload. */
    private final InboundEventMessageMapper mapper;

    /** The command type each payload is deserialized into. */
    private final Class<C> commandClass;

    /** The action use case the deserialized command drives. */
    private final Invocable<C, ?> useCase;

    /** Re-establishes the message's tenant for the command's duration. */
    private final InboundTenantBinder tenantBinder;

    /**
     * Creates a dispatcher for one action's use case with no tenant
     * binding — equivalent to passing {@link InboundTenantBinder#noop()}.
     *
     * @param mapper       the inbound mapper rebuilding the command, never
     *                     {@code null}.
     * @param commandClass the action command type, never {@code null}.
     * @param useCase      the action use case, never {@code null}.
     */
    public ActionCommandDispatcher(
        final InboundEventMessageMapper mapper, final Class<C> commandClass, final Invocable<C, ?> useCase) {

        this(mapper, commandClass, useCase, InboundTenantBinder.noop());
    }

    /**
     * Creates a dispatcher for one action's use case, restoring each
     * inbound message's tenant for the command's duration.
     *
     * @param mapper       the inbound mapper rebuilding the command, never
     *                     {@code null}.
     * @param commandClass the action command type, never {@code null}.
     * @param useCase      the action use case, never {@code null}.
     * @param tenantBinder the binder re-establishing the message's
     *                     tenant, never {@code null}.
     */
    public ActionCommandDispatcher(
        final InboundEventMessageMapper mapper, final Class<C> commandClass, final Invocable<C, ?> useCase,
        final InboundTenantBinder tenantBinder) {

        this.mapper = Objects.requireNonNull(mapper, "mapper");
        this.commandClass = Objects.requireNonNull(commandClass, "commandClass");
        this.useCase = Objects.requireNonNull(useCase, "useCase");
        this.tenantBinder = Objects.requireNonNull(tenantBinder, "tenantBinder");
    }

    /**
     * Rebuilds the action command from the message and invokes the use
     * case, discarding the result.
     *
     * @param message the inbound action command, never {@code null}.
     */
    @SuppressWarnings("try")
    public void onCommand(final EventMessage message) {

        Objects.requireNonNull(message, MESSAGE_ARG);

        try (InboundTenantBinder.Scope ignored = tenantBinder.bind(message.tenant())) {

            useCase.invoke(mapper.toModel(message, commandClass));
        }
    }

    /**
     * Returns a consumer that unwraps an inbound message and invokes the
     * action, for binding to a broker destination.
     *
     * @return the action consumer.
     */
    public Consumer<Message<EventMessage>> consumer() {

        return message -> onCommand(message.getPayload());
    }
}

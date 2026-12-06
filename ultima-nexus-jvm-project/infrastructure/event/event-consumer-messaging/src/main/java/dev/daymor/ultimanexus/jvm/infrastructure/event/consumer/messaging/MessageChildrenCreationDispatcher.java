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

import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundEventMessageMapper;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundTenantBinder;
import dev.daymor.ultimanexus.jvm.application.contract.writable.ChildrenCreatable;
import dev.daymor.ultimanexus.jvm.application.contract.writable.CommandWriteCheck;
import dev.daymor.ultimanexus.jvm.application.contract.writable.ParentWithChildren;

/**
 * Drives the creation of a parent together with its children from an inbound
 * message.
 *
 * <p>
 * The message's payload names the parent and its children; the dispatcher
 * rebuilds it, binds the message's tenant, checks the parent and every child as a
 * create - restricted fields as the configured consumer principal, required
 * fields, constraints - and only then calls the use case, so a model refused by a
 * check stores nothing. The use case is the one a REST request drives: one
 * transaction, each child through its own service.
 * </p>
 *
 * {@snippet :
 *
 * var dispatcher = new MessageChildrenCreationDispatcher<>(mapper, ShelfWithBooksCommand.class,
 *     (shelf, books) -> useCase.create(shelf, books), InboundTenantBinder.noop(), CommandWriteCheck.none(),
 *     CommandWriteCheck.none());
 *
 * Consumer<Message<EventMessage>> consumer = dispatcher.createConsumer();
 * }
 *
 * @param  <R> The command type the body is rebuilt into.
 * @param  <P> The parent type.
 * @param  <C> The child type.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public final class MessageChildrenCreationDispatcher<R extends ParentWithChildren<P, C>, P, C> {

    /** The name of the message argument rejected when {@code null}. */
    private static final String MESSAGE_ARG = "message";

    /** Suppresses the spurious try-with-resources warning on the no-op tenant scope. */
    private static final String SUPPRESS_TRY = "try";

    /** Rebuilds the command from a message payload. */
    private final InboundEventMessageMapper mapper;

    /** The command type each body is deserialized into. */
    private final Class<R> commandClass;

    /** The use case storing the parent with its children. */
    private final ChildrenCreatable<P, C> useCase;

    /** Re-establishes the command's tenant for its duration. */
    private final InboundTenantBinder tenantBinder;

    /** Checks the parent as a create. */
    private final CommandWriteCheck<P> parentChecks;

    /** Checks each child as a create. */
    private final CommandWriteCheck<C> childChecks;

    /**
     * Creates a dispatcher.
     *
     * @param mapper       the inbound mapper rebuilding the command, never {@code null}.
     * @param commandClass the command type, never {@code null}.
     * @param useCase      the use case storing the parent with its children, never {@code null}.
     * @param tenantBinder the binder re-establishing the command's tenant, never {@code null}.
     * @param parentChecks the checks applied to the parent as a create, never {@code null}.
     * @param childChecks  the checks applied to each child as a create, never {@code null}.
     */
    public MessageChildrenCreationDispatcher(
        final InboundEventMessageMapper mapper, final Class<R> commandClass, final ChildrenCreatable<P, C> useCase,
        final InboundTenantBinder tenantBinder, final CommandWriteCheck<P> parentChecks,
        final CommandWriteCheck<C> childChecks) {

        this.mapper = Objects.requireNonNull(mapper, "mapper");
        this.commandClass = Objects.requireNonNull(commandClass, "commandClass");
        this.useCase = Objects.requireNonNull(useCase, "useCase");
        this.tenantBinder = Objects.requireNonNull(tenantBinder, "tenantBinder");
        this.parentChecks = Objects.requireNonNull(parentChecks, "parentChecks");
        this.childChecks = Objects.requireNonNull(childChecks, "childChecks");
    }

    /**
     * Rebuilds the command from the message, checks the parent and every child,
     * and creates them together.
     *
     * @param message the inbound create command, never {@code null}.
     */
    @SuppressWarnings(SUPPRESS_TRY)
    public void onCreate(final EventMessage message) {

        Objects.requireNonNull(message, MESSAGE_ARG);

        try (InboundTenantBinder.Scope ignored = tenantBinder.bind(message.tenant())) {

            final R command = mapper.toModel(message, commandClass);
            parentChecks.checkCreate(command.parent());
            command.children().forEach(childChecks::checkCreate);
            useCase.create(command.parent(), command.children());
        }
    }

    /**
     * Returns a consumer that unwraps an inbound message and creates the parent
     * with its children, for binding to a broker destination.
     *
     * @return the create consumer.
     */
    public Consumer<Message<EventMessage>> createConsumer() {

        return message -> onCreate(message.getPayload());
    }
}

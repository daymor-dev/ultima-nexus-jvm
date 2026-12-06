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

import java.io.Serializable;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.Flow;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;

import org.springframework.messaging.Message;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundEventMessageMapper;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundTenantBinder;
import dev.daymor.ultimanexus.jvm.application.contract.event.MessagingPrincipal;
import dev.daymor.ultimanexus.jvm.application.contract.event.ReactiveInboundPrincipalBinder;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.contract.writable.CommandWriteCheck;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortDeleteById;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortRestoreById;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortSave;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortUpdateById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Drives an entity's reactive write use cases from inbound
 * {@link EventMessage}s, the broker-neutral heart of the reactive
 * message-driven input adapter.
 *
 * <p>
 * The reactive peer of {@code MessageCommandDispatcher}: each method maps
 * one operation and returns a {@link Mono} completing when the use case
 * has run, so a Spring Cloud Stream
 * {@code Function<Flux<Message<EventMessage>>, Mono<Void>>} binding drives
 * it without ever blocking the event loop. A save command rebuilds the
 * model from the payload and calls {@link ReactiveInputPortSave}; an
 * update does the same and calls {@link ReactiveInputPortUpdateById} with
 * the id parsed from {@link EventMessage#entityId()}; a delete parses the
 * id and calls {@link ReactiveInputPortDeleteById} without a payload; a
 * restore does the same against {@link ReactiveInputPortRestoreById} and
 * brings a soft-deleted row back. The
 * reactive port returns a {@link java.util.concurrent.Flow.Publisher},
 * which the dispatcher bridges to a {@link Flux} with
 * {@code ReactorFlow.toFlux}
 * and reduces to a completion {@code Mono}, so an error reaches the
 * {@code Mono} that {@code onSave}, {@code onUpdate}, {@code onDelete} and
 * {@code onRestore} return.
 * </p>
 *
 * <p>
 * The function methods ({@code saveFunction} and its peers) handle an
 * error per message: a refused or failing message is logged at error
 * level and skipped, and the next message is still consumed. A reactive
 * {@code Function} does not take part in the binder's retry, error channel
 * or dead-letter handling, which apply to imperative message handlers
 * only, and an error that escaped the function would cancel the binding's
 * subscription and leave it without a consumer until restart. A
 * deployment that needs dead-lettering applies it to the {@code Mono}
 * returned by the dispatcher's own methods.
 * </p>
 *
 * <p>
 * This class knows nothing about Kafka, RabbitMQ, or Spring Cloud Stream:
 * the generated per-operation function beans unwrap the transport message
 * and call the matching method here. Every command runs through the
 * {@link ReactiveInboundActing} it was given, the single place that
 * restores the message's tenant for the command's reactive duration,
 * makes the configured messaging principal the acting one in the Reactor
 * context of the command's own subscription, and carries the ownership
 * scope: an audit stamp or a history revision written under a save, an
 * update or a delete therefore records that principal, exactly as under
 * the patch, bulk and action commands.
 * </p>
 *
 * <p>
 * Each rebuilt model runs through the entity's {@link CommandWriteCheck}
 * before it reaches a port, inside the per-message work: a restricted field
 * the configured consumer principal may not write, a missing one a create
 * must carry, or a violated Bean Validation constraint errors that message's
 * {@code Mono} and nothing is written.
 * </p>
 *
 * <p>
 * An entity whose rows belong to a subject is driven through
 * {@link ReactiveOwnedWritePorts} with the {@link OwnershipScope} its acting
 * context carries, which every command passes to the scoped
 * port: a message writes and changes only that principal's rows, and an
 * id belonging to somebody else answers as an id that does not exist.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveWritePorts<UUID, OrderModel> ports = new ReactiveWritePorts<>(savePort, updatePort, deletePort, restorePort);
 * ReactiveInboundActing acting = new ReactiveInboundActing(tenantBinder, principalBinder, principal);
 * ReactiveMessageCommandDispatcher<UUID, OrderModel> dispatcher
 *     = new ReactiveMessageCommandDispatcher<>(mapper, OrderModel.class, UUID::fromString, ports, acting, writeChecks);
 *
 * dispatcher.onSave(saveMessage);     // rebuild model -> ReactiveInputPortSave.save
 * dispatcher.onUpdate(updateMessage); // rebuild model -> ReactiveInputPortUpdateById.updateById
 * dispatcher.onDelete(deleteMessage); // parse id -> ReactiveInputPortDeleteById.deleteById
 * dispatcher.onRestore(restoreMessage); // parse id -> ReactiveInputPortRestoreById.restoreById
 * }
 *
 * @param  <I> the entity identifier type.
 * @param  <M> the entity model type.
 * @author     Malcolm Rozé
 * @see        InboundEventMessageMapper
 * @see        ReactiveWritePorts
 * @since      0.9.0
 */
public final class ReactiveMessageCommandDispatcher<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>> {

    /** The save operation's label in diagnostics. */
    private static final String SAVE_OPERATION = "save";

    /** The update operation's label in diagnostics. */
    private static final String UPDATE_OPERATION = "update";

    /** The delete operation's label in diagnostics. */
    private static final String DELETE_OPERATION = "delete";

    /** The restore operation's label in diagnostics. */
    private static final String RESTORE_OPERATION = "restore";

    /** The name of the ports argument rejected when {@code null}. */
    private static final String PORTS_ARG = "ports";

    /** The name of the acting-context argument rejected when {@code null}. */
    private static final String ACTING_ARG = "acting";

    /** The name of the message argument rejected when {@code null}. */
    private static final String MESSAGE_ARG = "message";

    /** Rebuilds the model from a message payload. */
    private final InboundEventMessageMapper mapper;

    /** The model type each payload is deserialized into. */
    private final Class<M> modelClass;

    /** Parses a message's id string into the concrete id type. */
    private final Function<String, I> idParser;

    /** The write commands the inbound messages drive. */
    private final ReactiveWriteCommands<I, M> commands;

    /** Restores the message's tenant, the acting principal and, for an owned entity, the ownership scope. */
    private final ReactiveInboundActing acting;

    /** Refuses the restricted-field writes the consumer principal may not make, and invalid models. */
    private final CommandWriteCheck<M> writeChecks;

    /**
     * Creates a dispatcher over an entity's reactive write use cases that
     * acts as an anonymous caller, in no tenant, and checks no written
     * model.
     *
     * @param mapper     the inbound mapper rebuilding the model, never
     *                   {@code null}.
     * @param modelClass the model type, never {@code null}.
     * @param idParser   the id-string parser for the concrete id type,
     *                   never {@code null}.
     * @param ports      the reactive write use cases each command drives,
     *                   never {@code null}; an absent port disables its
     *                   command.
     */
    public ReactiveMessageCommandDispatcher(
        final InboundEventMessageMapper mapper, final Class<M> modelClass, final Function<String, I> idParser,
        final ReactiveWritePorts<I, M> ports) {

        this(mapper, modelClass, idParser, ports, new ReactiveInboundActing(InboundTenantBinder.noop(),
            ReactiveInboundPrincipalBinder.noop(), MessagingPrincipal.anonymous()), CommandWriteCheck.none());
    }

    /**
     * Creates a dispatcher over an entity's reactive write use cases, running
     * each command in the tenant and as the principal the acting context
     * carries and checking each written model's restricted fields.
     *
     * <p>
     * A {@code null} port in {@code ports} disables the matching command:
     * a binding that carries only save leaves the others {@code null}, and
     * calling the disabled method throws.
     * </p>
     *
     * @param mapper      the inbound mapper rebuilding the model, never
     *                    {@code null}.
     * @param modelClass  the model type, never {@code null}.
     * @param idParser    the id-string parser for the concrete id type,
     *                    never {@code null}.
     * @param ports       the reactive write use cases each command
     *                    drives, never {@code null}.
     * @param acting      the tenant, principal and ownership-scope context,
     *                    never {@code null}.
     * @param writeChecks the restricted-field and constraint checks
     *                    applied to each written model, as the configured
     *                    consumer principal, never {@code null}.
     */
    public ReactiveMessageCommandDispatcher(
        final InboundEventMessageMapper mapper, final Class<M> modelClass, final Function<String, I> idParser,
        final ReactiveWritePorts<I, M> ports, final ReactiveInboundActing acting,
        final CommandWriteCheck<M> writeChecks) {

        this(mapper, modelClass, idParser, ReactiveWriteCommands.unscoped(Objects.requireNonNull(ports, PORTS_ARG)),
            acting, writeChecks);
    }

    /**
     * Creates a dispatcher over an owned entity's scope-taking reactive write
     * use cases, acting in the scope the acting context carries.
     *
     * <p>
     * The scope is resolved once from the configured messaging principal and
     * handed to every command as an argument, because a message carries no
     * signed-in user and nothing ambient survives Reactor.
     * </p>
     *
     * @param  mapper                   the inbound mapper rebuilding the
     *                                  model, never {@code null}.
     * @param  modelClass               the model type, never {@code null}.
     * @param  idParser                 the id-string parser for the
     *                                  concrete id type, never {@code null}.
     * @param  ports                    the scope-taking write use cases
     *                                  each command drives, never
     *                                  {@code null}.
     * @param  acting                   the tenant, principal and ownership
     *                                  scope every command acts in, never
     *                                  {@code null}.
     * @param  writeChecks              the restricted-field and constraint
     *                                  checks applied to each written model,
     *                                  as the configured consumer principal,
     *                                  never {@code null}.
     * @throws IllegalArgumentException when {@code acting} carries no
     *                                  ownership scope.
     */
    public ReactiveMessageCommandDispatcher(
        final InboundEventMessageMapper mapper, final Class<M> modelClass, final Function<String, I> idParser,
        final ReactiveOwnedWritePorts<I, M> ports, final ReactiveInboundActing acting,
        final CommandWriteCheck<M> writeChecks) {

        this(mapper, modelClass, idParser,
            ReactiveWriteCommands.scoped(Objects.requireNonNull(ports, PORTS_ARG),
                Objects.requireNonNull(acting, ACTING_ARG)
                    .scope()
                    .orElseThrow(() -> new IllegalArgumentException("An owned entity's acting context needs a scope"))),
            acting, writeChecks);
    }

    private ReactiveMessageCommandDispatcher(
        final InboundEventMessageMapper mapper, final Class<M> modelClass, final Function<String, I> idParser,
        final ReactiveWriteCommands<I, M> commands, final ReactiveInboundActing acting,
        final CommandWriteCheck<M> writeChecks) {

        this.mapper = Objects.requireNonNull(mapper, "mapper");
        this.modelClass = Objects.requireNonNull(modelClass, "modelClass");
        this.idParser = Objects.requireNonNull(idParser, "idParser");
        this.commands = commands;
        this.acting = Objects.requireNonNull(acting, ACTING_ARG);
        this.writeChecks = Objects.requireNonNull(writeChecks, "writeChecks");
    }

    /**
     * Rebuilds the model from the message and saves it reactively.
     *
     * @param  message the inbound save command, never {@code null}.
     * @return         a {@code Mono} completing when the save has run.
     */
    public Mono<Void> onSave(final EventMessage message) {

        Objects.requireNonNull(message, MESSAGE_ARG);
        final Function<M, Flow.Publisher<?>> savePort = requirePort(commands.save(), SAVE_OPERATION);

        return bound(message, () -> {

            final M model = mapper.toModel(message, modelClass);
            writeChecks.checkCreate(model);
            return savePort.apply(model);
        });
    }

    /**
     * Rebuilds the model from the message and updates the entity the
     * message's id refers to.
     *
     * @param  message the inbound update command, never {@code null}.
     * @return         a {@code Mono} completing when the update has run.
     */
    public Mono<Void> onUpdate(final EventMessage message) {

        Objects.requireNonNull(message, MESSAGE_ARG);
        final BiFunction<I, M, Flow.Publisher<?>> updatePort = requirePort(commands.update(), UPDATE_OPERATION);

        return bound(message, () -> {

            final M model = mapper.toModel(message, modelClass);
            writeChecks.checkReplace(model);
            return updatePort.apply(idParser.apply(message.entityId()), model);
        });
    }

    /**
     * Deletes the entity the message's id refers to.
     *
     * @param  message the inbound delete command, never {@code null}.
     * @return         a {@code Mono} completing when the delete has run.
     */
    public Mono<Void> onDelete(final EventMessage message) {

        Objects.requireNonNull(message, MESSAGE_ARG);
        final Function<I, Flow.Publisher<?>> deletePort = requirePort(commands.delete(), DELETE_OPERATION);

        return bound(message, () -> deletePort.apply(idParser.apply(message.entityId())));
    }

    /**
     * Restores the soft-deleted entity the message's id refers to.
     *
     * <p>
     * A messaging restore is a fire-and-forget command with no payload: it parses the id and calls the restore use
     * case, which signals {@code NotFoundException} when no soft-deleted row carries the id. For an owned entity the
     * use case runs in the scope of the configured principal, so an id belonging to somebody else answers as an id
     * that does not exist.
     * </p>
     *
     * @param  message the inbound restore command, never {@code null}.
     * @return         a {@code Mono} completing when the restore has run.
     */
    public Mono<Void> onRestore(final EventMessage message) {

        Objects.requireNonNull(message, MESSAGE_ARG);
        final Function<I, Flow.Publisher<?>> restorePort = requirePort(commands.restore(), RESTORE_OPERATION);

        return bound(message, () -> restorePort.apply(idParser.apply(message.entityId())));
    }

    /**
     * Returns a function that unwraps each inbound message and saves it,
     * for binding to a broker destination as a reactive consumer.
     *
     * @return the save function.
     */
    public Function<Flux<Message<EventMessage>>, Mono<Void>> saveFunction() {

        return flux -> RefusedMessageSkipper.consume(flux, this::onSave, SAVE_OPERATION);
    }

    /**
     * Returns a function that unwraps each inbound message and updates the
     * targeted entity, for binding to a broker destination as a reactive
     * consumer.
     *
     * @return the update function.
     */
    public Function<Flux<Message<EventMessage>>, Mono<Void>> updateFunction() {

        return flux -> RefusedMessageSkipper.consume(flux, this::onUpdate, UPDATE_OPERATION);
    }

    /**
     * Returns a function that unwraps each inbound message and deletes the
     * targeted entity, for binding to a broker destination as a reactive
     * consumer.
     *
     * @return the delete function.
     */
    public Function<Flux<Message<EventMessage>>, Mono<Void>> deleteFunction() {

        return flux -> RefusedMessageSkipper.consume(flux, this::onDelete, DELETE_OPERATION);
    }

    /**
     * Returns a function that unwraps each inbound message and restores the
     * targeted soft-deleted entity, for binding to a broker destination as a
     * reactive consumer.
     *
     * @return the restore function.
     */
    public Function<Flux<Message<EventMessage>>, Mono<Void>> restoreFunction() {

        return flux -> RefusedMessageSkipper.consume(flux, this::onRestore, RESTORE_OPERATION);
    }

    private Mono<Void> bound(final EventMessage message, final Supplier<Flow.Publisher<?>> work) {

        return acting.run(message, () -> discardingElements(work.get())).then();
    }

    /**
     * Types a command's publisher by its elements as {@code Object}: the result is only completed, never read, so no
     * element is ever cast to a type it is not.
     *
     * @param  publisher the command's publisher.
     * @return           the same publisher, typed by {@code Object}.
     */
    @SuppressWarnings("unchecked")
    private static Flow.Publisher<Object> discardingElements(final Flow.Publisher<?> publisher) {

        return (Flow.Publisher<Object>) publisher;
    }

    private static <P> P requirePort(final Optional<P> port, final String operation) {

        return port.orElseThrow(
            () -> new IllegalStateException("Reactive messaging input does not carry the " + operation + " operation"));
    }
}

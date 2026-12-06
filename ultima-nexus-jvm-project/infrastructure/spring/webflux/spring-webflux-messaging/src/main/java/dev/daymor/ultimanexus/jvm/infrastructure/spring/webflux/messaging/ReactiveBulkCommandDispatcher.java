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
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.Flow;
import java.util.function.Function;
import java.util.function.Supplier;

import org.springframework.messaging.Message;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundEventMessageMapper;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.contract.writable.CommandWriteCheck;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.event.consumer.messaging.BulkDispatchPolicy;

/**
 * Drives an entity's reactive body-driven bulk use cases from inbound {@link EventMessage}s, the non-blocking peer of
 * {@code BulkCommandDispatcher} and of the {@code /entities/bulk} REST surface.
 *
 * <p>
 * A bulk command carries a JSON array in its payload - the item models for {@code saveAll} and {@code updateAll}, the
 * id values for {@code deleteAllById} - which the mapper rebuilds. The dispatcher applies the entity's
 * {@link BulkDispatchPolicy}: the same {@code BulkLimits} the REST controller resolves from the {@code @Bulk}
 * configuration, so the two transports share one safety cap that bounds the batch size, and the declared delivery
 * semantic, shared with the blocking dispatcher:
 * </p>
 * <ul>
 * <li>{@code ATOMIC} - the batch runs all-or-nothing; if any item fails, the returned {@code Mono} errors with a
 * {@code BulkMessageException}, so the failure is never lost.</li>
 * <li>{@code BEST_EFFORT} - successful items commit and failed items are logged at {@code WARN}; the {@code Mono}
 * completes.</li>
 * </ul>
 *
 * <p>
 * Before anything is written, every item of a {@code saveAll} or {@code updateAll} batch passes the entity's
 * {@link CommandWriteCheck} as the configured consumer principal, so an item supplying a restricted field that
 * principal may not write refuses the whole batch whatever the delivery semantic. An entity whose rows belong to a
 * subject is driven through {@link ReactiveOwnedBulkPorts} in the {@link OwnershipScope} of the configured messaging
 * principal. The tenant and the principal are restored for the command's reactive duration by
 * {@link ReactiveInboundActing}.
 * </p>
 *
 * <p>
 * The function methods handle an error per message: a refused or failing message, an atomic batch with a failed item
 * included, is logged at error level and skipped, and the next message is still consumed. A reactive {@code Function}
 * does not take part in the binder's retry, error channel or dead-letter handling, which apply to imperative message
 * handlers only, and an error that escaped it would cancel the binding's subscription. A deployment that needs
 * dead-lettering applies it to the {@code Mono} the {@code on...} methods return.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveBulkPorts<UUID, NoteModel> ports = new ReactiveBulkPorts<>(saveAllPort, updateAllPort, deleteAllPort);
 *
 * ReactiveBulkCommandDispatcher<UUID, NoteModel> dispatcher = new ReactiveBulkCommandDispatcher<>(mapper,
 *     NoteModel.class, UUID::fromString, ports, policy, acting, CommandWriteCheck.none());
 *
 * Mono<Void> saved = dispatcher.onSaveAll(saveAllMessage);   // payload array -> ReactiveInputPortSaveAll.saveAll
 *
 * Mono<Void> deleted = dispatcher.onDeleteAll(deleteMessage); // id array -> ReactiveInputPortDeleteAllById
 * }
 *
 * @param  <I> the entity identifier type.
 * @param  <M> the entity model type.
 * @author     Malcolm Rozé
 * @see        ReactiveMessageCommandDispatcher
 * @see        ReactiveInboundActing
 * @since      0.9.0
 */
public final class ReactiveBulkCommandDispatcher<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>> {

    /** The save-all operation label used in diagnostics. */
    private static final String SAVE_ALL = "saveAll";

    /** The update-all operation label used in diagnostics. */
    private static final String UPDATE_ALL = "updateAll";

    /** The delete-all operation label used in diagnostics. */
    private static final String DELETE_ALL = "deleteAllById";

    /** The name of the ports argument rejected when {@code null}. */
    private static final String PORTS_ARG = "ports";

    /** The name of the acting-context argument rejected when {@code null}. */
    private static final String ACTING_ARG = "acting";

    /** The name of the policy argument rejected when {@code null}. */
    private static final String POLICY_ARG = "policy";

    /** The name of the message argument rejected when {@code null}. */
    private static final String MESSAGE_ARG = "message";

    /** Rebuilds the item list from a message payload. */
    private final InboundEventMessageMapper mapper;

    /** The model type each item is deserialized into. */
    private final Class<M> modelClass;

    /** Parses a message's id string into the concrete id type. */
    private final Function<String, I> idParser;

    /** The bulk commands the inbound messages drive, with limits and scope applied. */
    private final ReactiveBulkCommands<I, M> commands;

    /** How a batch with a failed item is handled, and the strategy it runs under. */
    private final BulkDispatchPolicy policy;

    /** Restores the message's tenant and the acting principal. */
    private final ReactiveInboundActing acting;

    /** The restricted-field and constraint checks every written item passes, as the consumer principal. */
    private final CommandWriteCheck<M> writeChecks;

    /**
     * Creates a dispatcher over an entity's reactive bulk use cases.
     *
     * @param mapper      the inbound mapper rebuilding the item list, never {@code null}.
     * @param modelClass  the model type, never {@code null}.
     * @param idParser    the id-string parser for the concrete id type, never {@code null}.
     * @param ports       the bulk use cases each command drives, never {@code null}; an absent port disables its
     *                    command.
     * @param policy      the bulk limits and delivery semantic, never {@code null}.
     * @param acting      the tenant and principal context, never {@code null}.
     * @param writeChecks the restricted-field and constraint checks applied to every written item, as the configured
     *                    consumer principal, never {@code null}.
     */
    public ReactiveBulkCommandDispatcher(
        final InboundEventMessageMapper mapper, final Class<M> modelClass, final Function<String, I> idParser,
        final ReactiveBulkPorts<I, M> ports, final BulkDispatchPolicy policy, final ReactiveInboundActing acting,
        final CommandWriteCheck<M> writeChecks) {

        this(
            ReactiveBulkCommands.unscoped(Objects.requireNonNull(ports, PORTS_ARG),
                Objects.requireNonNull(policy, POLICY_ARG).limits()),
            mapper, modelClass, idParser, policy, acting, writeChecks);
    }

    /**
     * Creates a dispatcher over an owned entity's scope-taking reactive bulk use cases, acting in the ownership
     * scope {@code acting} carries.
     *
     * <p>
     * The scope is resolved once from the configured messaging principal and handed to every command as an
     * argument, because a message carries no signed-in user and nothing ambient survives Reactor.
     * </p>
     *
     * @param  mapper                   the inbound mapper rebuilding the item list, never {@code null}.
     * @param  modelClass               the model type, never {@code null}.
     * @param  idParser                 the id-string parser for the concrete id type, never {@code null}.
     * @param  ports                    the scope-taking bulk use cases each command drives, never {@code null}.
     * @param  policy                   the bulk limits and delivery semantic, never {@code null}.
     * @param  acting                   the tenant, principal and ownership-scope context, never {@code null}; it must
     *                                  carry a scope.
     * @param  writeChecks              the checks applied to every written item, as the configured consumer principal,
     *                                  never {@code null}.
     * @throws IllegalArgumentException when {@code acting} carries no ownership scope.
     */
    public ReactiveBulkCommandDispatcher(
        final InboundEventMessageMapper mapper, final Class<M> modelClass, final Function<String, I> idParser,
        final ReactiveOwnedBulkPorts<I, M> ports, final BulkDispatchPolicy policy, final ReactiveInboundActing acting,
        final CommandWriteCheck<M> writeChecks) {

        this(
            ReactiveBulkCommands.scoped(Objects.requireNonNull(ports, PORTS_ARG),
                Objects.requireNonNull(acting, ACTING_ARG)
                    .scope()
                    .orElseThrow(() -> new IllegalArgumentException(
                        "An owned entity's bulk commands need the ownership scope of the acting principal")),
                Objects.requireNonNull(policy, POLICY_ARG).limits()),
            mapper, modelClass, idParser, policy, acting, writeChecks);
    }

    private ReactiveBulkCommandDispatcher(
        final ReactiveBulkCommands<I, M> commands, final InboundEventMessageMapper mapper, final Class<M> modelClass,
        final Function<String, I> idParser, final BulkDispatchPolicy policy, final ReactiveInboundActing acting,
        final CommandWriteCheck<M> writeChecks) {

        this.mapper = Objects.requireNonNull(mapper, "mapper");
        this.modelClass = Objects.requireNonNull(modelClass, "modelClass");
        this.idParser = Objects.requireNonNull(idParser, "idParser");
        this.commands = commands;
        this.policy = policy;
        this.acting = Objects.requireNonNull(acting, ACTING_ARG);
        this.writeChecks = Objects.requireNonNull(writeChecks, "writeChecks");
    }

    /**
     * Rebuilds the item list from the message and saves every item, once each has passed the create check.
     *
     * @param  message the inbound save-all command, never {@code null}.
     * @return         a {@code Mono} completing when the batch has been saved, erroring when an item is refused, the
     *                 batch exceeds the limits, the use case fails or an atomic batch has a failed item.
     */
    public Mono<Void> onSaveAll(final EventMessage message) {

        Objects.requireNonNull(message, MESSAGE_ARG);

        return batch(message, SAVE_ALL, commands.saveAll(), () -> {

            final List<M> items = mapper.toModels(message, modelClass);
            items.forEach(writeChecks::checkCreate);
            return BulkRequest.of(items, policy.strategy());
        });
    }

    /**
     * Rebuilds the item list from the message and updates every item by its id, once each has passed the replace
     * check.
     *
     * @param  message the inbound update-all command, never {@code null}.
     * @return         a {@code Mono} completing when the batch has been updated, erroring like
     *                 {@link #onSaveAll(EventMessage)}.
     */
    public Mono<Void> onUpdateAll(final EventMessage message) {

        Objects.requireNonNull(message, MESSAGE_ARG);

        return batch(message, UPDATE_ALL, commands.updateAll(), () -> {

            final List<M> items = mapper.toModels(message, modelClass);
            items.forEach(writeChecks::checkReplace);
            return BulkRequest.of(items, policy.strategy());
        });
    }

    /**
     * Rebuilds the id list from the message and deletes every entity it refers to.
     *
     * @param  message the inbound delete-all command, never {@code null}.
     * @return         a {@code Mono} completing when the batch has been deleted, erroring like
     *                 {@link #onSaveAll(EventMessage)}.
     */
    public Mono<Void> onDeleteAll(final EventMessage message) {

        Objects.requireNonNull(message, MESSAGE_ARG);

        return batch(message, DELETE_ALL, commands.deleteAll(),
            () -> mapper.toModels(message, String.class).stream().map(idParser).toList());
    }

    /**
     * Returns a function that unwraps each inbound message and saves the batch, for binding to a broker destination
     * as a reactive consumer.
     *
     * @return the save-all function.
     */
    public Function<Flux<Message<EventMessage>>, Mono<Void>> saveAllFunction() {

        return flux -> RefusedMessageSkipper.consume(flux, this::onSaveAll, SAVE_ALL);
    }

    /**
     * Returns a function that unwraps each inbound message and updates the batch, for binding to a broker destination
     * as a reactive consumer.
     *
     * @return the update-all function.
     */
    public Function<Flux<Message<EventMessage>>, Mono<Void>> updateAllFunction() {

        return flux -> RefusedMessageSkipper.consume(flux, this::onUpdateAll, UPDATE_ALL);
    }

    /**
     * Returns a function that unwraps each inbound message and deletes the batch, for binding to a broker destination
     * as a reactive consumer.
     *
     * @return the delete-all function.
     */
    public Function<Flux<Message<EventMessage>>, Mono<Void>> deleteAllFunction() {

        return flux -> RefusedMessageSkipper.consume(flux, this::onDeleteAll, DELETE_ALL);
    }

    private <T, R> Mono<Void> batch(
        final EventMessage message, final String operation,
        final Optional<Function<T, Flow.Publisher<BulkResult<R>>>> command, final Supplier<T> input) {

        if (command.isEmpty()) {

            return Mono.error(
                new IllegalStateException("Reactive messaging input does not carry the " + operation + " operation"));
        }
        final Function<T, Flow.Publisher<BulkResult<R>>> port = command.get();

        return acting.run(message, () -> port.apply(input.get()))
            .last()
            .doOnNext(result -> policy.enforce(operation, result))
            .then();
    }
}

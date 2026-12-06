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

import java.io.Serializable;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;
import org.springframework.messaging.Message;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundEventMessageMapper;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundTenantBinder;
import dev.daymor.ultimanexus.jvm.application.contract.writable.CommandWriteCheck;
import dev.daymor.ultimanexus.jvm.application.port.input.bulk.InputPortDeleteAllById;
import dev.daymor.ultimanexus.jvm.application.port.input.bulk.InputPortSaveAll;
import dev.daymor.ultimanexus.jvm.application.port.input.bulk.InputPortUpdateAll;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Drives an entity's body-driven bulk use cases from inbound
 * {@link EventMessage}s, the broker-neutral peer of the
 * {@code /entities/bulk} REST surface.
 *
 * <p>
 * A bulk command carries a JSON array in its payload — the item models
 * for {@code saveAll} / {@code updateAll}, the id values for
 * {@code deleteAllById} — which the mapper rebuilds via
 * {@link InboundEventMessageMapper#toModels(EventMessage, Class)}. The
 * dispatcher applies the entity's configured {@link dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits}
 * (resolved
 * from the same {@code @Bulk} configuration the REST controller uses, so
 * the two transports share one safety cap) and runs the batch under the
 * declared {@link BulkDeliverySemantic}:
 * </p>
 * <ul>
 * <li>{@link BulkDeliverySemantic#ATOMIC} — the batch runs
 * all-or-nothing; if any item fails, the dispatcher rethrows a
 * {@link BulkMessageException} so the broker routes the message to its
 * dead-letter queue (a partial commit cannot happen and a failure is
 * never lost).</li>
 * <li>{@link BulkDeliverySemantic#BEST_EFFORT} — successful items commit
 * and failed items are logged at {@code WARN}; the dispatcher never
 * rethrows.</li>
 * </ul>
 *
 * <p>
 * Before anything is written, every item of a {@code saveAll} or
 * {@code updateAll} batch passes the entity's {@link CommandWriteCheck},
 * as the configured consumer principal: an item supplying a restricted field
 * that principal may not write, a created item leaving out a restricted field
 * it must carry, or an item violating a Bean Validation constraint refuses
 * the whole batch — whatever the delivery semantic — so no item of a refused
 * message is ever stored.
 * </p>
 *
 * <p>
 * Like {@link MessageCommandDispatcher} it names no broker: a generated
 * per-operation consumer bean unwraps the transport message and calls the
 * matching method here, so the same logic serves any binder.
 * </p>
 *
 * {@snippet :
 * BulkPorts<UUID, OrderModel> ports = new BulkPorts<>(saveAllPort, updateAllPort, deleteAllPort);
 * BulkDispatchPolicy policy = new BulkDispatchPolicy(limits, BulkDeliverySemantic.ATOMIC);
 * BulkCommandDispatcher<UUID, OrderModel> dispatcher = new BulkCommandDispatcher<>(mapper, OrderModel.class,
 *     UUID::fromString, ports, policy, tenantBinder, writeChecks);
 *
 * dispatcher.onSaveAll(saveAllMessage);   // payload array -> InputPortSaveAll.saveAll
 * dispatcher.onUpdateAll(updateMessage);  // payload array -> InputPortUpdateAll.updateAll
 * dispatcher.onDeleteAll(deleteMessage);  // id array -> InputPortDeleteAllById.deleteAllById
 * }
 *
 * @param  <I> the entity identifier type.
 * @param  <M> the entity model type.
 * @author     Malcolm Rozé
 * @see        BulkDeliverySemantic
 * @see        MessageCommandDispatcher
 * @since      0.9.0
 */
public final class BulkCommandDispatcher<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> {

    /** The name of the message argument rejected when {@code null}. */
    private static final String MESSAGE_ARG = "message";

    /** Suppresses the spurious try-with-resources warning on the no-op tenant scope. */
    private static final String SUPPRESS_TRY = "try";

    /** The save-all operation label used in diagnostics. */
    private static final String SAVE_ALL = "saveAll";

    /** The update-all operation label used in diagnostics. */
    private static final String UPDATE_ALL = "updateAll";

    /** The delete-all operation label used in diagnostics. */
    private static final String DELETE_ALL = "deleteAllById";

    /** Rebuilds the item list from a message payload. */
    private final InboundEventMessageMapper mapper;

    /** The model type each item is deserialized into. */
    private final Class<M> modelClass;

    /** Parses a message's id string into the concrete id type. */
    private final Function<String, I> idParser;

    /** The bulk use cases the inbound commands drive. */
    private final BulkPorts<I, M> ports;

    /** The per-entity bulk limits shared with the REST surface and how a failed batch is handled. */
    private final BulkDispatchPolicy policy;

    /** Re-establishes the message's tenant for the command's duration. */
    private final InboundTenantBinder tenantBinder;

    /** The restricted-field and constraint checks every written item passes, as the consumer principal. */
    private final CommandWriteCheck<M> writeChecks;

    /**
     * Creates a dispatcher over an entity's bulk use cases with no tenant
     * binding and no write check — equivalent to passing
     * {@link InboundTenantBinder#noop()} and {@link CommandWriteCheck#none()}.
     *
     * @param mapper     the inbound mapper rebuilding the item list, never
     *                   {@code null}.
     * @param modelClass the model type, never {@code null}.
     * @param idParser   the id-string parser for the concrete id type,
     *                   never {@code null}.
     * @param ports      the bulk use cases each command drives, never
     *                   {@code null}; an absent port disables its command.
     * @param policy     the bulk limits and delivery semantic, never
     *                   {@code null}.
     */
    public BulkCommandDispatcher(
        final InboundEventMessageMapper mapper, final Class<M> modelClass, final Function<String, I> idParser,
        final BulkPorts<I, M> ports, final BulkDispatchPolicy policy) {

        this(mapper, modelClass, idParser, ports, policy, InboundTenantBinder.noop(), CommandWriteCheck.none());
    }

    /**
     * Creates a dispatcher over an entity's bulk use cases, restoring each
     * inbound message's tenant and checking each item's restricted fields for
     * the command's duration.
     *
     * @param mapper       the inbound mapper rebuilding the item list,
     *                     never {@code null}.
     * @param modelClass   the model type, never {@code null}.
     * @param idParser     the id-string parser for the concrete id type,
     *                     never {@code null}.
     * @param ports        the bulk use cases each command drives, never
     *                     {@code null}.
     * @param policy       the bulk limits and delivery semantic, never
     *                     {@code null}.
     * @param tenantBinder the binder re-establishing the message's tenant,
     *                     never {@code null}.
     * @param writeChecks  the restricted-field and constraint checks
     *                     applied to every written item, as the configured
     *                     consumer principal, never {@code null}.
     */
    public BulkCommandDispatcher(
        final InboundEventMessageMapper mapper, final Class<M> modelClass, final Function<String, I> idParser,
        final BulkPorts<I, M> ports, final BulkDispatchPolicy policy, final InboundTenantBinder tenantBinder,
        final CommandWriteCheck<M> writeChecks) {

        this.mapper = Objects.requireNonNull(mapper, "mapper");
        this.modelClass = Objects.requireNonNull(modelClass, "modelClass");
        this.idParser = Objects.requireNonNull(idParser, "idParser");
        this.ports = Objects.requireNonNull(ports, "ports");
        this.policy = Objects.requireNonNull(policy, "policy");
        this.tenantBinder = Objects.requireNonNull(tenantBinder, "tenantBinder");
        this.writeChecks = Objects.requireNonNull(writeChecks, "writeChecks");
    }

    /**
     * Rebuilds the item list from the message and saves every item, once each
     * has passed the create check for restricted fields.
     *
     * @param message the inbound save-all command, never {@code null}.
     */
    @SuppressWarnings(SUPPRESS_TRY)
    public void onSaveAll(final EventMessage message) {

        Objects.requireNonNull(message, MESSAGE_ARG);
        final InputPortSaveAll<I, M> port = requirePort(ports.saveAll(), SAVE_ALL);

        try (InboundTenantBinder.Scope ignored = tenantBinder.bind(message.tenant())) {

            final List<M> items = mapper.toModels(message, modelClass);
            items.forEach(writeChecks::checkCreate);
            policy.enforce(SAVE_ALL, port.saveAll(BulkRequest.of(items, policy.strategy()), policy.limits()));
        }
    }

    /**
     * Rebuilds the item list from the message and updates every item by
     * its id, once each has passed the replace check for restricted fields.
     *
     * @param message the inbound update-all command, never {@code null}.
     */
    @SuppressWarnings(SUPPRESS_TRY)
    public void onUpdateAll(final EventMessage message) {

        Objects.requireNonNull(message, MESSAGE_ARG);
        final InputPortUpdateAll<I, M> port = requirePort(ports.updateAll(), UPDATE_ALL);

        try (InboundTenantBinder.Scope ignored = tenantBinder.bind(message.tenant())) {

            final List<M> items = mapper.toModels(message, modelClass);
            items.forEach(writeChecks::checkReplace);
            policy.enforce(UPDATE_ALL, port.updateAll(BulkRequest.of(items, policy.strategy()), policy.limits()));
        }
    }

    /**
     * Rebuilds the id list from the message and deletes every entity it
     * refers to.
     *
     * @param message the inbound delete-all command, never {@code null}.
     */
    @SuppressWarnings(SUPPRESS_TRY)
    public void onDeleteAll(final EventMessage message) {

        Objects.requireNonNull(message, MESSAGE_ARG);
        final InputPortDeleteAllById<I> port = requirePort(ports.deleteAll(), DELETE_ALL);

        try (InboundTenantBinder.Scope ignored = tenantBinder.bind(message.tenant())) {

            final List<I> ids = mapper.toModels(message, String.class).stream().map(idParser).toList();
            policy.enforce(DELETE_ALL, port.deleteAllById(ids, policy.limits()));
        }
    }

    /**
     * Returns a consumer that unwraps an inbound message and saves the
     * batch, for binding to a broker destination.
     *
     * @return the save-all consumer.
     */
    public Consumer<Message<EventMessage>> saveAllConsumer() {

        return message -> onSaveAll(message.getPayload());
    }

    /**
     * Returns a consumer that unwraps an inbound message and updates the
     * batch, for binding to a broker destination.
     *
     * @return the update-all consumer.
     */
    public Consumer<Message<EventMessage>> updateAllConsumer() {

        return message -> onUpdateAll(message.getPayload());
    }

    /**
     * Returns a consumer that unwraps an inbound message and deletes the
     * batch, for binding to a broker destination.
     *
     * @return the delete-all consumer.
     */
    public Consumer<Message<EventMessage>> deleteAllConsumer() {

        return message -> onDeleteAll(message.getPayload());
    }

    private static <P> P requirePort(final @Nullable P port, final String operation) {

        if (port == null) {

            throw new IllegalStateException("Messaging input does not carry the " + operation + " operation");
        }
        return port;
    }
}

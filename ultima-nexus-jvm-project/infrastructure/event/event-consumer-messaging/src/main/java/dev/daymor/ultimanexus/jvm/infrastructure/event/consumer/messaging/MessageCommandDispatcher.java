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
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;
import org.springframework.messaging.Message;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundEventMessageMapper;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundTenantBinder;
import dev.daymor.ultimanexus.jvm.application.contract.patch.MergeDtoPatch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchBinding;
import dev.daymor.ultimanexus.jvm.application.contract.writable.CommandWriteCheck;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortApplyPatchById;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortDeleteById;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortRestoreById;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortSave;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortUpdateById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Drives an entity's write use cases from inbound {@link EventMessage}s,
 * the broker-neutral heart of the message-driven input adapter.
 *
 * <p>
 * Each public method maps one operation: a save command rebuilds the
 * model from the message payload and calls {@link InputPortSave}; an
 * update command does the same and calls {@link InputPortUpdateById}
 * with the id parsed from {@link EventMessage#entityId()}; a delete
 * command parses the id and calls {@link InputPortDeleteById} without a
 * payload. The id is parsed by an injected {@link Function} the
 * generated binding supplies for the concrete id type ({@code
 * UUID::fromString}, {@code Long::valueOf}, identity for {@code
 * String}), so no reflection or type guessing happens at runtime.
 * </p>
 *
 * <p>
 * This class knows nothing about Kafka, RabbitMQ, or Spring Cloud
 * Stream: the generated per-operation consumer beans unwrap the
 * transport message and call the matching method here, so the same
 * dispatch logic serves any binder. A save command carries no id — its
 * {@link EventMessage#entityId()} is unused and conventionally empty.
 * </p>
 *
 * <p>
 * A message reaches the input ports without passing the serializer's
 * restricted-field guard or a REST controller's validation, so each rebuilt
 * model runs through the entity's {@link CommandWriteCheck} before it is
 * written: a restricted field the configured consumer principal may not
 * write is refused, a create leaving out a restricted field it must carry is
 * reported as missing, and a model violating the entity's Bean Validation
 * constraints is refused with each field named. The refused message fails
 * its consumer, so the broker's retry and dead-letter handling applies to it
 * like any other failed command.
 * </p>
 *
 * {@snippet :
 *
 * WritePorts<UUID, OrderModel> ports = new WritePorts<>(savePort, updatePort, deletePort, restorePort, patchPort);
 * MessageCommandDispatcher<UUID, OrderModel> dispatcher = new MessageCommandDispatcher<>(mapper, OrderModel.class,
 *     UUID::fromString, ports, patchBinding, tenantBinder, writeChecks);
 *
 * dispatcher.onSave(saveMessage);       // rebuild model -> InputPortSave.save
 * dispatcher.onUpdate(updateMessage);   // rebuild model -> InputPortUpdateById.updateById
 * dispatcher.onDelete(deleteMessage);   // parse id -> InputPortDeleteById.deleteById
 * dispatcher.onRestore(restoreMessage); // parse id -> InputPortRestoreById.restoreById
 * dispatcher.onPatch(patchMessage);     // rebuild partial -> InputPortApplyPatchById.applyPatchById
 * }
 *
 * @param  <I> the entity identifier type.
 * @param  <M> the entity model type.
 * @author     Malcolm Rozé
 * @see        InboundEventMessageMapper
 * @since      0.9.0
 */
public final class MessageCommandDispatcher<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> {

    /** The name of the message argument rejected when {@code null}. */
    private static final String MESSAGE_ARG = "message";

    /** Suppresses the spurious try-with-resources warning on the no-op tenant scope. */
    private static final String SUPPRESS_TRY = "try";

    /** The operation label naming the patch command in the not-carried diagnostic. */
    private static final String PATCH_OP = "patch";

    /** Rebuilds the model from a message payload. */
    private final InboundEventMessageMapper mapper;

    /** The model type each payload is deserialized into. */
    private final Class<M> modelClass;

    /** Parses a message's id string into the concrete id type. */
    private final Function<String, I> idParser;

    /** The write use cases the inbound commands drive. */
    private final WritePorts<I, M> ports;

    /** The patch applier and the body type it merges from, or {@code null} when patch is not carried. */
    private final @Nullable PatchBinding<M> patch;

    /** Re-establishes the message's tenant for the command's duration. */
    private final InboundTenantBinder tenantBinder;

    /** Refuses the restricted-field writes the consumer principal may not make, and invalid models. */
    private final CommandWriteCheck<M> writeChecks;

    /**
     * Creates a dispatcher over an entity's write use cases with no
     * tenant binding and no write check — equivalent to passing
     * {@link InboundTenantBinder#noop()} and {@link CommandWriteCheck#none()}.
     *
     * @param mapper     the inbound mapper rebuilding the model, never
     *                   {@code null}.
     * @param modelClass the model type, never {@code null}.
     * @param idParser   the id-string parser for the concrete id type,
     *                   never {@code null}.
     * @param ports      the write use cases each command drives, never
     *                   {@code null}; an absent port disables its command.
     */
    public MessageCommandDispatcher(
        final InboundEventMessageMapper mapper, final Class<M> modelClass, final Function<String, I> idParser,
        final WritePorts<I, M> ports) {

        this(mapper, modelClass, idParser, ports, null, InboundTenantBinder.noop(), CommandWriteCheck.none());
    }

    /**
     * Creates a dispatcher over an entity's write use cases, restoring
     * each inbound message's tenant for the command's duration and
     * checking each written model's restricted fields.
     *
     * <p>
     * A {@code null} port in {@code ports} disables the matching command:
     * a binding that carries only save leaves the others {@code null}, and
     * calling the disabled method throws.
     * </p>
     *
     * @param mapper       the inbound mapper rebuilding the model, never
     *                     {@code null}.
     * @param modelClass   the model type, never {@code null}.
     * @param idParser     the id-string parser for the concrete id type,
     *                     never {@code null}.
     * @param ports        the write use cases each command drives, never
     *                     {@code null}.
     * @param patch        the patch applier with the body type it merges
     *                     from, or {@code null} when the patch command is
     *                     not carried.
     * @param tenantBinder the binder re-establishing the message's
     *                     tenant, never {@code null}.
     * @param writeChecks  the restricted-field and constraint checks
     *                     applied to each written model, as the configured
     *                     consumer principal, never {@code null}.
     */
    public MessageCommandDispatcher(
        final InboundEventMessageMapper mapper, final Class<M> modelClass, final Function<String, I> idParser,
        final WritePorts<I, M> ports, final @Nullable PatchBinding<M> patch, final InboundTenantBinder tenantBinder,
        final CommandWriteCheck<M> writeChecks) {

        this.mapper = Objects.requireNonNull(mapper, "mapper");
        this.modelClass = Objects.requireNonNull(modelClass, "modelClass");
        this.idParser = Objects.requireNonNull(idParser, "idParser");
        this.ports = Objects.requireNonNull(ports, "ports");
        this.patch = patch;
        this.tenantBinder = Objects.requireNonNull(tenantBinder, "tenantBinder");
        this.writeChecks = Objects.requireNonNull(writeChecks, "writeChecks");
    }

    /**
     * Rebuilds the model from the message, checks its restricted fields as
     * a create, and saves it.
     *
     * @param message the inbound save command, never {@code null}.
     */
    @SuppressWarnings(SUPPRESS_TRY)
    public void onSave(final EventMessage message) {

        Objects.requireNonNull(message, MESSAGE_ARG);
        final InputPortSave<I, M> savePort = requirePort(ports.save(), "save");

        try (InboundTenantBinder.Scope ignored = tenantBinder.bind(message.tenant())) {

            final M model = mapper.toModel(message, modelClass);
            writeChecks.checkCreate(model);
            savePort.save(model);
        }
    }

    /**
     * Rebuilds the model from the message and updates the entity the
     * message's id refers to.
     *
     * @param message the inbound update command, never {@code null}.
     */
    @SuppressWarnings(SUPPRESS_TRY)
    public void onUpdate(final EventMessage message) {

        Objects.requireNonNull(message, MESSAGE_ARG);
        final InputPortUpdateById<I, M> updatePort = requirePort(ports.update(), "update");

        try (InboundTenantBinder.Scope ignored = tenantBinder.bind(message.tenant())) {

            final M model = mapper.toModel(message, modelClass);
            writeChecks.checkReplace(model);
            updatePort.updateById(idParser.apply(message.entityId()), model);
        }
    }

    /**
     * Deletes the entity the message's id refers to.
     *
     * @param message the inbound delete command, never {@code null}.
     */
    @SuppressWarnings(SUPPRESS_TRY)
    public void onDelete(final EventMessage message) {

        Objects.requireNonNull(message, MESSAGE_ARG);
        final InputPortDeleteById<I, M> deletePort = requirePort(ports.delete(), "delete");

        try (InboundTenantBinder.Scope ignored = tenantBinder.bind(message.tenant())) {

            deletePort.deleteById(idParser.apply(message.entityId()));
        }
    }

    /**
     * Restores the soft-deleted entity the message's id refers to.
     *
     * <p>
     * A messaging restore is a fire-and-forget command with no
     * conditional-request precondition, so it restores unconditionally —
     * the {@link InputPortRestoreById#restoreById(Comparable)} overload —
     * raising a not-found when no soft-deleted row carries the id.
     * </p>
     *
     * @param message the inbound restore command, never {@code null}.
     */
    @SuppressWarnings(SUPPRESS_TRY)
    public void onRestore(final EventMessage message) {

        Objects.requireNonNull(message, MESSAGE_ARG);
        final InputPortRestoreById<I, M> restorePort = requirePort(ports.restore(), "restore");

        try (InboundTenantBinder.Scope ignored = tenantBinder.bind(message.tenant())) {

            restorePort.restoreById(idParser.apply(message.entityId()));
        }
    }

    /**
     * Rebuilds the partial model from the message and merge-patches the
     * entity the message's id refers to.
     *
     * <p>
     * A messaging patch carries the partially-populated model in its
     * payload — the same wire shape an update carries — and the
     * dispatcher wraps it in a {@link MergeDtoPatch}, so the per-entity
     * applier merges it under the entity's
     * {@code MergeNullSemantic} policy. Like the other write commands it
     * is fire-and-forget: it applies unconditionally, with no
     * {@code If-Match} precondition (only a request/response transport can
     * evaluate one).
     * </p>
     *
     * <p>
     * The partial model passes {@link CommandWriteCheck#checkPatch}, not the
     * checks of a whole model, so a patch leaving out a required field is not
     * refused for it while a restricted field it carries still is.
     * </p>
     *
     * @param message the inbound patch command, never {@code null}.
     */
    @SuppressWarnings(SUPPRESS_TRY)
    public void onPatch(final EventMessage message) {

        Objects.requireNonNull(message, MESSAGE_ARG);
        final InputPortApplyPatchById<I, M> patchPort = requirePort(ports.patch(), PATCH_OP);
        final PatchBinding<M> binding = requirePort(patch, PATCH_OP);

        try (InboundTenantBinder.Scope ignored = tenantBinder.bind(message.tenant())) {

            writeChecks.checkPatch(mapper.toModel(message, modelClass));
            final Object partial = mapper.toModel(message, binding.bodyClass());
            patchPort.applyPatchById(idParser.apply(message.entityId()), MergeDtoPatch.of(partial), binding.applier());
        }
    }

    /**
     * Returns a consumer that unwraps an inbound message and saves it,
     * for binding to a broker destination.
     *
     * @return the save consumer.
     */
    public Consumer<Message<EventMessage>> saveConsumer() {

        return message -> onSave(message.getPayload());
    }

    /**
     * Returns a consumer that unwraps an inbound message and updates the
     * targeted entity, for binding to a broker destination.
     *
     * @return the update consumer.
     */
    public Consumer<Message<EventMessage>> updateConsumer() {

        return message -> onUpdate(message.getPayload());
    }

    /**
     * Returns a consumer that unwraps an inbound message and deletes the
     * targeted entity, for binding to a broker destination.
     *
     * @return the delete consumer.
     */
    public Consumer<Message<EventMessage>> deleteConsumer() {

        return message -> onDelete(message.getPayload());
    }

    /**
     * Returns a consumer that unwraps an inbound message and restores the
     * targeted entity, for binding to a broker destination.
     *
     * @return the restore consumer.
     */
    public Consumer<Message<EventMessage>> restoreConsumer() {

        return message -> onRestore(message.getPayload());
    }

    /**
     * Returns a consumer that unwraps an inbound message and patches the
     * targeted entity, for binding to a broker destination.
     *
     * @return the patch consumer.
     */
    public Consumer<Message<EventMessage>> patchConsumer() {

        return message -> onPatch(message.getPayload());
    }

    private static <P> P requirePort(final @Nullable P port, final String operation) {

        if (port == null) {

            throw new IllegalStateException("Messaging input does not carry the " + operation + " operation");
        }
        return port;
    }
}

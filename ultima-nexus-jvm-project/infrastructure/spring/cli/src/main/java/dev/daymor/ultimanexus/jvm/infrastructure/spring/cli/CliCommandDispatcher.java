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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.cli;

import java.io.Serializable;
import java.util.Objects;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.adapter.serializer.BaseSerializer;
import dev.daymor.ultimanexus.jvm.application.contract.event.CliPrincipal;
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
 * Drives an entity's write use cases from command-line arguments, the
 * transport-neutral heart of the command-line input adapter.
 *
 * <p>
 * Each public method maps one operation: a save command rebuilds the
 * model from the supplied JSON body and calls {@link InputPortSave}; an
 * update command does the same and calls {@link InputPortUpdateById} with
 * the id parsed from the id argument; a delete command parses the id and
 * calls {@link InputPortDeleteById} with no body. The id is parsed by an
 * injected {@link Function} the generated command supplies for the
 * concrete id type ({@code UUID::fromString}, {@code Long::valueOf},
 * identity for {@code String}), so no reflection or type guessing happens
 * at runtime. The JSON body is deserialized through the application's
 * {@link BaseSerializer} — the same serializer the REST and messaging
 * transports use — so a CLI write accepts the identical wire shape.
 * </p>
 *
 * <p>
 * This class knows nothing about picocli: the generated per-entity
 * command classes parse the options and call the matching method here, so
 * the same dispatch logic serves any command surface. A save command
 * carries no id — only a body — and a delete command carries no body —
 * only an id.
 * </p>
 *
 * <p>
 * The body reaches the input ports without passing the serializer's
 * restricted-field guard or a REST controller's validation, so each rebuilt
 * model runs through the entity's {@link CommandWriteCheck} — acting for the
 * configured {@link CliPrincipal} — before it is written: a restricted field
 * the principal may not write is refused, a create leaving out a restricted
 * field it must carry is reported as missing, and a model violating the
 * entity's Bean Validation constraints is refused with each field named.
 * Any failure ends the command with a non-zero exit code and writes
 * nothing.
 * </p>
 *
 * {@snippet :
 *
 * CliWritePorts<UUID, OrderModel> ports
 *     = new CliWritePorts<>(savePort, updatePort, deletePort, restorePort, patchPort);
 * CliCommandDispatcher<UUID, OrderModel> dispatcher
 *     = new CliCommandDispatcher<>(serializer, OrderModel.class, UUID::fromString, ports);
 *
 * dispatcher.onSave("{\"sku\":\"A-1\"}", null);            // rebuild model -> InputPortSave.save
 * dispatcher.onUpdate("id-1", "{\"sku\":\"A-2\"}", null);  // rebuild model -> InputPortUpdateById.updateById
 * dispatcher.onDelete("id-1", null);                       // parse id -> InputPortDeleteById.deleteById
 * }
 *
 * @param  <I> the entity identifier type.
 * @param  <M> the entity model type.
 * @author     Malcolm Rozé
 * @see        CliWritePorts
 * @since      0.9.0
 */
public final class CliCommandDispatcher<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> {

    /** The name of the JSON-body argument rejected when {@code null}. */
    private static final String BODY_ARG = "body";

    /** The name of the id argument rejected when {@code null}. */
    private static final String ID_ARG = "id";

    /** Suppresses the spurious try-with-resources warning on the no-op tenant scope. */
    private static final String SUPPRESS_TRY = "try";

    /** The operation label naming the patch command in the not-carried diagnostic. */
    private static final String PATCH_OP = "patch";

    /** Deserializes the JSON body into the model. */
    private final BaseSerializer<String> serializer;

    /** The model type each body is deserialized into. */
    private final Class<M> modelClass;

    /** Parses an id argument into the concrete id type. */
    private final Function<String, I> idParser;

    /** The write use cases the command-line commands drive. */
    private final CliWritePorts<I, M> ports;

    /** The patch applier and the body type it merges from, or {@code null} when patch is not carried. */
    private final @Nullable PatchBinding<M> patch;

    /** Re-establishes the command's tenant for its duration. */
    private final InboundTenantBinder tenantBinder;

    /** Refuses the restricted-field writes the command-line principal may not make, and invalid models. */
    private final CommandWriteCheck<M> writeChecks;

    /**
     * Creates a dispatcher over an entity's write use cases with no patch
     * applier, no tenant binding and no write check — equivalent to
     * passing {@code null}, {@link InboundTenantBinder#noop()} and
     * {@link CommandWriteCheck#none()}.
     *
     * @param serializer the JSON serializer rebuilding the model, never
     *                   {@code null}.
     * @param modelClass the model type, never {@code null}.
     * @param idParser   the id parser for the concrete id type, never
     *                   {@code null}.
     * @param ports      the write use cases each command drives, never
     *                   {@code null}; an absent port disables its command.
     */
    public CliCommandDispatcher(
        final BaseSerializer<String> serializer, final Class<M> modelClass, final Function<String, I> idParser,
        final CliWritePorts<I, M> ports) {

        this(serializer, modelClass, idParser, ports, null, InboundTenantBinder.noop(), CommandWriteCheck.none());
    }

    /**
     * Creates a dispatcher over an entity's write use cases, restoring a
     * given tenant for the command's duration and checking each written
     * model's restricted fields.
     *
     * <p>
     * A {@code null} port in {@code ports} disables the matching command: a
     * command group that carries only save leaves the others {@code null},
     * and calling the disabled method throws.
     * </p>
     *
     * @param serializer   the JSON serializer rebuilding the model, never
     *                     {@code null}.
     * @param modelClass   the model type, never {@code null}.
     * @param idParser     the id parser for the concrete id type, never
     *                     {@code null}.
     * @param ports        the write use cases each command drives, never
     *                     {@code null}.
     * @param patch        the patch applier with the body type it merges
     *                     from, or {@code null} when the patch command is
     *                     not carried.
     * @param tenantBinder the binder re-establishing the command's tenant,
     *                     never {@code null}.
     * @param writeChecks  the restricted-field and constraint checks applied
     *                     to each written model, as the configured
     *                     command-line principal, never {@code null}.
     */
    public CliCommandDispatcher(
        final BaseSerializer<String> serializer, final Class<M> modelClass, final Function<String, I> idParser,
        final CliWritePorts<I, M> ports, final @Nullable PatchBinding<M> patch, final InboundTenantBinder tenantBinder,
        final CommandWriteCheck<M> writeChecks) {

        this.serializer = Objects.requireNonNull(serializer, "serializer");
        this.modelClass = Objects.requireNonNull(modelClass, "modelClass");
        this.idParser = Objects.requireNonNull(idParser, "idParser");
        this.ports = Objects.requireNonNull(ports, "ports");
        this.patch = patch;
        this.tenantBinder = Objects.requireNonNull(tenantBinder, "tenantBinder");
        this.writeChecks = Objects.requireNonNull(writeChecks, "writeChecks");
    }

    /**
     * Rebuilds the model from the JSON body and saves it.
     *
     * @param body   the JSON request body, never {@code null}.
     * @param tenant the tenant to bind for the command, or {@code null} for
     *               none.
     */
    @SuppressWarnings(SUPPRESS_TRY)
    public void onSave(final String body, final @Nullable String tenant) {

        Objects.requireNonNull(body, BODY_ARG);
        final InputPortSave<I, M> savePort = requirePort(ports.save(), "save");

        try (InboundTenantBinder.Scope ignored = tenantBinder.bind(tenant)) {

            final M model = deserialize(body, modelClass);
            writeChecks.checkCreate(model);
            savePort.save(model);
        }
    }

    /**
     * Rebuilds the model from the JSON body and updates the entity the id
     * argument refers to.
     *
     * @param id     the id argument, never {@code null}.
     * @param body   the JSON request body, never {@code null}.
     * @param tenant the tenant to bind for the command, or {@code null} for
     *               none.
     */
    @SuppressWarnings(SUPPRESS_TRY)
    public void onUpdate(final String id, final String body, final @Nullable String tenant) {

        Objects.requireNonNull(id, ID_ARG);
        Objects.requireNonNull(body, BODY_ARG);
        final InputPortUpdateById<I, M> updatePort = requirePort(ports.update(), "update");

        try (InboundTenantBinder.Scope ignored = tenantBinder.bind(tenant)) {

            final M model = deserialize(body, modelClass);
            writeChecks.checkReplace(model);
            updatePort.updateById(idParser.apply(id), model);
        }
    }

    /**
     * Deletes the entity the id argument refers to.
     *
     * @param id     the id argument, never {@code null}.
     * @param tenant the tenant to bind for the command, or {@code null} for
     *               none.
     */
    @SuppressWarnings(SUPPRESS_TRY)
    public void onDelete(final String id, final @Nullable String tenant) {

        Objects.requireNonNull(id, ID_ARG);
        final InputPortDeleteById<I, M> deletePort = requirePort(ports.delete(), "delete");

        try (InboundTenantBinder.Scope ignored = tenantBinder.bind(tenant)) {

            deletePort.deleteById(idParser.apply(id));
        }
    }

    /**
     * Restores the soft-deleted entity the id argument refers to.
     *
     * <p>
     * A command-line restore is an unconditional command with no
     * conditional-request precondition, so it restores unconditionally —
     * the {@link InputPortRestoreById#restoreById(Comparable)} overload —
     * raising a not-found when no soft-deleted row carries the id.
     * </p>
     *
     * @param id     the id argument, never {@code null}.
     * @param tenant the tenant to bind for the command, or {@code null} for
     *               none.
     */
    @SuppressWarnings(SUPPRESS_TRY)
    public void onRestore(final String id, final @Nullable String tenant) {

        Objects.requireNonNull(id, ID_ARG);
        final InputPortRestoreById<I, M> restorePort = requirePort(ports.restore(), "restore");

        try (InboundTenantBinder.Scope ignored = tenantBinder.bind(tenant)) {

            restorePort.restoreById(idParser.apply(id));
        }
    }

    /**
     * Rebuilds the partial model from the JSON body and merge-patches the
     * entity the id argument refers to.
     *
     * <p>
     * A command-line patch carries the partially-populated model in its
     * body — the same wire shape an update carries — and the dispatcher
     * wraps it in a {@link MergeDtoPatch}, so the per-entity applier merges
     * it under the entity's {@code MergeNullSemantic} policy. Like the
     * other write commands it applies unconditionally, with no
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
     * @param id     the id argument, never {@code null}.
     * @param body   the JSON partial body, never {@code null}.
     * @param tenant the tenant to bind for the command, or {@code null} for
     *               none.
     */
    @SuppressWarnings(SUPPRESS_TRY)
    public void onPatch(final String id, final String body, final @Nullable String tenant) {

        Objects.requireNonNull(id, ID_ARG);
        Objects.requireNonNull(body, BODY_ARG);
        final InputPortApplyPatchById<I, M> patchPort = requirePort(ports.patch(), PATCH_OP);
        final PatchBinding<M> binding = requirePort(patch, PATCH_OP);

        try (InboundTenantBinder.Scope ignored = tenantBinder.bind(tenant)) {

            writeChecks.checkPatch(deserialize(body, modelClass));
            final Object partial = deserialize(body, binding.bodyClass());
            patchPort.applyPatchById(idParser.apply(id), MergeDtoPatch.of(partial), binding.applier());
        }
    }

    private <T> T deserialize(final String body, final Class<T> type) {

        final T value = serializer.deserialize(body, type);

        if (value == null) {

            throw new IllegalArgumentException("Command-line body deserialized to null for " + type.getSimpleName());
        }
        return value;
    }

    private static <P> P requirePort(final @Nullable P port, final String operation) {

        if (port == null) {

            throw new IllegalStateException("Command-line input does not carry the " + operation + " operation");
        }
        return port;
    }
}

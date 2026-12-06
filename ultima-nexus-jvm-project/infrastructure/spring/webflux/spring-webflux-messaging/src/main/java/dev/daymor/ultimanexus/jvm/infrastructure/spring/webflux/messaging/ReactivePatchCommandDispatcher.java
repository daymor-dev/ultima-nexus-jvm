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
import java.util.function.Function;

import org.springframework.messaging.Message;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundEventMessageMapper;
import dev.daymor.ultimanexus.jvm.application.contract.patch.MergeDtoPatch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchApplier;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchBinding;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.contract.writable.CommandWriteCheck;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortApplyPatchById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Drives an entity's reactive merge-patch use case from inbound {@link EventMessage}s, the non-blocking peer of
 * {@code MessageCommandDispatcher#onPatch}.
 *
 * <p>
 * A patch command carries the partially-populated model in its payload - the same wire shape an update carries - and
 * the id of the row to change in {@link EventMessage#entityId()}. The dispatcher wraps the payload, rebuilt as the
 * per-entity patch body type, in a {@link MergeDtoPatch} and subscribes to
 * {@link ReactiveInputPortApplyPatchById#applyPatchById}, so the per-entity applier merges it under the entity's
 * merge-null policy. Like every messaging write it is fire-and-forget: it applies unconditionally, with no
 * {@code If-Match} precondition, because only a request/response transport can evaluate one.
 * </p>
 *
 * <p>
 * Before the use case runs, the rebuilt model passes {@link CommandWriteCheck#checkPatch} of the check the dispatcher
 * was given, inside the per-message work, so a restricted field the configured consumer principal may not write
 * errors that message's {@code Mono} and nothing is written. A patch names just the fields it changes, so the
 * constraints of a whole model, which would refuse a required field the patch leaves out, do not apply to it. An entity
 * whose rows belong to a subject is patched in the
 * {@link OwnershipScope} of the configured messaging principal, carried by the {@link ReactiveInboundActing}, so a
 * message changes only that principal's rows and an id belonging to somebody else answers as an id that does not
 * exist. The tenant and the principal are restored for the command's reactive duration by
 * {@link ReactiveInboundActing}.
 * </p>
 *
 * <p>
 * {@link #function()} handles an error per message: a refused or failing message is logged at error level and
 * skipped, and the next message is still consumed. A reactive {@code Function} does not take part in the binder's
 * retry, error channel or dead-letter handling, and an error that escaped it would cancel the binding's subscription.
 * </p>
 *
 * {@snippet :
 *
 * ReactivePatchCommandDispatcher<UUID, NoteModel> dispatcher
 *     = new ReactivePatchCommandDispatcher<>(mapper, NoteModel.class, UUID::fromString, patchPort,
 *         new PatchBinding<>(applier, NoteModel.class), acting, CommandWriteCheck.none());
 *
 * Mono<Void> done = dispatcher.onPatch(patchMessage); // partial payload -> merge patch -> use case
 * }
 *
 * @param  <I> the entity identifier type.
 * @param  <M> the entity model type.
 * @author     Malcolm Rozé
 * @see        ReactiveMessageCommandDispatcher
 * @see        ReactiveInboundActing
 * @since      0.9.0
 */
public final class ReactivePatchCommandDispatcher<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>> {

    /** The label written to the log when a patch message is refused. */
    private static final String PATCH_OPERATION = "patch";

    /** The name of the message argument rejected when {@code null}. */
    private static final String MESSAGE_ARG = "message";

    /** The name of the port argument rejected when {@code null}. */
    private static final String PORT_ARG = "port";

    /** The name of the acting-context argument rejected when {@code null}. */
    private static final String ACTING_ARG = "acting";

    /** Rebuilds the model from a message payload. */
    private final InboundEventMessageMapper mapper;

    /** The model type each payload is checked as. */
    private final Class<M> modelClass;

    /** Parses a message's id string into the concrete id type. */
    private final Function<String, I> idParser;

    /** The patch use case the command drives, in the acting scope when the entity is owned. */
    private final PatchCall<I, M> patchCall;

    /** The patch applier with the body type it merges from. */
    private final PatchBinding<M> binding;

    /** Restores the message's tenant, the acting principal and, for an owned entity, the ownership scope. */
    private final ReactiveInboundActing acting;

    /** Refuses the restricted-field writes the consumer principal may not make. */
    private final CommandWriteCheck<M> writeChecks;

    /**
     * Creates a dispatcher over an entity's reactive patch use case.
     *
     * <p>
     * When {@code acting} carries an ownership scope - the entity's rows belong to a subject - the scope-taking
     * overload of the use case is driven in that scope, so a message changes only that principal's rows and an id
     * belonging to somebody else answers as an id that does not exist.
     * </p>
     *
     * @param mapper      the inbound mapper rebuilding the model, never {@code null}.
     * @param modelClass  the model type, never {@code null}.
     * @param idParser    the id-string parser for the concrete id type, never {@code null}.
     * @param port        the reactive patch use case, never {@code null}.
     * @param binding     the patch applier with the body type it merges from, never {@code null}.
     * @param acting      the tenant, principal and ownership-scope context, never {@code null}.
     * @param writeChecks the checks applied to the partial model as a patch, as the configured consumer
     *                    principal, never {@code null}.
     */
    public ReactivePatchCommandDispatcher(
        final InboundEventMessageMapper mapper, final Class<M> modelClass, final Function<String, I> idParser,
        final ReactiveInputPortApplyPatchById<I, M> port, final PatchBinding<M> binding,
        final ReactiveInboundActing acting, final CommandWriteCheck<M> writeChecks) {

        this.mapper = Objects.requireNonNull(mapper, "mapper");
        this.modelClass = Objects.requireNonNull(modelClass, "modelClass");
        this.idParser = Objects.requireNonNull(idParser, "idParser");
        this.acting = Objects.requireNonNull(acting, ACTING_ARG);
        this.patchCall = call(Objects.requireNonNull(port, PORT_ARG), acting.scope());
        this.binding = Objects.requireNonNull(binding, "binding");
        this.writeChecks = Objects.requireNonNull(writeChecks, "writeChecks");
    }

    /**
     * Rebuilds the partial model from the message and merge-patches the entity the message's id refers to.
     *
     * @param  message the inbound patch command, never {@code null}.
     * @return         a {@code Mono} completing when the patch has been applied, erroring when the payload cannot be
     *                 rebuilt, a field is refused, the row does not exist or is not owned, or the use case fails.
     */
    public Mono<Void> onPatch(final EventMessage message) {

        Objects.requireNonNull(message, MESSAGE_ARG);

        return acting.run(message, () -> {

            writeChecks.checkPatch(mapper.toModel(message, modelClass));
            final Object partial = mapper.toModel(message, binding.bodyClass());
            return patchCall.apply(idParser.apply(message.entityId()), MergeDtoPatch.of(partial), binding.applier());
        }).then();
    }

    /**
     * Returns a function that unwraps each inbound message and patches the targeted entity, for binding to a broker
     * destination as a reactive consumer.
     *
     * @return the patch function.
     */
    public Function<Flux<Message<EventMessage>>, Mono<Void>> function() {

        return flux -> RefusedMessageSkipper.consume(flux, this::onPatch, PATCH_OPERATION);
    }

    private static <I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> PatchCall<I, M> call(
        final ReactiveInputPortApplyPatchById<I, M> port, final Optional<OwnershipScope> scope) {

        if (scope.isPresent()) {

            final OwnershipScope actingScope = scope.get();
            return (id, patch, applier) -> port.applyPatchById(actingScope, id, patch, applier, snapshot -> true);
        }
        return (id, patch, applier) -> port.applyPatchById(id, patch, applier, snapshot -> true);
    }

    /**
     * The patch use case's call, with the scope and the unconditional precondition already applied.
     *
     * @param <I> the entity identifier type.
     * @param <M> the entity model type.
     */
    @FunctionalInterface
    private interface PatchCall<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> {

        /**
         * Applies the patch to the entity.
         *
         * @param  id      the id of the row to change.
         * @param  patch   the merge patch.
         * @param  applier the per-entity applier merging the patch.
         * @return         the publisher of the patched model.
         */
        Flow.Publisher<M> apply(I id, Patch patch, PatchApplier<M> applier);
    }
}

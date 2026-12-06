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

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortRestoreByIdOwned;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortSaveOwned;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortWriteByIdOwned;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * The scope-taking reactive write use cases a {@link ReactiveMessageCommandDispatcher} drives for an entity whose
 * rows belong to a subject.
 *
 * <p>
 * The reactive peer of {@link ReactiveWritePorts} for an {@code @OwnedBy} entity. Nothing ambient survives Reactor,
 * so an owned entity's reactive service takes the caller's
 * {@link dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope}
 * as an argument instead of reading it from a context; the dispatcher passes the scope of the configured messaging
 * principal. A {@code null} component disables the matching command. The update and delete components are both
 * typed by the by-id write port, because an owned service carries the two together. The restore component, present only
 * for a soft-deleting entity,
 * is scope-taking too, so a message restores only the configured principal's own deleted rows.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveOwnedWritePorts<UUID, NoteModel> ports = new ReactiveOwnedWritePorts<>(service, service, service, service);
 * }
 *
 * @param  <I>     the entity identifier type.
 * @param  <M>     the entity model type.
 * @param  save    the scoped reactive save use case, or {@code null} when not carried.
 * @param  update  the scoped reactive update use case, or {@code null} when not carried.
 * @param  delete  the scoped reactive delete use case, or {@code null} when not carried.
 * @param  restore the scoped reactive restore use case of a soft-deleting entity, or {@code null} when not carried.
 * @author         Malcolm Rozé
 * @see            ReactiveMessageCommandDispatcher
 * @since          0.9.0
 */
@SuppressFBWarnings(
    value = "EI_EXPOSE_REP",
    justification = "Input ports are shared singleton beans, deliberately exposed by reference")
public record ReactiveOwnedWritePorts<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>(
    @Nullable ReactiveInputPortSaveOwned<I, M> save, @Nullable ReactiveInputPortWriteByIdOwned<I, M> update,
    @Nullable ReactiveInputPortWriteByIdOwned<I, M> delete, @Nullable ReactiveInputPortRestoreByIdOwned<I> restore) {

    /**
     * Bundles the save, update and delete use cases of an owned entity that has no restore.
     *
     * @param save   the scoped reactive save use case, or {@code null} when not carried.
     * @param update the scoped reactive update use case, or {@code null} when not carried.
     * @param delete the scoped reactive delete use case, or {@code null} when not carried.
     */
    public ReactiveOwnedWritePorts(
        final @Nullable ReactiveInputPortSaveOwned<I, M> save,
        final @Nullable ReactiveInputPortWriteByIdOwned<I, M> update,
        final @Nullable ReactiveInputPortWriteByIdOwned<I, M> delete) {

        this(save, update, delete, null);
    }
}

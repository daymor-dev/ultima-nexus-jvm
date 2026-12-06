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

import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortDeleteById;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortRestoreById;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortSave;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortUpdateById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * The reactive write use-case ports a
 * {@link ReactiveMessageCommandDispatcher} drives, bundled so each inbound
 * command is wired in one place.
 *
 * <p>
 * The reactive peer of the blocking {@code WritePorts}: a {@code null}
 * component disables the matching command, so a binding that carries only
 * save passes {@code null} for the others and the dispatcher rejects a
 * call to a disabled operation. Grouping the ports keeps the dispatcher's
 * construction to a single argument as the command surface grows.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveWritePorts<UUID, OrderModel> ports = new ReactiveWritePorts<>(savePort, updatePort, deletePort, restorePort);
 * }
 *
 * @param  <I>     the entity identifier type.
 * @param  <M>     the entity model type.
 * @param  save    the reactive save use case, or {@code null} when not
 *                 carried.
 * @param  update  the reactive update use case, or {@code null} when not
 *                 carried.
 * @param  delete  the reactive delete use case, or {@code null} when not
 *                 carried.
 * @param  restore the reactive restore use case of a soft-deleting
 *                 entity, or {@code null} when not carried.
 * @author         Malcolm Rozé
 * @see            ReactiveMessageCommandDispatcher
 * @since          0.9.0
 */
@SuppressFBWarnings(
    value = "EI_EXPOSE_REP",
    justification = "Input ports are shared singleton beans, deliberately exposed by reference")
public record ReactiveWritePorts<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>(
    @Nullable ReactiveInputPortSave<I, M> save, @Nullable ReactiveInputPortUpdateById<I, M> update,
    @Nullable ReactiveInputPortDeleteById<I> delete, @Nullable ReactiveInputPortRestoreById<I> restore) {

    /**
     * Bundles the save, update and delete use cases of an entity that has no restore.
     *
     * @param save   the reactive save use case, or {@code null} when not carried.
     * @param update the reactive update use case, or {@code null} when not carried.
     * @param delete the reactive delete use case, or {@code null} when not carried.
     */
    public ReactiveWritePorts(
        final @Nullable ReactiveInputPortSave<I, M> save, final @Nullable ReactiveInputPortUpdateById<I, M> update,
        final @Nullable ReactiveInputPortDeleteById<I> delete) {

        this(save, update, delete, null);
    }
}

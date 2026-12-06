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

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortApplyPatchById;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortDeleteById;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortRestoreById;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortSave;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortUpdateById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * The write use-case ports a {@link MessageCommandDispatcher} drives,
 * bundled so each inbound command is wired in one place.
 *
 * <p>
 * A {@code null} component disables the matching command: a binding that
 * carries only save passes {@code null} for the others, and the
 * dispatcher rejects a call to a disabled operation. Grouping the ports
 * keeps the dispatcher's construction to a single argument as the command
 * surface grows, rather than one constructor parameter per operation.
 * </p>
 *
 * {@snippet :
 *
 * WritePorts<UUID, OrderModel> ports = new WritePorts<>(savePort, updatePort, deletePort, restorePort, patchPort);
 * }
 *
 * @param  <I>     the entity identifier type.
 * @param  <M>     the entity model type.
 * @param  save    the save use case, or {@code null} when not carried.
 * @param  update  the update use case, or {@code null} when not
 *                 carried.
 * @param  delete  the delete use case, or {@code null} when not
 *                 carried.
 * @param  restore the restore use case, or {@code null} when not
 *                 carried.
 * @param  patch   the patch-by-id use case, or {@code null} when not
 *                 carried.
 * @author         Malcolm Rozé
 * @see            MessageCommandDispatcher
 * @since          0.9.0
 */
@SuppressFBWarnings(
    value = "EI_EXPOSE_REP",
    justification = "Input ports are shared singleton beans, deliberately exposed by reference")
public record WritePorts<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>(
    @Nullable InputPortSave<I, M> save, @Nullable InputPortUpdateById<I, M> update,
    @Nullable InputPortDeleteById<I, M> delete, @Nullable InputPortRestoreById<I, M> restore,
    @Nullable InputPortApplyPatchById<I, M> patch) {}

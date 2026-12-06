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

import dev.daymor.ultimanexus.jvm.application.port.input.bulk.InputPortDeleteAllById;
import dev.daymor.ultimanexus.jvm.application.port.input.bulk.InputPortSaveAll;
import dev.daymor.ultimanexus.jvm.application.port.input.bulk.InputPortUpdateAll;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * The body-driven bulk use-case ports a {@link BulkCommandDispatcher}
 * drives, bundled so each inbound command is wired in one place.
 *
 * <p>
 * A {@code null} component disables the matching command: an entity that
 * enables only {@code saveAll} over messaging passes {@code null} for the
 * others, and the dispatcher rejects a call to a disabled operation.
 * </p>
 *
 * {@snippet :
 *
 * BulkPorts<UUID, OrderModel> ports = new BulkPorts<>(saveAllPort, updateAllPort, deleteAllPort);
 * }
 *
 * @param  <I>       the entity identifier type.
 * @param  <M>       the entity model type.
 * @param  saveAll   the save-all use case, or {@code null} when not
 *                   carried.
 * @param  updateAll the update-all use case, or {@code null} when not
 *                   carried.
 * @param  deleteAll the delete-all-by-id use case, or {@code null} when
 *                   not carried.
 * @author           Malcolm Rozé
 * @see              BulkCommandDispatcher
 * @since            0.9.0
 */
@SuppressFBWarnings(
    value = "EI_EXPOSE_REP",
    justification = "Input ports are shared singleton beans, deliberately exposed by reference")
public record BulkPorts<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>(
    @Nullable InputPortSaveAll<I, M> saveAll, @Nullable InputPortUpdateAll<I, M> updateAll,
    @Nullable InputPortDeleteAllById<I> deleteAll) {}

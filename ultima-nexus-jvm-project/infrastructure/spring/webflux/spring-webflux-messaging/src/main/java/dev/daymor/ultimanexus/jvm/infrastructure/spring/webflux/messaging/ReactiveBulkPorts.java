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

import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortDeleteAllById;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortSaveAll;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortUpdateAll;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * The reactive body-driven bulk use-case ports a {@link ReactiveBulkCommandDispatcher} drives, bundled so each inbound
 * command is wired in one place.
 *
 * <p>
 * The reactive peer of the blocking {@code BulkPorts}: a {@code null} component disables the matching command, so a
 * binding that carries only save-all passes {@code null} for the others and the dispatcher rejects a call to a
 * disabled operation.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveBulkPorts<UUID, OrderModel> ports = new ReactiveBulkPorts<>(saveAllPort, updateAllPort, deleteAllPort);
 * }
 *
 * @param  <I>       the entity identifier type.
 * @param  <M>       the entity model type.
 * @param  saveAll   the reactive save-all use case, or {@code null} when not carried.
 * @param  updateAll the reactive update-all use case, or {@code null} when not carried.
 * @param  deleteAll the reactive delete-all-by-id use case, or {@code null} when not carried.
 * @author           Malcolm Rozé
 * @see              ReactiveOwnedBulkPorts
 * @since            0.9.0
 */
@SuppressFBWarnings(
    value = "EI_EXPOSE_REP",
    justification = "Input ports are shared singleton beans, deliberately exposed by reference")
public record ReactiveBulkPorts<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>(
    @Nullable ReactiveInputPortSaveAll<I, M> saveAll, @Nullable ReactiveInputPortUpdateAll<I, M> updateAll,
    @Nullable ReactiveInputPortDeleteAllById<I> deleteAll) {}

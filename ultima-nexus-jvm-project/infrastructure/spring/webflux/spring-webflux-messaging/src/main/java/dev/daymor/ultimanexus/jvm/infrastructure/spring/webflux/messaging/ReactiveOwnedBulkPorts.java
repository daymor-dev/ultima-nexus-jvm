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
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortSaveAllOwned;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortUpdateAll;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * The scope-taking reactive bulk use-case ports a {@link ReactiveBulkCommandDispatcher} drives for an entity whose
 * rows belong to a subject, the peer of {@link ReactiveOwnedWritePorts}.
 *
 * <p>
 * The save-all use case is the owned interface, because an owned create decides the owner instead of accepting one;
 * update-all and delete-all take the scope through the scope-taking overload every bulk port declares, which the
 * generated owned service implements. A {@code null} component disables the matching command.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveOwnedBulkPorts<UUID, NoteModel> ports
 *     = new ReactiveOwnedBulkPorts<>(saveAllPort, updateAllPort, deleteAllPort);
 * }
 *
 * @param  <I>       the entity identifier type.
 * @param  <M>       the entity model type.
 * @param  saveAll   the scope-taking save-all use case, or {@code null} when not carried.
 * @param  updateAll the update-all use case, whose scope-taking overload is driven, or {@code null} when not carried.
 * @param  deleteAll the delete-all-by-id use case, whose scope-taking overload is driven, or {@code null} when not
 *                   carried.
 * @author           Malcolm Rozé
 * @see              ReactiveBulkPorts
 * @since            0.9.0
 */
@SuppressFBWarnings(
    value = "EI_EXPOSE_REP",
    justification = "Input ports are shared singleton beans, deliberately exposed by reference")
public record ReactiveOwnedBulkPorts<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>(
    @Nullable ReactiveInputPortSaveAllOwned<I, M> saveAll, @Nullable ReactiveInputPortUpdateAll<I, M> updateAll,
    @Nullable ReactiveInputPortDeleteAllById<I> deleteAll) {}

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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable;

import java.io.Serializable;
import java.util.function.Predicate;

import org.springframework.transaction.annotation.Transactional;

import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortRestoreById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Spring-managed service interface for restoring a soft-deleted entity
 * by its identifier, extending {@link InputPortRestoreById} with
 * {@link Transactional} boundaries.
 *
 * <p>
 * The interface applies {@code @Transactional(readOnly = true)} at the
 * type level and overrides the {@link #restoreById(Comparable)} methods
 * with a writable {@code @Transactional} so the marker reset runs within
 * a read-write transaction, mirroring {@link ServiceDeleteById}.
 * </p>
 *
 * {@snippet :
 * @Service
 * public class DraftService implements ServiceRestoreById<UUID, Draft> {
 *
 *     @Override
 *     public OutputPortRestoreById<UUID> getOutputPortRestoreById() {
 *
 *         return outputPort;
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        InputPortRestoreById
 * @see        ServiceDeleteById
 * @since      0.9.0
 */
@Transactional(readOnly = true)
public interface ServiceRestoreById<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends InputPortRestoreById<I, M> {

    @Override
    @Transactional
    default void restoreById(final I id) {

        InputPortRestoreById.super.restoreById(id);
    }

    @Override
    @Transactional
    default void restoreById(final I id, final Predicate<VersionSnapshot> precondition) {

        InputPortRestoreById.super.restoreById(id, precondition);
    }
}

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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.service;

import java.io.Serializable;
import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortRestoreById;

/**
 * Reactive Spring service interface for restoring a soft-deleted entity by its
 * identifier, extending {@link ReactiveInputPortRestoreById}, running the write
 * in a transaction.
 *
 * <p>
 * The restore is one statement that matches only a currently soft-deleted
 * row, so unlike {@link ReactiveServiceDeleteById} it needs no existence check
 * of its own: the output port reports an id that addresses no soft-deleted row
 * as a {@code NotFoundException}, which the exception advice renders as a
 * {@code 404} problem detail exactly as the blocking stack does. Write guards
 * are not consulted: bringing a row back adds no state a guard could refuse,
 * and the blocking restore consults none either.
 * </p>
 *
 * {@snippet :
 * @Service
 * public class ItemService implements ReactiveServiceRestoreById<UUID> {
 *
 *     @Override
 *     public ReactiveOutputPortRestoreById<UUID> getReactiveOutputPortRestoreById() {
 *
 *         return outputPort;
 *     }
 *
 *     @Override
 *     public ReactiveWriteTransaction getWriteTransaction() {
 *
 *         return writeTransaction;
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @see        ReactiveInputPortRestoreById
 * @since      0.9.0
 */
public interface ReactiveServiceRestoreById<I extends Comparable<? super I> & Serializable>
    extends ReactiveInputPortRestoreById<I>, ReactiveServiceTransactional {

    /**
     * Restores the entity inside a write transaction.
     *
     * {@snippet :
     *
     * Flow.Publisher<Void> restored = itemService.restoreById(id);
     * }
     *
     * @param  id The id to restore.
     * @return    Completion, or a {@code NotFoundException} when no soft-deleted row carries the id.
     */
    @Override
    default Flow.Publisher<Void> restoreById(final I id) {

        return transactional(ReactiveInputPortRestoreById.super.restoreById(id));
    }
}

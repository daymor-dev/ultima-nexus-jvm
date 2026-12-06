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

import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortFindById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive Spring service interface for finding an entity by its
 * identifier, extending {@link ReactiveInputPortFindById}.
 *
 * <p>
 * Reads run without a transaction. A reactive store loads nothing lazily, so a
 * read transaction would add nothing but a connection held for the whole call.
 * </p>
 *
 * {@snippet :
 * @Service
 * public class ItemService implements ReactiveServiceFindById<UUID, Item> {
 *
 *     @Override
 *     public ReactiveOutputPortFindById<UUID, Item> getReactiveOutputPortFindById() {
 *
 *         return outputPort;
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ReactiveInputPortFindById
 * @since      0.9.0
 */
public interface ReactiveServiceFindById<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends ReactiveInputPortFindById<I, M> {

    /**
     * Returns the model class, which names the entity when a write or read addresses an id the store
     * does not hold.
     *
     * {@snippet :
     *
     * @Override
     * public Class<Item> getModelClass() {
     *
     *     return Item.class;
     * }
     * }
     *
     * @return The model class.
     */
    Class<M> getModelClass();

    /**
     * Reads the entity, failing with a {@code NotFoundException} when the id addresses no row.
     *
     * <p>
     * The output port completes empty for an absent row, which the controller would otherwise render
     * as a bare {@code 404} with no body. Signalling the error instead lets the exception advice
     * render the same problem detail the blocking stack returns.
     * </p>
     *
     * {@snippet :
     *
     * Flow.Publisher<Item> item = itemService.findById(id);
     * }
     *
     * @param  id The id to read.
     * @return    The found entity, or an error when the id addresses no row.
     */
    @Override
    default Flow.Publisher<M> findById(final I id) {

        return ReactiveNotFoundGuard.orNotFound(ReactiveInputPortFindById.super.findById(id), getModelClass(), id);
    }
}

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

import dev.daymor.ultimanexus.jvm.application.contract.writable.WriteAttempt;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortSave;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive Spring service interface for saving an entity, extending
 * {@link ReactiveInputPortSave} and running the save in a transaction.
 *
 * <p>
 * {@link #save(Identifiable)} runs in a transaction opened inside its own chain through
 * {@link ReactiveServiceTransactional}, so every statement of the save joins
 * it and commits or rolls back as one.
 * </p>
 *
 * {@snippet :
 * @Service
 * public class ItemService implements ReactiveServiceSave<UUID, Item> {
 *
 *     @Override
 *     public ReactiveOutputPortSave<Item> getReactiveOutputPortSave() {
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
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ReactiveInputPortSave
 * @since      0.9.0
 */
public interface ReactiveServiceSave<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends ReactiveInputPortSave<I, M>, ReactiveServiceWriteGuarded<I, M>, ReactiveServiceWritePreparation<I, M>,
    ReactiveServiceTransactional {

    @Override
    default Flow.Publisher<M> save(final M model) {

        final M prepared = prepareCreate(model);

        return transactional(
            guarded(new WriteAttempt.Create<>(prepared), () -> ReactiveInputPortSave.super.save(prepared)));
    }
}

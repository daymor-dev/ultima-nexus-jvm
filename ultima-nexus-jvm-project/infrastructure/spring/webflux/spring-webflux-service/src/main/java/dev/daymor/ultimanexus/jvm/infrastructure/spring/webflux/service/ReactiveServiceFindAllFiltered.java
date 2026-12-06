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

import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortFindAllFiltered;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive Spring service interface for streaming the entities matching a
 * filter, extending {@link ReactiveInputPortFindAllFiltered}.
 *
 * <p>
 * Reads run without a transaction. A reactive store loads nothing lazily, so a
 * read transaction would add nothing but a connection held for the whole call.
 * </p>
 *
 * {@snippet :
 * @Service
 * public class ItemService implements ReactiveServiceFindAllFiltered<UUID, Item> {
 *
 *     @Override
 *     public ReactiveOutputPortFindAllFiltered<UUID, Item> getReactiveOutputPortFindAllFiltered() {
 *
 *         return outputPort;
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ReactiveInputPortFindAllFiltered
 * @since      0.9.0
 */
public interface ReactiveServiceFindAllFiltered<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>> extends ReactiveInputPortFindAllFiltered<I, M> {}

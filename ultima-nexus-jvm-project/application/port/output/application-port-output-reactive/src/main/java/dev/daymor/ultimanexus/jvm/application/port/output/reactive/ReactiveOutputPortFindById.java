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

package dev.daymor.ultimanexus.jvm.application.port.output.reactive;

import java.io.Serializable;
import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive output port for retrieving an entity by its identifier
 * non-blockingly.
 *
 * <p>
 * The reactive peer of the blocking find-by-id output port: it returns a
 * {@link Flow.Publisher} that emits the single found model, or completes
 * empty when no entity has the given id. Emptiness therefore carries the
 * "not found" signal that the blocking port expresses with an empty
 * {@link java.util.Optional}, letting the calling input port decide how to
 * react without blocking a thread.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Company> found = reactiveOutputPortFindById.findById(id);
 * // empty completion means "not found"
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface ReactiveOutputPortFindById<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> {

    /**
     * Retrieves the entity identified by {@code id}.
     *
     * @param  id The ID of the {@link Identifiable} to retrieve.
     * @return    A publisher emitting the single found model, or completing
     *            empty when none exists.
     */
    Flow.Publisher<M> findById(I id);
}

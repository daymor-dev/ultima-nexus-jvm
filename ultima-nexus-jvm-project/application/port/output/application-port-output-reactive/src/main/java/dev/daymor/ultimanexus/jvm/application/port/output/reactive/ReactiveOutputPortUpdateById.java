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
 * Reactive output port for updating an entity by its identifier
 * non-blockingly.
 *
 * <p>
 * The reactive peer of the blocking update-by-id output port: it returns a
 * {@link Flow.Publisher} that emits the single updated model once the
 * write completes, so the application layer never blocks a thread while
 * the reactive adapter performs the update.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Company> updated = reactiveOutputPortUpdateById.updateById(id, company);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface ReactiveOutputPortUpdateById<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>> {

    /**
     * Updates the model identified by {@code id} and emits the updated
     * result.
     *
     * @param  id    The ID of the {@link Identifiable} to update.
     * @param  model The new model state.
     * @return       A publisher emitting the single updated model on
     *               completion.
     */
    Flow.Publisher<M> updateById(I id, M model);
}

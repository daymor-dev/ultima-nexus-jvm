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

/**
 * Reactive output port for deleting an entity by its identifier
 * non-blockingly.
 *
 * <p>
 * The reactive peer of the blocking delete-by-id output port: it returns a
 * completion-only {@link Flow.Publisher} of {@link Void} that emits no
 * element and signals completion once the delete finishes, so the
 * application layer can sequence further work on completion without
 * blocking a thread.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Void> done = reactiveOutputPortDeleteById.deleteById(id);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface ReactiveOutputPortDeleteById<I extends Comparable<? super I> & Serializable> {

    /**
     * Deletes the entity identified by {@code id} and signals completion.
     *
     * @param  id The ID of the entity to delete.
     * @return    A completion-only publisher that emits no element and
     *            completes once the delete finishes.
     */
    Flow.Publisher<Void> deleteById(I id);
}

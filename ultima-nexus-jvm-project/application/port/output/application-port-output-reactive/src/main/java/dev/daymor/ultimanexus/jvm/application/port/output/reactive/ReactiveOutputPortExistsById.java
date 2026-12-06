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
 * Reactive output port for testing an entity's existence by its
 * identifier non-blockingly.
 *
 * <p>
 * The reactive peer of the blocking exists-by-id output port: it returns a
 * {@link Flow.Publisher} that emits a single {@link Boolean} — {@code true}
 * when an entity with the given id exists, {@code false} otherwise — so the
 * application layer can branch on existence without blocking a thread.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Boolean> exists = reactiveOutputPortExistsById.existsById(id);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface ReactiveOutputPortExistsById<I extends Comparable<? super I> & Serializable> {

    /**
     * Tests whether an entity with the given id exists.
     *
     * @param  id The ID to test.
     * @return    A publisher emitting a single {@link Boolean} existence
     *            result.
     */
    Flow.Publisher<Boolean> existsById(I id);
}

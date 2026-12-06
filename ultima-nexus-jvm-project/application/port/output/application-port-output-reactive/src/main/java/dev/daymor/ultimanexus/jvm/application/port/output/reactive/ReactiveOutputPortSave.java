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

import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive output port for persisting an entity non-blockingly.
 *
 * <p>
 * The reactive peer of the blocking save output port: instead of
 * returning the saved model directly, it returns a
 * {@link Flow.Publisher} that emits the single saved model once the write
 * completes. The application layer subscribes to the publisher rather than
 * blocking a thread, so a reactive persistence adapter (for example one
 * built on Spring Data R2DBC) can fulfil the write without occupying the
 * event loop.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Company> saved = reactiveOutputPortSave.save(company);
 * // a Reactor-based adapter adapts Mono<Company> to Flow.Publisher
 * }
 *
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface ReactiveOutputPortSave<M extends Identifiable<?>> {

    /**
     * Persists the model and emits the saved result.
     *
     * @param  model The {@link Identifiable} to save.
     * @return       A publisher emitting the single saved model on
     *               completion.
     */
    Flow.Publisher<M> save(M model);
}

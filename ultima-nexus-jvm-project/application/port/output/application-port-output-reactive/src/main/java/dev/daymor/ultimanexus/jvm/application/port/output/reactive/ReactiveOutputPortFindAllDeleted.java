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
 * Reactive output port for streaming the soft-deleted entities, the trash.
 *
 * <p>
 * The reactive peer of the blocking find-all-deleted output port: it reads
 * past the soft-delete restriction every other reactive read applies and
 * emits exactly the rows a soft delete has hidden, in identifier order so the
 * trash reads the same on every call. An empty trash completes without
 * emitting.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Item> trash = reactiveOutputPortFindAllDeleted.findAllDeleted();
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface ReactiveOutputPortFindAllDeleted<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>> {

    /**
     * Streams every soft-deleted model.
     *
     * @return A publisher emitting the soft-deleted models in identifier order.
     */
    Flow.Publisher<M> findAllDeleted();
}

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

package dev.daymor.ultimanexus.jvm.application.port.input.reactive;

import java.io.Serializable;
import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortSave;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive input port for persisting an entity non-blockingly.
 *
 * <p>
 * The reactive peer of the blocking save input port: it returns a
 * {@link Flow.Publisher} emitting the single saved model and delegates to
 * the reactive save output port, so a generated reactive application
 * service implements it by supplying that port.
 * </p>
 *
 * {@snippet :
 * @Service
 * public class MyService implements ReactiveInputPortSave<UUID, Item> {
 *
 *     private final MyReactiveOutputPort outputPort;
 *
 *     @Override
 *     public ReactiveOutputPortSave<Item> getReactiveOutputPortSave() {
 *
 *         return outputPort;
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface ReactiveInputPortSave<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> {

    /**
     * Gets the reactive output port for saving an object.
     *
     * @return The reactive output port.
     */
    ReactiveOutputPortSave<M> getReactiveOutputPortSave();

    /**
     * Saves the model reactively.
     *
     * @param  model The {@link Identifiable} to save.
     * @return       A publisher emitting the single saved model.
     */
    default Flow.Publisher<M> save(final M model) {

        return getReactiveOutputPortSave().save(model);
    }
}

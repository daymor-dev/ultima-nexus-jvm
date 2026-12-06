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

package dev.daymor.ultimanexus.jvm.adapter.input.writable;

import java.io.Serializable;
import java.util.function.UnaryOperator;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.adapter.AsyncAdaptation;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortSave;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Input adapter for saving a new entity.
 *
 * <p>
 * {@code InputAdapterSave} bridges the external interface
 * (for example, a REST controller) to the
 * {@link InputPortSave} input port. It uses
 * {@link Adaptable} pipelines to convert the incoming object
 * into the domain model and to convert the persisted model
 * back into the output representation.
 * </p>
 *
 * {@snippet :
 * public class MyController implements InputAdapterSave<String, UUID, Dto, Item, Dto> {
 *
 *     @Override
 *     public Adaptable<Dto, Item, Dto> saveInputAdapters() {
 *
 *         return Adaptable.from(mapper::toEntity);
 *     }
 *
 *     @Override
 *     public Adaptable<Item, Dto, Dto> saveOutputAdapters() {
 *
 *         return Adaptable.from(mapper::toDto);
 *     }
 * }
 * }
 *
 * @param  <I>         The ID of type Comparable and Serializable.
 * @param  <I_ADAPTED> The adapted ID of type Comparable and Serializable.
 * @param  <IN>        The input type.
 * @param  <M>         The {@link Identifiable} model.
 * @param  <OUT>       The output type.
 * @author             Malcolm Rozé
 * @since              0.9.0
 */
public interface InputAdapterSave<I extends Comparable<? super I> & Serializable,
    I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable, IN, M extends Identifiable<I_ADAPTED>, OUT> {

    /**
     * Gets the input port for saving an object.
     *
     * @return The input port.
     */
    InputPortSave<I_ADAPTED, M> getInputPortSave();

    /**
     * Saves the model.
     *
     * @param  model The model to save.
     * @return       The saved model.
     */
    default M saveModel(final M model) {

        return getInputPortSave().save(model);
    }

    /**
     * Gets the input adapters to adapt the model before saving the model.
     *
     * @return The input adapters.
     */
    Adaptable<IN, M, OUT> saveInputAdapters();

    /**
     * Gets the output adapters to adapt the model after saving the model.
     *
     * @return The output adapters.
     */
    Adaptable<M, OUT, OUT> saveOutputAdapters();

    /**
     * Save an object.
     *
     * @param  object The object to save.
     * @return        An output.
     */
    default OUT save(final IN object) {

        return Adaptable.adaptProcess(object, saveInputAdapters(), saveOutputAdapters(), this::saveModel);
    }

    /**
     * Saves an object after the caller has amended the mapped model.
     *
     * <p>
     * For a nested resource, whose parent is named by the path and must not be in
     * the body. The parent is a reference to a row that already exists, so the only
     * value a request shape could carry for it is an id-only instance of the related
     * type — and where that type declares constraints of its own, no such instance
     * is valid, so the request is rejected before the handler runs. The amendment
     * therefore happens on the mapped <em>model</em>, where an id-only reference is
     * exactly what the persistence layer wants, and after bean validation has
     * already accepted a body that never mentioned the parent.
     * </p>
     *
     * {@snippet :
     * return save(body, model -> model.toBuilder().shelf(parentRef).build());
     * }
     *
     * @param  object    The object to save.
     * @param  amendment Applied to the mapped model before it is persisted.
     * @return           An output.
     */
    default OUT save(final IN object, final UnaryOperator<M> amendment) {

        return Adaptable.adaptProcess(object, saveInputAdapters(), saveOutputAdapters(),
            model -> saveModel(amendment.apply(model)));
    }

    /**
     * Saves an object asynchronously-friendly: runs the input mapping and
     * the persist, returning the saved model without the output adapter.
     *
     * <p>
     * The output adapter builds a request-relative {@code Location}, which
     * cannot be read off the request thread once the servlet request is
     * recycled. An {@code @Async} operation therefore dispatches this
     * request-context-free variant — the saved model is the asynchronous
     * job's result, and the input adapter's stop branch (a failed input
     * adaptation) surfaces as the job's failure.
     * </p>
     *
     * @param  object The object to save.
     * @return        The saved model.
     */
    default M saveModelFrom(final IN object) {

        return saveInputAdapters().adapt(object).fold(this::saveModel, AsyncAdaptation::stopped);
    }
}

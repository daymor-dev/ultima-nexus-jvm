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

package dev.daymor.ultimanexus.jvm.adapter.input.readable;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.application.port.input.readable.InputPortFindByBusinessKey;

/**
 * Input adapter for retrieving an entity by its business key.
 *
 * <p>
 * {@code InputAdapterFindByBusinessKey} bridges the external interface
 * (for example, a REST controller) to the
 * {@link InputPortFindByBusinessKey} input port, the inverse-of-id
 * sibling of {@link InputAdapterFindById}. The business-key value
 * arrives already in its target type from the web layer, so only the
 * outgoing model is adapted through an {@link Adaptable} pipeline.
 * </p>
 *
 * {@snippet :
 * public class PaymentController implements InputAdapterFindByBusinessKey<String, Payment, Dto> {
 *
 *     @Override
 *     public Adaptable<Payment, Dto, Dto> findByBusinessKeyOutputAdapters() {
 *
 *         return Adaptable.from(mapper::toDto);
 *     }
 * }
 * }
 *
 * @param  <K>   The business-key value type.
 * @param  <M>   The model type.
 * @param  <OUT> The output type.
 * @author       Malcolm Rozé
 * @see          InputAdapterFindById
 * @since        0.9.0
 */
public interface InputAdapterFindByBusinessKey<K, M, OUT> {

    /**
     * Gets the input port for finding an object by its business key.
     *
     * @return The input port.
     */
    InputPortFindByBusinessKey<K, M> getInputPortFindByBusinessKey();

    /**
     * Gets the model by business key.
     *
     * @param  businessKey The business-key value to look up.
     * @return             The model.
     */
    default M findModelByBusinessKey(final K businessKey) {

        return getInputPortFindByBusinessKey().findByBusinessKey(businessKey);
    }

    /**
     * Gets the output adapters to adapt the model after the lookup.
     *
     * @return The output adapters.
     */
    Adaptable<M, OUT, OUT> findByBusinessKeyOutputAdapters();

    /**
     * Retrieves an object by its business key.
     *
     * @param  businessKey The business-key value to look up.
     * @return             An output.
     */
    default OUT findByBusinessKey(final K businessKey) {

        return Adaptable.adaptProcess(businessKey, Adaptable.<K, OUT>identity(), findByBusinessKeyOutputAdapters(),
            this::findModelByBusinessKey);
    }
}

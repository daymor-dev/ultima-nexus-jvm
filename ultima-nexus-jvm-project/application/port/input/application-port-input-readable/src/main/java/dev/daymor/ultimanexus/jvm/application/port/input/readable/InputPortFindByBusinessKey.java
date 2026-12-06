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

package dev.daymor.ultimanexus.jvm.application.port.input.readable;

import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortFindByBusinessKey;

/**
 * Ready-to-use input port for finding an entity by its business key.
 *
 * <p>
 * {@code InputPortFindByBusinessKey} provides a default
 * lookup-or-throw over an {@link OutputPortFindByBusinessKey}, the
 * inverse-of-id sibling of {@link InputPortFindById}: it returns the
 * single entity whose {@code @BusinessKey} field equals the supplied
 * value, or raises a {@link NotFoundException} when none matches.
 * Application services only supply the output port and the model class.
 * </p>
 *
 * {@snippet :
 * @Service
 * public class PaymentService implements InputPortFindByBusinessKey<String, Payment> {
 *
 *     private final PaymentOutputPort outputPort;
 *
 *     @Override
 *     public OutputPortFindByBusinessKey<String, Payment> getOutputPortFindByBusinessKey() {
 *
 *         return outputPort;
 *     }
 *
 *     @Override
 *     public Class<Payment> getModelClass() {
 *
 *         return Payment.class;
 *     }
 * }
 * }
 *
 * @param  <K> The business-key value type.
 * @param  <M> The model type.
 * @author     Malcolm Rozé
 * @see        InputPortFindById
 * @since      0.9.0
 */
public interface InputPortFindByBusinessKey<K, M> {

    /**
     * Gets the output port for finding an object by its business key.
     *
     * @return The output port.
     */
    OutputPortFindByBusinessKey<K, M> getOutputPortFindByBusinessKey();

    /**
     * Gets the model class.
     *
     * @return The model class.
     */
    Class<M> getModelClass();

    /**
     * Retrieves the entity whose business key equals
     * {@code businessKey}.
     *
     * @param  businessKey       The business-key value to look up.
     * @return                   The matching entity.
     * @throws NotFoundException If no entity has the given business key.
     */
    default M findByBusinessKey(final K businessKey) {

        return getOutputPortFindByBusinessKey().findByBusinessKey(businessKey)
            .orElseThrow(() -> new NotFoundException(getModelClass(), businessKey));
    }
}

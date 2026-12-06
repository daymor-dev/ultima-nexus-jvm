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

/**
 * Reactive output port finding one row by its business key, the natural identifier an entity declares with
 * {@code @BusinessKey}.
 *
 * <p>
 * A single-property key is the value itself; a compound key is a map from each key property to its value. The publisher
 * completes empty when no row holds the key.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Account> found = reactiveOutputPortFindByBusinessKey.findByBusinessKey("ACC-1");
 * }
 *
 * @param  <K> The business key type.
 * @param  <M> The model.
 * @author     Malcolm Rozé
 * @see        ReactiveOutputPortFindByBusinessKeyOwned
 * @since      0.9.0
 */
public interface ReactiveOutputPortFindByBusinessKey<K, M> {

    /**
     * Retrieves the row holding the business key.
     *
     * @param  businessKey The business key.
     * @return             A publisher emitting the single found model, or completing empty when no row holds the key.
     */
    Flow.Publisher<M> findByBusinessKey(K businessKey);
}

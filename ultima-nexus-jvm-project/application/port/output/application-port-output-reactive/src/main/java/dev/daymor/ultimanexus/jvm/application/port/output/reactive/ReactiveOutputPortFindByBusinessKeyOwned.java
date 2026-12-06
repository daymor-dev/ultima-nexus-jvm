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

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;

/**
 * Reactive output port finding one row of an owned entity by its business key, narrowed to the rows the caller may
 * reach.
 *
 * <p>
 * The key is looked up among the rows of the scope, never across the table: a row outside the scope completes empty,
 * exactly as an absent key does, so the answer does not disclose that the key is real. This is the by-key twin of
 * {@link ReactiveOutputPortFindByIdOwned}.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Coupon> found = port.findByBusinessKey(scope, "SPRING-10");
 * // empty completion means "not found, or not yours"
 * }
 *
 * @param  <K> The business key type.
 * @param  <M> The model.
 * @author     Malcolm Rozé
 * @see        ReactiveOutputPortFindByIdOwned
 * @since      0.9.0
 */
public interface ReactiveOutputPortFindByBusinessKeyOwned<K, M> extends ReactiveOutputPortFindByBusinessKey<K, M> {

    /**
     * Retrieves the row holding the business key, within the caller's scope.
     *
     * @param  scope       The rows the caller may reach, resolved by the caller.
     * @param  businessKey The business key.
     * @return             A publisher emitting the single found model, or completing empty when no row of the scope
     *                     holds the key.
     */
    Flow.Publisher<M> findByBusinessKey(OwnershipScope scope, K businessKey);

    /**
     * Finds only among the rows of no owner, because no caller was named.
     *
     * @param  businessKey The business key.
     * @return             A publisher completing empty for a row any subject owns.
     */
    @Override
    default Flow.Publisher<M> findByBusinessKey(final K businessKey) {

        return findByBusinessKey(OwnershipScope.closed(), businessKey);
    }
}

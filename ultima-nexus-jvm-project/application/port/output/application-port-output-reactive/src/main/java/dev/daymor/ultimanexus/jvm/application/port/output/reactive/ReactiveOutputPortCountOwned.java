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

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;

/**
 * Reactive output port for counting the rows of an owned entity the caller may
 * reach.
 *
 * <p>
 * The count has to be narrowed by the same scope as the page it describes, or a
 * caller is told there are forty rows and shown three. Like its find-all peer it
 * takes the scope as a parameter, because a reactive adapter cannot read the
 * caller from ambient state at the point it builds its query.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Long> total = reactiveOutputPortCountOwned.count(scope, filter);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @see        ReactiveOutputPortFindAllOwned
 * @since      0.9.0
 */
public interface ReactiveOutputPortCountOwned<I extends Comparable<? super I> & Serializable>
    extends ReactiveOutputPortCountFiltered<I> {

    /**
     * Counts the rows within the caller's scope.
     *
     * @param  scope The rows the caller may reach, resolved by the caller.
     * @return       A publisher emitting the single count, {@code 0} when the
     *               scope matches nothing.
     */
    Flow.Publisher<Long> count(OwnershipScope scope);

    /**
     * Counts the rows matching the filter within the caller's scope.
     *
     * @param  scope  The rows the caller may reach, resolved by the caller.
     * @param  filter The framework-neutral filter request.
     * @return        A publisher emitting the single matching count.
     */
    Flow.Publisher<Long> count(OwnershipScope scope, FilterRequest filter);

    /**
     * Counts nothing, because no caller was named.
     *
     * @return A publisher emitting {@code 0}.
     */
    @Override
    default Flow.Publisher<Long> count() {

        return count(OwnershipScope.closed());
    }

    /**
     * Counts nothing, because no caller was named.
     *
     * @param  filter The framework-neutral filter request.
     * @return        A publisher emitting {@code 0}.
     */
    @Override
    default Flow.Publisher<Long> count(final FilterRequest filter) {

        return count(OwnershipScope.closed(), filter);
    }
}

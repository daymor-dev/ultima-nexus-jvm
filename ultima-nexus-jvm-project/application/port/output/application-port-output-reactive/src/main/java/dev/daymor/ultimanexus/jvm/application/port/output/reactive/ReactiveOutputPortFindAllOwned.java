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
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive output port for streaming a filtered page of an entity declaring
 * {@code @OwnedBy}, narrowed to the rows the caller may reach.
 *
 * <p>
 * The scope is a <strong>parameter</strong>, not ambient state, and that is the
 * whole point of this port existing beside
 * {@link ReactiveOutputPortFindAllFiltered}. A reactive adapter is subscribed by
 * its database client's own pipeline, detached from the request's chain: at the
 * point it builds its query there is no Reactor context, no thread-local
 * security context and no surviving record of who asked. A scope resolved there
 * comes back anonymous, the query narrows to {@code owner IS NULL}, and every
 * caller sees the shared rows and none of their own — with no error and no
 * {@code 403}, reading exactly like an empty table.
 * </p>
 *
 * <p>
 * Because the degradation is to <em>denial</em> rather than to disclosure, a test
 * asserting "one caller cannot see another's rows" passes while the capability is
 * entirely inert. Passing the scope as data is therefore not a matter of taste:
 * ambient state provably cannot cross this boundary, so there is no smaller fix.
 * </p>
 *
 * <p>
 * The caller resolves the scope while still inside the request chain — in the
 * input port's default method, which runs on the request's own thread — and hands
 * it here. An entity declaring no ownership implements
 * {@link ReactiveOutputPortFindAllFiltered} instead and pays nothing for this.
 * </p>
 *
 * {@snippet :
 *
 * OwnershipScope scope = ownershipResolver.resolve(policy);
 *
 * Flow.Publisher<Playlist> page = reactiveOutputPortFindAllOwned.findAll(scope, filter, query);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        OwnershipScope
 * @since      0.9.0
 */
public interface ReactiveOutputPortFindAllOwned<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>> extends ReactiveOutputPortFindAllFiltered<I, M> {

    /**
     * Streams the models matching the filter, within the caller's scope.
     *
     * @param  scope  The rows the caller may reach, resolved by the caller.
     * @param  filter The framework-neutral filter request.
     * @param  query  The pagination, ordering, and fetch plan.
     * @return        A publisher emitting the matching models the caller may
     *                reach, completing empty when the scope matches nothing.
     */
    Flow.Publisher<M> findAll(OwnershipScope scope, FilterRequest filter, FindAllQuery<M> query);

    /**
     * Streams nothing, because no caller was named.
     *
     * <p>
     * Extending the unowned port keeps one accessor in the transport layer whether or
     * not an entity is owned. Reaching this overload means a caller was never resolved,
     * and the only safe answer is the closed scope: an owned entity must not serve rows
     * to a request whose caller is unknown. It delegates rather than throwing, so a path
     * that somehow reaches it denies rather than producing a 500 that a client could use
     * to probe which entities are owned.
     * </p>
     *
     * @param  filter The framework-neutral filter request.
     * @param  query  The pagination, ordering, and fetch plan.
     * @return        A publisher completing empty.
     */
    @Override
    default Flow.Publisher<M> findAll(final FilterRequest filter, final FindAllQuery<M> query) {

        return findAll(OwnershipScope.closed(), filter, query);
    }
}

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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.service;

import java.io.Serializable;
import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortFindByIdOwned;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive Spring service interface for retrieving one row of an owned entity,
 * narrowed to the caller.
 *
 * <p>
 * The owned peer of {@link ReactiveServiceFindById}. A row outside the caller's scope
 * completes empty, which the transport reports as the same {@code 404} an absent
 * identifier produces — answering {@code 403} would confirm the row is real.
 * </p>
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ReactiveServiceFindAllOwned
 * @since      0.9.0
 */
public interface ReactiveServiceFindByIdOwned<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends ReactiveServiceActingScope, ReactiveInputPortFindByIdOwned<I, M> {

    /**
     * Retrieves the row identified by {@code id} when the caller may reach it.
     *
     * @param  scope The caller's resolved scope.
     * @param  id    The ID of the {@link Identifiable} to retrieve.
     * @return       A publisher emitting the found model, or completing empty.
     */
    @Override
    default Flow.Publisher<M> findById(final OwnershipScope scope, final I id) {

        return getReactiveOutputPortFindByIdOwned().findById(scope, id);
    }

    /**
     * Finds as the acting system actor when there is one, else as before.
     */
    @Override
    default Flow.Publisher<M> findById(final I id) {

        return asActor(scope -> findById(scope, id), () -> ReactiveInputPortFindByIdOwned.super.findById(id));
    }
}

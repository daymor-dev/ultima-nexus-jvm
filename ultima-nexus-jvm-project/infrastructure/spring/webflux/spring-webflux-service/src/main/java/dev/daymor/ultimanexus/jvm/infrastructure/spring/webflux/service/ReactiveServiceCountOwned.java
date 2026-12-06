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

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortCountOwned;

/**
 * Reactive Spring service interface for counting an owned entity's rows within the
 * caller's scope.
 *
 * <p>
 * Paired with {@link ReactiveServiceFindAllOwned} so a page's total describes the page
 * beside it: a total counted without the scope tells a caller there are rows they will
 * never be shown.
 * </p>
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @see        ReactiveServiceFindAllOwned
 * @since      0.9.0
 */
public interface ReactiveServiceCountOwned<I extends Comparable<? super I> & Serializable>
    extends ReactiveServiceActingScope, ReactiveInputPortCountOwned<I> {

    /**
     * Counts the rows the caller may reach.
     *
     * @param  scope The caller's resolved scope.
     * @return       A publisher emitting the single count.
     */
    @Override
    default Flow.Publisher<Long> count(final OwnershipScope scope) {

        return getReactiveOutputPortCountOwned().count(scope);
    }

    /**
     * Counts the rows matching the filter that the caller may reach.
     *
     * @param  scope  The caller's resolved scope.
     * @param  filter The framework-neutral filter request.
     * @return        A publisher emitting the single matching count.
     */
    @Override
    default Flow.Publisher<Long> count(final OwnershipScope scope, final FilterRequest filter) {

        return getReactiveOutputPortCountOwned().count(scope, filter);
    }

    /**
     * Counts as the acting system actor when there is one, else as before.
     */
    @Override
    default Flow.Publisher<Long> count() {

        return asActor(this::count, ReactiveInputPortCountOwned.super::count);
    }

    /**
     * Counts matching rows as the acting system actor when there is one, else as before.
     */
    @Override
    default Flow.Publisher<Long> count(final FilterRequest filter) {

        return asActor(scope -> count(scope, filter), () -> ReactiveInputPortCountOwned.super.count(filter));
    }
}

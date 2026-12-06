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
import java.util.Map;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortAggregateOwned;

/**
 * Reactive Spring service interface for aggregating an owned entity's rows within the
 * caller's scope.
 *
 * <p>
 * Paired with {@link ReactiveServiceFindAllOwned} so the totals describe the rows the
 * caller is shown: an aggregate taken without the scope sums rows the listing withholds.
 * </p>
 *
 * {@snippet :
 * @Service
 * public class NoteService implements ReactiveServiceAggregateOwned<UUID> {
 *
 *     @Override
 *     public ReactiveOutputPortAggregateOwned<UUID> getReactiveOutputPortAggregateOwned() {
 *
 *         return outputPort;
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @see        ReactiveServiceCountOwned
 * @since      0.9.0
 */
public interface ReactiveServiceAggregateOwned<I extends Comparable<? super I> & Serializable>
    extends ReactiveServiceActingScope, ReactiveInputPortAggregateOwned<I> {

    /**
     * Aggregates as the acting system actor when there is one, else as before.
     */
    @Override
    default Flow.Publisher<Map<String, @Nullable Object>> aggregate(
        final AggregateRequest aggregate, final FilterRequest filter) {

        return asActor(scope -> aggregate(scope, aggregate, filter),
            () -> ReactiveInputPortAggregateOwned.super.aggregate(aggregate, filter));
    }
}

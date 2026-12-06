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

import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortAggregateFiltered;

/**
 * Reactive Spring service interface for filter-aware aggregation, extending
 * {@link ReactiveInputPortAggregateFiltered}.
 *
 * <p>
 * Reads run without a transaction. A reactive store loads nothing lazily, so a
 * read transaction would add nothing but a connection held for the whole call.
 * </p>
 *
 * {@snippet :
 * @Service
 * public class SaleService implements ReactiveServiceAggregateFiltered<UUID> {
 *
 *     @Override
 *     public ReactiveOutputPortAggregateFiltered<UUID> getReactiveOutputPortAggregateFiltered() {
 *
 *         return outputPort;
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @see        ReactiveInputPortAggregateFiltered
 * @since      0.9.0
 */
public interface ReactiveServiceAggregateFiltered<I extends Comparable<? super I> & Serializable>
    extends ReactiveInputPortAggregateFiltered<I> {}

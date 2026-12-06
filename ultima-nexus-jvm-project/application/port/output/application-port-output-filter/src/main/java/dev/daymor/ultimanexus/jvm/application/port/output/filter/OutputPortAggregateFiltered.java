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

package dev.daymor.ultimanexus.jvm.application.port.output.filter;

import java.io.Serializable;

import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregatableFiltered;

/**
 * Output port for filter-aware aggregation.
 *
 * <p>
 * Infrastructure adapters translate the
 * {@link dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateRequest}
 * into their native aggregation language and the
 * {@link dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest}
 * into their native predicate language; the resulting
 * {@code SELECT ... GROUP BY ...} executes in a single round trip.
 * </p>
 *
 * {@snippet :
 * @Repository
 * public interface SaleRepository extends OutputPortAggregateFiltered<UUID> {
 *     // Spring Data adapter translates AggregateRequest + FilterRequest
 *     // to a CriteriaQuery<Tuple>.
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @see        AggregatableFiltered
 * @since      0.9.0
 */
public interface OutputPortAggregateFiltered<I extends Comparable<? super I> & Serializable>
    extends AggregatableFiltered<I> {}

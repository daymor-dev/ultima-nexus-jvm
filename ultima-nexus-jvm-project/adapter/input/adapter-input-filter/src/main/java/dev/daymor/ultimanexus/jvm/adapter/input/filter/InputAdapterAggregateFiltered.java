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

package dev.daymor.ultimanexus.jvm.adapter.input.filter;

import java.io.Serializable;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.TypedAggregateRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.TypedFilterRequest;
import dev.daymor.ultimanexus.jvm.application.port.input.filter.InputPortAggregateFiltered;

/**
 * Input adapter for filter-aware aggregation: bridges an external
 * interface (typically a REST controller) to an
 * {@link InputPortAggregateFiltered}.
 *
 * <p>
 * The {@code A} type parameter binds the per-entity typed
 * aggregate-request record; its
 * {@link TypedAggregateRequest#toAggregateRequest()} method folds
 * the record into the framework-neutral {@link AggregateRequest}
 * consumed by the persistence chain. The {@code F} parameter
 * binds the entity's typed filter-request record; the input
 * {@link Adaptable} pipeline folds it into the framework
 * {@link FilterRequest}. The resulting
 * {@code List<Map<String, Object>>} is converted to the outbound wire
 * type by the output {@link Adaptable} pipeline.
 * </p>
 *
 * {@snippet :
 * public class SaleInputAdapter
 *     implements InputAdapterAggregateFiltered<SaleFilterRequest, SaleAggregateRequest, UUID, ResponseEntity<?>> {
 *
 *     @Override
 *     public Adaptable<SaleFilterRequest, FilterRequest, ResponseEntity<?>> aggregateFilteredInputAdapters() {
 *
 *         return Adaptable.from(SaleFilterRequest::toFilterRequest);
 *     }
 *
 *     @Override
 *     public Adaptable<List<Map<String, Object>>, ResponseEntity<?>, ResponseEntity<?>> aggregateOutputAdapters() {
 *
 *         return ResponseEntityAdapter.ok();
 *     }
 * }
 * }
 *
 * @param  <F>         The typed filter-request record.
 * @param  <A>         The typed aggregate-request record.
 * @param  <I_ADAPTED> The adapted ID of type Comparable and
 *                     Serializable.
 * @param  <OUT>       The outbound response type.
 * @author             Malcolm Rozé
 * @see                InputPortAggregateFiltered
 * @see                TypedAggregateRequest
 * @since              0.9.0
 */
public interface InputAdapterAggregateFiltered<F extends TypedFilterRequest, A extends TypedAggregateRequest,
    I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable, OUT> {

    /**
     * Returns the input port the adapter delegates to.
     *
     * @return the input port.
     */
    InputPortAggregateFiltered<I_ADAPTED> getInputPortAggregateFiltered();

    /**
     * Returns the input adapter pipeline that folds the typed
     * filter record into a framework {@link FilterRequest} before
     * the persistence chain runs.
     *
     * @return the input-side pipeline.
     */
    Adaptable<F, FilterRequest, OUT> aggregateFilteredInputAdapters();

    /**
     * Returns the output adapter pipeline that translates the
     * resulting list of named-value rows into the outbound
     * response type.
     *
     * @return the output-side pipeline.
     */
    Adaptable<List<Map<String, @Nullable Object>>, OUT, OUT> aggregateOutputAdapters();

    /**
     * Aggregates entities matching the typed filter record, using
     * the projection list and group-by paths declared on the typed
     * aggregate record, by routing through the input and output
     * {@link Adaptable} pipelines.
     *
     * @param  aggregate the typed aggregate record.
     * @param  filter    the typed filter record.
     * @return           the outbound response carrying the rows.
     */
    default OUT aggregateFiltered(final A aggregate, final F filter) {

        final AggregateRequest request = aggregate.toAggregateRequest();
        return Adaptable.adaptProcess(filter, aggregateFilteredInputAdapters(), aggregateOutputAdapters(),
            folded -> getInputPortAggregateFiltered().aggregate(request, folded));
    }

    /**
     * Aggregates entities matching the framework filter using the
     * framework aggregate request, bypassing the typed-record
     * surface. Intended for programmatic callers (sub-resource
     * controllers, scheduled jobs).
     *
     * @param  aggregate the structured aggregate request.
     * @param  filter    the structured filter request.
     * @return           the outbound response.
     */
    default OUT aggregateFiltered(final AggregateRequest aggregate, final FilterRequest filter) {

        final List<Map<String, @Nullable Object>> rows = getInputPortAggregateFiltered().aggregate(aggregate, filter);
        return aggregateOutputAdapters().adapt(rows).fold(Function.identity(), Function.identity());
    }
}

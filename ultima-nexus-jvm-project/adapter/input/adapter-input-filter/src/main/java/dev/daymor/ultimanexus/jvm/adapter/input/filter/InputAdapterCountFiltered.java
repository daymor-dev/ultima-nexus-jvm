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
import java.util.function.Function;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.TypedFilterRequest;
import dev.daymor.ultimanexus.jvm.application.port.input.filter.InputPortCountFiltered;

/**
 * Input adapter for counting entities matching a typed
 * {@link TypedFilterRequest} record.
 *
 * <p>
 * {@code InputAdapterCountFiltered} bridges an external interface
 * (typically a REST controller) to an
 * {@link InputPortCountFiltered} input port. The {@code F} type
 * parameter binds the per-entity typed filter-request record; its
 * {@link TypedFilterRequest#toFilterRequest()} method folds the
 * record into the framework-neutral {@link FilterRequest} consumed
 * by the persistence chain. The resulting {@code long} is
 * converted to the outbound wire type by an {@link Adaptable}
 * pipeline.
 * </p>
 *
 * <p>
 * The unfiltered {@link #count()} verb is answered by delegating
 * through the filter-aware path with {@link FilterRequest#empty()},
 * so a single adapter contract serves both
 * {@code GET /count} and {@code GET /count?...filter...} endpoints.
 * </p>
 *
 * {@snippet :
 * public class CompanyInputAdapter
 *     implements InputAdapterCountFiltered<CompanyFilterRequest, UUID, ResponseEntity<?>> {
 *
 *     @Override
 *     public Adaptable<CompanyFilterRequest, FilterRequest, ResponseEntity<?>> countFilteredInputAdapters() {
 *
 *         return Adaptable.from(CompanyFilterRequest::toFilterRequest);
 *     }
 *
 *     @Override
 *     public Adaptable<Long, ResponseEntity<?>, ResponseEntity<?>> countOutputAdapters() {
 *
 *         return ResponseEntityAdapter.ok();
 *     }
 * }
 * }
 *
 * @param  <F>         The typed filter-request record.
 * @param  <I_ADAPTED> The adapted ID of type Comparable and
 *                     Serializable.
 * @param  <OUT>       The outbound response type.
 * @author             Malcolm Rozé
 * @see                InputPortCountFiltered
 * @see                TypedFilterRequest
 * @since              0.9.0
 */
public interface InputAdapterCountFiltered<F extends TypedFilterRequest,
    I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable, OUT> {

    /**
     * Returns the input port used to obtain the filtered row
     * count.
     *
     * @return The input port.
     */
    InputPortCountFiltered<I_ADAPTED> getInputPortCountFiltered();

    /**
     * Returns the input adapter pipeline that folds the typed
     * filter record into a framework {@link FilterRequest} before
     * the persistence chain runs.
     *
     * @return The input-side pipeline.
     */
    Adaptable<F, FilterRequest, OUT> countFilteredInputAdapters();

    /**
     * Returns the output adapter pipeline that translates the
     * {@code long} count into the outbound response type.
     *
     * @return The output-side pipeline.
     */
    Adaptable<Long, OUT, OUT> countOutputAdapters();

    /**
     * Counts entities matching the typed filter record by routing
     * it through the input and output {@link Adaptable} pipelines:
     * the input pipeline folds the record into a framework
     * {@link FilterRequest} and the output pipeline maps the
     * resulting count to the outbound response type.
     *
     * @param  filter The typed filter record.
     * @return        The outbound response carrying the count.
     */
    default OUT countFiltered(final F filter) {

        return Adaptable.adaptProcess(filter, countFilteredInputAdapters(), countOutputAdapters(),
            request -> getInputPortCountFiltered().count(request));
    }

    /**
     * Counts entities matching the framework filter directly,
     * bypassing the typed-record surface. Intended for
     * programmatic callers (for example sub-resource controllers
     * that pin a relationship-id criterion).
     *
     * @param  filter The structured predicate.
     * @return        The outbound response carrying the count.
     */
    default OUT countFiltered(final FilterRequest filter) {

        final long value = getInputPortCountFiltered().count(filter);
        return countOutputAdapters().adapt(value).fold(Function.identity(), Function.identity());
    }

    /**
     * Counts the rows without any filter, delegating through the
     * filter-aware path with {@link FilterRequest#empty()}.
     *
     * @return The outbound response carrying the count.
     */
    default OUT count() {

        return countFiltered(FilterRequest.empty());
    }
}

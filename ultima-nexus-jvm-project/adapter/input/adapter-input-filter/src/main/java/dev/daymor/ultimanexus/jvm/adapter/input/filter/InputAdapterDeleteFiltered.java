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

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResponseBody;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResponseShaper;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkReturnRepresentation;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.TypedFilterRequest;
import dev.daymor.ultimanexus.jvm.application.port.input.filter.InputPortDeleteFiltered;

/**
 * Input adapter for the predicate-driven bulk delete
 * ({@code DELETE ...?...filter...}).
 *
 * <p>
 * {@code InputAdapterDeleteFiltered} bridges an external interface
 * (typically a Spring MVC controller) to an
 * {@link InputPortDeleteFiltered} input port. The {@code F} type
 * parameter binds the per-entity typed filter-request record; its
 * {@link TypedFilterRequest#toFilterRequest()} method folds the
 * record into the framework-neutral {@link FilterRequest} consumed
 * by the persistence chain. The {@link Adaptable} input pipeline
 * runs this fold inside the canonical
 * {@link Adaptable#adaptProcess(Object, Adaptable, Adaptable,
 * java.util.function.Function) adaptProcess} routing; the adapter
 * shapes the resulting
 * {@link dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult}
 * into a vendor-neutral {@link BulkResponseBody} per the requested
 * {@link BulkReturnRepresentation} via {@link BulkResponseShaper}
 * and routes that body through the output pipeline.
 * </p>
 *
 * {@snippet :
 * public class CompanyInputAdapter
 *     implements InputAdapterDeleteFiltered<CompanyFilterRequest, UUID, UUID, BulkResponseBody> {
 *
 *     @Override
 *     public InputPortDeleteFiltered<UUID> getInputPortDeleteFiltered() {
 *
 *         return service;
 *     }
 *
 *     @Override
 *     public Adaptable<CompanyFilterRequest, FilterRequest, BulkResponseBody> deleteFilteredInputAdapters() {
 *
 *         return Adaptable.from(CompanyFilterRequest::toFilterRequest);
 *     }
 *
 *     @Override
 *     public Adaptable<BulkResponseBody, BulkResponseBody, BulkResponseBody> deleteFilteredOutputAdapters() {
 *
 *         return Adaptable.identity();
 *     }
 * }
 * }
 *
 * @param  <F>         The typed filter-request record.
 * @param  <I>         The ID of type Comparable and Serializable.
 * @param  <I_ADAPTED> The adapted ID of type Comparable and
 *                     Serializable.
 * @param  <OUT>       The outbound response type carrying the
 *                     {@link BulkResponseBody}.
 * @author             Malcolm Rozé
 * @see                InputPortDeleteFiltered
 * @see                TypedFilterRequest
 * @see                BulkResponseShaper
 * @since              0.9.0
 */
public interface InputAdapterDeleteFiltered<F extends TypedFilterRequest,
    I extends Comparable<? super I> & Serializable, I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable,
    OUT> {

    /**
     * Returns the input port that applies the filtered delete.
     *
     * @return The input port; never {@code null}.
     */
    InputPortDeleteFiltered<I_ADAPTED> getInputPortDeleteFiltered();

    /**
     * Returns the input adapter pipeline that folds the typed
     * filter record into a framework {@link FilterRequest} before
     * the persistence chain runs.
     *
     * @return The input-side pipeline.
     */
    Adaptable<F, FilterRequest, OUT> deleteFilteredInputAdapters();

    /**
     * Returns the output adapter pipeline that maps the shaped
     * {@link BulkResponseBody} to the outbound response type.
     *
     * @return The output-side pipeline.
     */
    Adaptable<BulkResponseBody, OUT, OUT> deleteFilteredOutputAdapters();

    /**
     * Delegates to
     * {@link InputPortDeleteFiltered#deleteAllFiltered(FilterRequest, BulkLimits)}
     * and shapes the result into a {@link BulkResponseBody}.
     *
     * @param  filter         The structured predicate.
     * @param  limits         The resolved per-request safety caps.
     * @param  representation The requested response body shape.
     * @return                The shaped response body.
     */
    default BulkResponseBody deleteModelsFiltered(
        final FilterRequest filter, final BulkLimits limits, final BulkReturnRepresentation representation) {

        return BulkResponseShaper.shape(getInputPortDeleteFiltered().deleteAllFiltered(filter, limits), representation);
    }

    /**
     * Deletes every row matching the typed filter record by
     * routing through the input and output {@link Adaptable}
     * pipelines, shaping the outcome per {@code representation}.
     *
     * @param  filter         The typed filter record.
     * @param  limits         The resolved per-request safety caps.
     * @param  representation The requested response body shape.
     * @return                The outbound response carrying the
     *                        shaped body.
     */
    default
        OUT deleteAllFiltered(final F filter, final BulkLimits limits, final BulkReturnRepresentation representation) {

        return Adaptable.adaptProcess(filter, deleteFilteredInputAdapters(), deleteFilteredOutputAdapters(),
            request -> deleteModelsFiltered(request, limits, representation));
    }

    /**
     * Deletes every matched row without the output pipeline, returning
     * the shaped {@link BulkResponseBody} directly.
     *
     * <p>
     * The web layer converts the typed filter record to the structured
     * predicate and resolves the request preferences and effective
     * limits on the request thread, then runs this request-context-free
     * variant off the request thread: it deletes the rows and shapes the
     * result into the body that becomes the asynchronous job's result.
     * </p>
     *
     * @param  filter         The structured predicate.
     * @param  limits         The resolved per-request safety caps.
     * @param  representation The requested response body shape.
     * @return                The shaped response body.
     */
    default BulkResponseBody deleteModelsFilteredFrom(
        final FilterRequest filter, final BulkLimits limits, final BulkReturnRepresentation representation) {

        return deleteModelsFiltered(filter, limits, representation);
    }
}

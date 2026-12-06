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
import dev.daymor.ultimanexus.jvm.adapter.AsyncAdaptation;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResponseBody;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResponseShaper;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkReturnRepresentation;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.TypedFilterRequest;
import dev.daymor.ultimanexus.jvm.application.port.input.filter.InputPortUpdateFiltered;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Input adapter for the predicate-driven full-replacement bulk
 * update ({@code PUT ...?...filter...}).
 *
 * <p>
 * {@code InputAdapterUpdateFiltered} bridges an external interface
 * (typically a Spring MVC controller) to an
 * {@link InputPortUpdateFiltered} input port. The {@code F} type
 * parameter binds the per-entity typed filter-request record; its
 * {@link TypedFilterRequest#toFilterRequest()} method folds the
 * record into the framework-neutral {@link FilterRequest}. The
 * input {@link Adaptable} pipeline maps the inbound replacement
 * template — the partial state every matched row is overwritten
 * with — to the domain model; the adapter shapes the resulting
 * {@link dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult}
 * into a vendor-neutral {@link BulkResponseBody} per the requested
 * {@link BulkReturnRepresentation} via {@link BulkResponseShaper}
 * and routes that body through the output pipeline. The web layer
 * adds only the thin HTTP transport mapping on top.
 * </p>
 *
 * {@snippet :
 * public class CompanyInputAdapter
 *     implements InputAdapterUpdateFiltered<CompanyFilterRequest, UUID, UUID, CompanyDto, Company, BulkResponseBody> {
 *
 *     private final CompanyMapper mapper;
 *
 *     @Override
 *     public Adaptable<CompanyDto, Company, BulkResponseBody> updateFilteredInputAdapters() {
 *
 *         return Adaptable.from(mapper::toEntity);
 *     }
 * }
 * }
 *
 * @param  <F>         The typed filter-request record.
 * @param  <I>         The ID of type Comparable and Serializable.
 * @param  <I_ADAPTED> The adapted ID of type Comparable and
 *                     Serializable.
 * @param  <IN>        The inbound replacement-template type.
 * @param  <M>         The {@link Identifiable} model.
 * @param  <OUT>       The outbound response type carrying the
 *                     {@link BulkResponseBody}.
 * @author             Malcolm Rozé
 * @see                InputPortUpdateFiltered
 * @see                TypedFilterRequest
 * @see                BulkResponseShaper
 * @since              0.9.0
 */
public interface InputAdapterUpdateFiltered<F extends TypedFilterRequest,
    I extends Comparable<? super I> & Serializable, I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable, IN,
    M extends Identifiable<I_ADAPTED>, OUT> {

    /**
     * Returns the input port that applies the filtered update.
     *
     * @return The input port; never {@code null}.
     */
    InputPortUpdateFiltered<I_ADAPTED, M> getInputPortUpdateFiltered();

    /**
     * Returns the {@link Adaptable} chain that maps the inbound
     * replacement template to the domain model.
     *
     * @return The input pipeline; never {@code null}.
     */
    Adaptable<IN, M, OUT> updateFilteredInputAdapters();

    /**
     * Returns the {@link Adaptable} chain that maps the shaped
     * {@link BulkResponseBody} to the outbound response type.
     *
     * @return The output pipeline; never {@code null}.
     */
    Adaptable<BulkResponseBody, OUT, OUT> updateFilteredOutputAdapters();

    /**
     * Delegates to
     * {@link dev.daymor.ultimanexus.jvm.application.port.input.filter.InputPortUpdateFiltered#updateAllFiltered(Identifiable, dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest, dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits)}
     * and shapes the result into a {@link BulkResponseBody}.
     *
     * @param  template       The model-side replacement template.
     * @param  filter         The structured predicate.
     * @param  limits         The resolved per-request safety caps.
     * @param  representation The requested response body shape.
     * @return                The shaped response body.
     */
    default BulkResponseBody updateModelsFiltered(
        final M template, final FilterRequest filter, final BulkLimits limits,
        final BulkReturnRepresentation representation) {

        return BulkResponseShaper.shape(getInputPortUpdateFiltered().updateAllFiltered(template, filter, limits),
            representation);
    }

    /**
     * Overwrites every row matching the typed filter record with
     * the inbound replacement template by routing through the
     * input and output {@link Adaptable} pipelines, shaping the
     * outcome per {@code representation}.
     *
     * @param  filter         The typed filter record.
     * @param  template       The inbound replacement template.
     * @param  limits         The resolved per-request safety caps.
     * @param  representation The requested response body shape.
     * @return                The outbound response carrying the
     *                        shaped body.
     */
    default OUT updateAllFiltered(
        final F filter, final IN template, final BulkLimits limits, final BulkReturnRepresentation representation) {

        return Adaptable.adaptProcess(template, updateFilteredInputAdapters(), updateFilteredOutputAdapters(),
            model -> updateModelsFiltered(model, filter.toFilterRequest(), limits, representation));
    }

    /**
     * Overwrites every matched row with the inbound template without
     * the output pipeline, returning the shaped {@link BulkResponseBody}
     * directly.
     *
     * <p>
     * The web layer converts the typed filter record to the structured
     * predicate and resolves the request preferences and effective
     * limits on the request thread, then runs this request-context-free
     * variant off the request thread: it maps the template and shapes
     * the persisted result into the body that becomes the asynchronous
     * job's result. A stop in the input pipeline surfaces as the job's
     * failure.
     * </p>
     *
     * @param  template       The inbound replacement template.
     * @param  filter         The structured predicate.
     * @param  limits         The resolved per-request safety caps.
     * @param  representation The requested response body shape.
     * @return                The shaped response body.
     */
    default BulkResponseBody updateModelsFilteredFrom(
        final IN template, final FilterRequest filter, final BulkLimits limits,
        final BulkReturnRepresentation representation) {

        return updateFilteredInputAdapters().adapt(template)
            .fold(model -> updateModelsFiltered(model, filter, limits, representation), AsyncAdaptation::stopped);
    }
}

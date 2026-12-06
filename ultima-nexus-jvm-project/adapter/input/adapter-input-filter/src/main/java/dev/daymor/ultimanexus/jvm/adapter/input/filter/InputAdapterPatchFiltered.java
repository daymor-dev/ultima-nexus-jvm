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
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.port.input.filter.InputPortPatchFiltered;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Input adapter for the predicate-driven partial-update bulk
 * write ({@code PATCH ...?...filter...}).
 *
 * <p>
 * {@code InputAdapterPatchFiltered} bridges an external interface
 * (typically a Spring MVC controller) to an
 * {@link InputPortPatchFiltered} input port. The {@code F} type
 * parameter binds the per-entity typed filter-request record; the
 * {@link Adaptable} input pipeline folds it into a framework
 * {@link FilterRequest} via {@link TypedFilterRequest#toFilterRequest()}.
 * The parsed {@link Patch} document — the same partial-DTO /
 * RFC 7396 merge-patch / RFC 6902 JSON-patch carrier the per-row
 * patch surface uses — is applied to every matched row; the
 * adapter shapes the resulting
 * {@link dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult}
 * into a vendor-neutral {@link BulkResponseBody} per the requested
 * {@link BulkReturnRepresentation} via {@link BulkResponseShaper}
 * and routes that body through the output {@link Adaptable}
 * pipeline.
 * </p>
 *
 * {@snippet :
 * public class CompanyInputAdapter
 *     implements InputAdapterPatchFiltered<CompanyFilterRequest, UUID, UUID, Company, BulkResponseBody> {
 *
 *     @Override
 *     public InputPortPatchFiltered<UUID, Company> getInputPortPatchFiltered() {
 *
 *         return service;
 *     }
 *
 *     @Override
 *     public Adaptable<CompanyFilterRequest, FilterRequest, BulkResponseBody> patchFilteredInputAdapters() {
 *
 *         return Adaptable.from(CompanyFilterRequest::toFilterRequest);
 *     }
 *
 *     @Override
 *     public Adaptable<BulkResponseBody, BulkResponseBody, BulkResponseBody> patchFilteredOutputAdapters() {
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
 * @param  <M>         The {@link Identifiable} model.
 * @param  <OUT>       The outbound response type carrying the
 *                     {@link BulkResponseBody}.
 * @author             Malcolm Rozé
 * @see                InputPortPatchFiltered
 * @see                TypedFilterRequest
 * @see                Patch
 * @see                BulkResponseShaper
 * @since              0.9.0
 */
public interface InputAdapterPatchFiltered<F extends TypedFilterRequest, I extends Comparable<? super I> & Serializable,
    I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable, M extends Identifiable<I_ADAPTED>, OUT> {

    /**
     * Returns the input port that applies the filtered patch.
     *
     * @return The input port; never {@code null}.
     */
    InputPortPatchFiltered<I_ADAPTED, M> getInputPortPatchFiltered();

    /**
     * Returns the input adapter pipeline that folds the typed
     * filter record into a framework {@link FilterRequest} before
     * the persistence chain runs.
     *
     * @return The input-side pipeline.
     */
    Adaptable<F, FilterRequest, OUT> patchFilteredInputAdapters();

    /**
     * Returns the output adapter pipeline that maps the shaped
     * {@link BulkResponseBody} to the outbound response type.
     *
     * @return The output-side pipeline.
     */
    Adaptable<BulkResponseBody, OUT, OUT> patchFilteredOutputAdapters();

    /**
     * Delegates to
     * {@link InputPortPatchFiltered#patchAllFiltered(Patch, FilterRequest, BulkLimits)}
     * and shapes the result into a {@link BulkResponseBody}.
     *
     * @param  patch          The parsed patch document.
     * @param  filter         The structured predicate.
     * @param  limits         The resolved per-request safety caps.
     * @param  representation The requested response body shape.
     * @return                The shaped response body.
     */
    default BulkResponseBody patchModelsFiltered(
        final Patch patch, final FilterRequest filter, final BulkLimits limits,
        final BulkReturnRepresentation representation) {

        return BulkResponseShaper.shape(getInputPortPatchFiltered().patchAllFiltered(patch, filter, limits),
            representation);
    }

    /**
     * Applies the parsed patch document to every row matching the
     * typed filter record by routing through the input and output
     * {@link Adaptable} pipelines, shaping the outcome per
     * {@code representation}.
     *
     * @param  filter         The typed filter record.
     * @param  patch          The parsed patch document.
     * @param  limits         The resolved per-request safety caps.
     * @param  representation The requested response body shape.
     * @return                The outbound response carrying the
     *                        shaped body.
     */
    default OUT patchAllFiltered(
        final F filter, final Patch patch, final BulkLimits limits, final BulkReturnRepresentation representation) {

        return Adaptable.adaptProcess(filter, patchFilteredInputAdapters(), patchFilteredOutputAdapters(),
            request -> patchModelsFiltered(patch, request, limits, representation));
    }

    /**
     * Applies the parsed patch to every matched row without the output
     * pipeline, returning the shaped {@link BulkResponseBody} directly.
     *
     * <p>
     * The web layer parses the patch, converts the typed filter record
     * to the structured predicate, and resolves the request preferences
     * and effective limits on the request thread, then runs this
     * request-context-free variant off the request thread: it applies
     * the patch and shapes the persisted result into the body that
     * becomes the asynchronous job's result.
     * </p>
     *
     * @param  patch          The parsed patch document.
     * @param  filter         The structured predicate.
     * @param  limits         The resolved per-request safety caps.
     * @param  representation The requested response body shape.
     * @return                The shaped response body.
     */
    default BulkResponseBody patchModelsFilteredFrom(
        final Patch patch, final FilterRequest filter, final BulkLimits limits,
        final BulkReturnRepresentation representation) {

        return patchModelsFiltered(patch, filter, limits, representation);
    }
}

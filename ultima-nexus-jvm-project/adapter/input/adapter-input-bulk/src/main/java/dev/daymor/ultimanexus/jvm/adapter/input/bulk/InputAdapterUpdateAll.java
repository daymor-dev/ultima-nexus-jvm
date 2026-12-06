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

package dev.daymor.ultimanexus.jvm.adapter.input.bulk;

import java.io.Serializable;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.adapter.AsyncAdaptation;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResponseBody;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResponseShaper;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkReturnRepresentation;
import dev.daymor.ultimanexus.jvm.application.port.input.bulk.InputPortUpdateAll;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Input adapter for the body-driven bulk full-replacement-update
 * use case ({@code PUT .../bulk}).
 *
 * <p>
 * {@code InputAdapterUpdateAll} bridges an external interface
 * (typically a Spring MVC controller) to the
 * {@link InputPortUpdateAll} input port. The input pipeline maps
 * the parsed {@code BulkRequest<IN>} of inbound DTOs — each
 * identifying the row it replaces — to a {@code BulkRequest<M>}
 * of domain models (preserving the client ids, strategy override,
 * and strict-handling flag); the adapter then calls
 * {@link InputPortUpdateAll#updateAll(BulkRequest, BulkLimits)}
 * with the resolved {@link BulkLimits}, shapes the resulting
 * {@link BulkResult} into a vendor-neutral {@link BulkResponseBody}
 * per the requested {@link BulkReturnRepresentation} via
 * {@link BulkResponseShaper}, and routes that body through the
 * output pipeline. The web layer adds only the thin HTTP transport
 * mapping on top.
 * </p>
 *
 * {@snippet :
 * public class CompanyBulkInputAdapter
 *     implements InputAdapterUpdateAll<UUID, UUID, CompanyDto, Company, BulkResponseBody> {
 *
 *     private final CompanyMapper mapper;
 *
 *     @Override
 *     public Adaptable<BulkRequest<CompanyDto>, BulkRequest<Company>, BulkResponseBody> updateAllInputAdapters() {
 *
 *         return Adaptable.from(in -> in.map(mapper::toEntity));
 *     }
 * }
 * }
 *
 * @param  <I>         The ID of type Comparable and Serializable.
 * @param  <I_ADAPTED> The adapted ID of type Comparable and
 *                     Serializable.
 * @param  <IN>        The inbound item type.
 * @param  <M>         The {@link Identifiable} model.
 * @param  <OUT>       The outbound response type carrying the
 *                     {@link BulkResponseBody}.
 * @author             Malcolm Rozé
 * @see                InputPortUpdateAll
 * @see                BulkResponseShaper
 * @since              0.9.0
 */
public interface InputAdapterUpdateAll<I extends Comparable<? super I> & Serializable,
    I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable, IN, M extends Identifiable<I_ADAPTED>, OUT> {

    /**
     * Returns the input port that runs the transactional
     * bulk-update pipeline.
     *
     * @return The input port; never {@code null}.
     */
    InputPortUpdateAll<I_ADAPTED, M> getInputPortUpdateAll();

    /**
     * Returns the {@link Adaptable} chain that maps the parsed
     * inbound {@code BulkRequest<IN>} to a model-side
     * {@code BulkRequest<M>}.
     *
     * @return The input pipeline; never {@code null}.
     */
    Adaptable<BulkRequest<IN>, BulkRequest<M>, OUT> updateAllInputAdapters();

    /**
     * Returns the {@link Adaptable} chain that maps the shaped
     * {@link BulkResponseBody} to the outbound response type.
     *
     * @return The output pipeline; never {@code null}.
     */
    Adaptable<BulkResponseBody, OUT, OUT> updateAllOutputAdapters();

    /**
     * Delegates to
     * {@link InputPortUpdateAll#updateAll(BulkRequest, BulkLimits)}
     * and shapes the result into a {@link BulkResponseBody}.
     *
     * @param  request        The model-side bulk-update request.
     * @param  limits         The resolved per-request safety caps.
     * @param  representation The requested response body shape.
     * @return                The shaped response body.
     */
    default BulkResponseBody updateAllModels(
        final BulkRequest<M> request, final BulkLimits limits, final BulkReturnRepresentation representation) {

        return BulkResponseShaper.shape(getInputPortUpdateAll().updateAll(request, limits), representation);
    }

    /**
     * Replaces every row matched by the parsed bulk-update
     * request by routing through the input and output
     * {@link Adaptable} pipelines, shaping the outcome per
     * {@code representation}.
     *
     * @param  request        The parsed bulk-update request whose
     *                        items are inbound DTOs.
     * @param  limits         The resolved per-request safety caps.
     * @param  representation The requested response body shape.
     * @return                The outbound response carrying the
     *                        shaped body.
     */
    default OUT updateAll(
        final BulkRequest<IN> request, final BulkLimits limits, final BulkReturnRepresentation representation) {

        return Adaptable.adaptProcess(request, updateAllInputAdapters(), updateAllOutputAdapters(),
            modelRequest -> updateAllModels(modelRequest, limits, representation));
    }

    /**
     * Replaces every matched row without the output pipeline,
     * returning the shaped {@link BulkResponseBody} directly.
     *
     * <p>
     * The web layer resolves the request preferences and effective
     * limits on the request thread, then runs this request-context-free
     * variant off the request thread: it maps the inbound DTOs and
     * shapes the persisted result into the body that becomes the
     * asynchronous job's result. A stop in the input pipeline surfaces
     * as the job's failure.
     * </p>
     *
     * @param  request        The parsed bulk-update request whose items
     *                        are inbound DTOs.
     * @param  limits         The resolved per-request safety caps.
     * @param  representation The requested response body shape.
     * @return                The shaped response body.
     */
    default BulkResponseBody updateAllModelsFrom(
        final BulkRequest<IN> request, final BulkLimits limits, final BulkReturnRepresentation representation) {

        return updateAllInputAdapters().adapt(request)
            .fold(modelRequest -> updateAllModels(modelRequest, limits, representation), AsyncAdaptation::stopped);
    }
}

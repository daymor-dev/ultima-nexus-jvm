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
import java.util.List;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.adapter.AsyncAdaptation;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResponseBody;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResponseShaper;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkReturnRepresentation;
import dev.daymor.ultimanexus.jvm.application.port.input.bulk.InputPortDeleteAllById;

/**
 * Input adapter for the body-driven bulk delete-by-IDs use case
 * ({@code DELETE .../bulk} with body {@code {"ids": [...]}}).
 *
 * <p>
 * {@code InputAdapterDeleteAllById} bridges an external interface
 * (typically a Spring MVC controller) to the
 * {@link InputPortDeleteAllById} input port. The input pipeline
 * adapts the inbound {@code List&lt;I&gt;} of identifiers into the
 * port-facing {@code List&lt;I_ADAPTED&gt;}; the output pipeline
 * translates the resulting {@link dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult} envelope into the
 * outbound wire shape. The default input pipeline is the identity
 * because Spring's binding already produces the adapted form;
 * implementations override when extra adaptation is required.
 * </p>
 *
 * {@snippet :
 * public class CompanyBulkDeleteInputAdapter implements InputAdapterDeleteAllById<UUID, UUID, BulkResponseBody> {
 *
 *     private final CompanyService service;
 *
 *     @Override
 *     public InputPortDeleteAllById<UUID> getInputPortDeleteAllById() {
 *
 *         return service;
 *     }
 * }
 * }
 *
 * @param  <I>         The ID of type Comparable and Serializable.
 * @param  <I_ADAPTED> The adapted ID of type Comparable and
 *                     Serializable.
 * @param  <OUT>       The outbound response type carrying the
 *                     {@link BulkResponseBody}.
 * @author             Malcolm Rozé
 * @see                InputPortDeleteAllById
 * @see                BulkResponseShaper
 * @since              0.9.0
 */
public interface InputAdapterDeleteAllById<I extends Comparable<? super I> & Serializable,
    I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable, OUT> {

    /**
     * Returns the input port that runs the transactional
     * bulk-delete pipeline.
     *
     * @return The input port; never {@code null}.
     */
    InputPortDeleteAllById<I_ADAPTED> getInputPortDeleteAllById();

    /**
     * Returns the {@link Adaptable} chain that maps the inbound
     * {@code List&lt;I&gt;} of identifiers into the port-facing
     * {@code List&lt;I_ADAPTED&gt;}. The default is the identity since
     * Spring's binding typically produces the adapted form
     * directly.
     *
     * @return The input pipeline; never {@code null}.
     */
    default Adaptable<List<I_ADAPTED>, List<I_ADAPTED>, OUT> deleteAllByIdInputAdapters() {

        return Adaptable.identity();
    }

    /**
     * Returns the {@link Adaptable} chain that maps the shaped
     * {@link BulkResponseBody} to the outbound response type.
     *
     * @return The output pipeline; never {@code null}.
     */
    Adaptable<BulkResponseBody, OUT, OUT> deleteAllByIdOutputAdapters();

    /**
     * Delegates to
     * {@link InputPortDeleteAllById#deleteAllById(List, BulkLimits)}
     * and shapes the result into a {@link BulkResponseBody}.
     *
     * @param  ids            The adapted identifiers of the rows to
     *                        delete.
     * @param  limits         The resolved per-request safety caps.
     * @param  representation The requested response body shape.
     * @return                The shaped response body.
     */
    default BulkResponseBody deleteAllByIdModels(
        final List<I_ADAPTED> ids, final BulkLimits limits, final BulkReturnRepresentation representation) {

        return BulkResponseShaper.shape(getInputPortDeleteAllById().deleteAllById(ids, limits), representation);
    }

    /**
     * Deletes every row identified by an entry in {@code ids} by
     * routing through the input and output {@link Adaptable}
     * pipelines, shaping the outcome per {@code representation}.
     *
     * @param  ids            The adapted identifiers of the rows to
     *                        delete.
     * @param  limits         The resolved per-request safety caps.
     * @param  representation The requested response body shape.
     * @return                The outbound response carrying the
     *                        shaped body.
     */
    default OUT deleteAllById(
        final List<I_ADAPTED> ids, final BulkLimits limits, final BulkReturnRepresentation representation) {

        return Adaptable.adaptProcess(ids, deleteAllByIdInputAdapters(), deleteAllByIdOutputAdapters(),
            adapted -> deleteAllByIdModels(adapted, limits, representation));
    }

    /**
     * Deletes every row identified by an entry in {@code ids} without
     * the output pipeline, returning the shaped {@link BulkResponseBody}
     * directly.
     *
     * <p>
     * The web layer resolves the request preferences and effective
     * limits on the request thread, then runs this request-context-free
     * variant off the request thread: it deletes the rows and shapes the
     * result into the body that becomes the asynchronous job's result. A
     * stop in the input pipeline surfaces as the job's failure.
     * </p>
     *
     * @param  ids            The adapted identifiers of the rows to
     *                        delete.
     * @param  limits         The resolved per-request safety caps.
     * @param  representation The requested response body shape.
     * @return                The shaped response body.
     */
    default BulkResponseBody deleteAllByIdModelsFrom(
        final List<I_ADAPTED> ids, final BulkLimits limits, final BulkReturnRepresentation representation) {

        return deleteAllByIdInputAdapters().adapt(ids)
            .fold(adapted -> deleteAllByIdModels(adapted, limits, representation), AsyncAdaptation::stopped);
    }
}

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
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResponseBody;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResponseShaper;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkReturnRepresentation;
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchApplier;
import dev.daymor.ultimanexus.jvm.application.port.input.bulk.InputPortPatchAll;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Input adapter for the body-driven bulk partial-update use case
 * ({@code PATCH .../bulk}).
 *
 * <p>
 * {@code InputAdapterPatchAll} bridges an external interface
 * (typically a Spring MVC controller) to the
 * {@link InputPortPatchAll} input port. Unlike the create /
 * replace bulk adapters there is no per-item DTO-to-model
 * translation — the items are already-parsed {@link Patch}
 * documents and the carrier type is shared between the wire and
 * domain sides — so the input pipeline is an identity by default;
 * the adapter routes the carrier through the output pipeline
 * which translates the resulting {@link BulkResult} envelope into
 * the outbound wire shape. The {@code targetIds} list is
 * parallel-indexed with {@code request.items()} the same way
 * {@link BulkRequest}'s own {@code clientIds} is. The per-entity
 * {@link PatchApplier} that merges each document into its loaded
 * target is supplied by {@link #getPatchApplier()}.
 * </p>
 *
 * {@snippet :
 * public class CompanyBulkPatchInputAdapter implements InputAdapterPatchAll<UUID, UUID, Company, BulkResponseBody> {
 *
 *     private final CompanyPatchApplier applier;
 *
 *     @Override
 *     public PatchApplier<Company> getPatchApplier() {
 *
 *         return applier;
 *     }
 * }
 * }
 *
 * @param  <I>         The ID of type Comparable and Serializable.
 * @param  <I_ADAPTED> The adapted ID of type Comparable and
 *                     Serializable.
 * @param  <M>         The {@link Identifiable} model.
 * @param  <OUT>       The outbound response type carrying the
 *                     {@link BulkResponseBody}.
 * @author             Malcolm Rozé
 * @see                InputPortPatchAll
 * @see                Patch
 * @see                PatchApplier
 * @see                BulkResponseShaper
 * @since              0.9.0
 */
public interface InputAdapterPatchAll<I extends Comparable<? super I> & Serializable,
    I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable, M extends Identifiable<I_ADAPTED>, OUT> {

    /**
     * Returns the input port that runs the transactional
     * bulk-patch pipeline.
     *
     * @return The input port; never {@code null}.
     */
    InputPortPatchAll<I_ADAPTED, M> getInputPortPatchAll();

    /**
     * Returns the per-entity {@link PatchApplier} that merges each
     * patch document into its loaded target.
     *
     * @return The applier; never {@code null}.
     */
    PatchApplier<M> getPatchApplier();

    /**
     * Returns the {@link Adaptable} chain that adapts the parsed
     * inbound {@code BulkRequest<Patch>} before dispatch. The
     * default is the identity since the {@link Patch} carrier is
     * shared between the wire and domain sides; implementations
     * may override to attach instrumentation.
     *
     * @return The input pipeline; never {@code null}.
     */
    default Adaptable<BulkRequest<Patch>, BulkRequest<Patch>, OUT> patchAllInputAdapters() {

        return Adaptable.identity();
    }

    /**
     * Returns the {@link Adaptable} chain that maps the shaped
     * {@link BulkResponseBody} to the outbound response type.
     *
     * @return The output pipeline; never {@code null}.
     */
    Adaptable<BulkResponseBody, OUT, OUT> patchAllOutputAdapters();

    /**
     * Delegates to
     * {@link InputPortPatchAll#patchAll(BulkRequest, List, BulkLimits)}
     * and shapes the result into a {@link BulkResponseBody}.
     *
     * @param  request        The bulk-patch request whose items are
     *                        the parsed patch documents.
     * @param  targetIds      The identifiers of the rows each
     *                        document targets, parallel-indexed with
     *                        {@code request.items()}.
     * @param  limits         The resolved per-request safety caps.
     * @param  representation The requested response body shape.
     * @return                The shaped response body.
     */
    default BulkResponseBody patchAllModels(
        final BulkRequest<Patch> request, final List<I_ADAPTED> targetIds, final BulkLimits limits,
        final BulkReturnRepresentation representation) {

        return BulkResponseShaper.shape(getInputPortPatchAll().patchAll(request, targetIds, limits), representation);
    }

    /**
     * Applies each patch document in the parsed request to its
     * parallel-indexed target row by routing through the input
     * and output {@link Adaptable} pipelines, shaping the outcome
     * per {@code representation}.
     *
     * @param  request        The bulk-patch request whose items are
     *                        the parsed patch documents.
     * @param  targetIds      The identifiers of the rows each
     *                        document targets, parallel-indexed with
     *                        {@code request.items()}.
     * @param  limits         The resolved per-request safety caps.
     * @param  representation The requested response body shape.
     * @return                The outbound response carrying the
     *                        shaped body.
     */
    default OUT patchAll(
        final BulkRequest<Patch> request, final List<I_ADAPTED> targetIds, final BulkLimits limits,
        final BulkReturnRepresentation representation) {

        return Adaptable.adaptProcess(request, patchAllInputAdapters(), patchAllOutputAdapters(),
            adapted -> patchAllModels(adapted, targetIds, limits, representation));
    }

    /**
     * Applies each patch document to its parallel-indexed target row
     * without the output pipeline, returning the shaped
     * {@link BulkResponseBody} directly.
     *
     * <p>
     * The web layer parses the patch documents and resolves the
     * request preferences and effective limits on the request thread,
     * then runs this request-context-free variant off the request
     * thread: it applies each patch and shapes the persisted result
     * into the body that becomes the asynchronous job's result. A stop
     * in the input pipeline surfaces as the job's failure.
     * </p>
     *
     * @param  request        The bulk-patch request whose items are the
     *                        parsed patch documents.
     * @param  targetIds      The identifiers of the rows each document
     *                        targets, parallel-indexed with
     *                        {@code request.items()}.
     * @param  limits         The resolved per-request safety caps.
     * @param  representation The requested response body shape.
     * @return                The shaped response body.
     */
    default BulkResponseBody patchAllModelsFrom(
        final BulkRequest<Patch> request, final List<I_ADAPTED> targetIds, final BulkLimits limits,
        final BulkReturnRepresentation representation) {

        return patchAllInputAdapters().adapt(request)
            .fold(adapted -> patchAllModels(adapted, targetIds, limits, representation), AsyncAdaptation::stopped);
    }
}

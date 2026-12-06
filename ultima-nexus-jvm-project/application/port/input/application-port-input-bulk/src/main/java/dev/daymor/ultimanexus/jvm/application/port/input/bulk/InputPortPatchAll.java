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

package dev.daymor.ultimanexus.jvm.application.port.input.bulk;

import java.io.Serializable;
import java.util.List;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Input port for the body-driven bulk partial-update use case.
 *
 * <p>
 * A web adapter parses the {@code PATCH .../bulk} body into a
 * {@link BulkRequest} of {@link Patch} documents (RFC 6902 JSON
 * Patch, RFC 7396 JSON Merge Patch, or the partial-DTO form,
 * selected by the request {@code Content-Type}) and the
 * parallel-indexed list of the rows each document targets, then
 * calls {@link #patchAll(BulkRequest, List, BulkLimits)}. The
 * {@code targetIds} list mirrors {@code request.items()} by index
 * — element {@code i} of {@code targetIds} is the row that
 * element {@code i} of {@code request.items()} patches — the
 * same parallel-indexing convention {@link BulkRequest}'s own
 * {@code clientIds} uses. The implementation (an infrastructure
 * service) runs the three-phase pipeline: validate against
 * {@code limits}, open the transaction boundary for the
 * effective {@code BulkStrategy}, then for each pair load the
 * target, apply the document via the entity's {@code PatchApplier},
 * and persist — batched through {@code OutputPortPatchAll} for
 * {@code ALL_OR_NOTHING}, per item through
 * {@code InputPortApplyPatchById} for the partial-success
 * strategies. A target that does not exist is reported as failed
 * in the returned {@link BulkResult}.
 * </p>
 *
 * {@snippet :
 * @Service
 * public class CompanyService implements InputPortPatchAll<UUID, Company> {
 *     // The infrastructure ServicePatchAll mixin supplies the
 *     // transactional patchAll implementation.
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface InputPortPatchAll<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> {

    /**
     * Applies each patch document to its parallel-indexed target
     * row, honouring the effective transaction strategy and the
     * safety caps in {@code limits}.
     *
     * @param  request   the parsed bulk-patch request whose
     *                   {@code items()} are the patch documents;
     *                   never {@code null}.
     * @param  targetIds the identifiers of the rows each patch
     *                   document targets, parallel-indexed with
     *                   {@code request.items()}; never
     *                   {@code null} and the same size as
     *                   {@code request.items()}.
     * @param  limits    the resolved per-request safety caps;
     *                   never {@code null}.
     * @return           the outcome envelope, one entry per
     *                   input item; never {@code null}.
     */
    BulkResult<M> patchAll(BulkRequest<Patch> request, List<I> targetIds, BulkLimits limits);
}

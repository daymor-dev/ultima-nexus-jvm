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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.service.bulk;

import java.io.Serializable;
import java.util.List;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchDispatcher;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.exception.RowOwnershipViolationException;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable.ServicePatchByIdOwned;

/**
 * Bulk-patches rows on an entity declaring row ownership, refusing the whole
 * request when any document targets a row the caller may not change or would
 * store it under an owner the caller may not write.
 *
 * <p>
 * Each document is decided as a single patch is — see
 * {@link ServicePatchByIdOwned}: the targeted row must be one the caller may
 * change, else {@link NotFoundException} ({@code 404}), and the patched row is
 * claimed, so a document moving it to an owner the caller may not write is
 * refused with {@link RowOwnershipViolationException} ({@code 403}). Every document
 * is decided, in one read-only transaction, before the first row is written; each
 * item is then decided again as it is stored, so a row whose owner changed in
 * between is still refused.
 * </p>
 *
 * {@snippet :
 *
 * BulkResult<Note> result = noteService.patchAll(BulkRequest.of(List.of(patch)), List.of(noteId), limits);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ServicePatchAll
 * @see        ServiceOwnedBulkWrites
 * @since      0.9.0
 */
public interface ServicePatchAllOwned<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends ServicePatchAll<I, M>, ServiceOwnedBulkWrites<I, M> {

    /**
     * Loads the targeted row within the caller's writable scope, applies the
     * document and claims the result.
     *
     * @param  id                             the targeted row's identifier.
     * @param  patch                          the patch document for that row.
     * @return                                the merged model to store.
     * @throws NotFoundException              when the caller may not change that
     *                                        row.
     * @throws RowOwnershipViolationException when the patched row carries an owner
     *                                        the caller may not write.
     */
    @Override
    default M patchedTarget(final I id, final Patch patch) {

        return claimed(PatchDispatcher.dispatch(patch, writableTarget(id), getPatchApplier()));
    }

    /**
     * Decides every document before any row is written, then patches the rows.
     *
     * @param  request   the patch documents.
     * @param  targetIds the identifiers of the targeted rows, parallel to the
     *                   documents.
     * @param  limits    the resolved per-request caps.
     * @return           the per-item outcomes.
     */
    @Override
    default BulkResult<M> patchAll(final BulkRequest<Patch> request, final List<I> targetIds, final BulkLimits limits) {

        BulkRequestPreconditions.requireWithinItemCap(request.items().size(), limits);
        BulkRequestPreconditions.requireParallelTargets(request.items().size(), targetIds.size());
        getBulkTransactionExecutor().verify(() -> {

            for (int index = 0; index < targetIds.size(); index++) {

                patchedTarget(targetIds.get(index), request.items().get(index));
            }
        });
        return ServicePatchAll.super.patchAll(request, targetIds, limits);
    }
}

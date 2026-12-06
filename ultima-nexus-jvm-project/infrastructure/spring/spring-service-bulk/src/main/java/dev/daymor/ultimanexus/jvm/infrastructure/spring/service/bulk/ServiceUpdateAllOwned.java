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

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.exception.RowOwnershipViolationException;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable.ServiceUpdateByIdOwned;

/**
 * Bulk-replaces rows on an entity declaring row ownership, refusing the whole
 * request when any item addresses a row the caller may not change.
 *
 * <p>
 * Each replacement is decided as a single replacement is — see
 * {@link ServiceUpdateByIdOwned}: its owner is claimed, and an owner the caller
 * may not write is refused with {@link RowOwnershipViolationException}
 * ({@code 403}). Every addressed row must then be one the caller may change; a
 * row outside that scope — another subject's, or a shared row the caller may only
 * read — is refused with {@link NotFoundException} ({@code 404}), indistinguishable
 * from an identifier that names no row. Both decisions are taken for every item
 * before the first write, so the request applies entirely or not at all as far as
 * ownership is concerned; the transaction strategy still governs every other
 * per-item failure.
 * </p>
 *
 * {@snippet :
 *
 * BulkResult<Note> result = noteService.updateAll(BulkRequest.of(List.of(first, second)), limits);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ServiceUpdateAll
 * @see        ServiceOwnedBulkWrites
 * @since      0.9.0
 */
public interface ServiceUpdateAllOwned<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends ServiceUpdateAll<I, M>, ServiceOwnedBulkWrites<I, M> {

    /**
     * Claims every item, refuses the request when any item may not be stored as
     * the caller asked or addresses a row the caller may not change, then
     * replaces the rows.
     *
     * @param  request the replacements as the request supplied them.
     * @param  limits  the resolved per-request caps.
     * @return         the per-item outcomes.
     */
    @Override
    default BulkResult<M> updateAll(final BulkRequest<M> request, final BulkLimits limits) {

        BulkRequestPreconditions.requireWithinItemCap(request.items().size(), limits);
        final BulkRequest<M> claimed = request.map(this::claimed);

        getBulkTransactionExecutor().verify(() -> claimed.items().forEach(this::requireAddressedWritable));
        return ServiceUpdateAll.super.updateAll(claimed, limits);
    }

    /**
     * Refuses a replacement addressing a row the caller may not change. An item
     * carrying no identifier is left to the per-item pipeline, which reports it
     * as the client error it is.
     *
     * @param  model             the claimed replacement.
     * @throws NotFoundException when the item addresses a row the caller may not
     *                           change.
     */
    private void requireAddressedWritable(final M model) {

        final I id = model.getId();

        if (id != null) {

            requireWritable(id);
        }
    }
}

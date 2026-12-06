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
import dev.daymor.ultimanexus.jvm.application.exception.RowOwnershipViolationException;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable.ServiceSaveOwned;

/**
 * Bulk-creates rows on an entity declaring row ownership, deciding the owner of
 * every item before any of them is stored.
 *
 * <p>
 * Each item is claimed exactly as a single create claims its row — see
 * {@link ServiceSaveOwned}: an item naming no owner is stamped with the caller's
 * own, unless the caller may write shared rows, and an item naming an owner the
 * caller may not write is refused with {@link RowOwnershipViolationException}
 * ({@code 403}). Every item is claimed, and every identifier-carrying item checked
 * against the rows the caller may change, before the first one is written, so a
 * request carrying one refused item stores nothing at all, whatever its
 * transaction strategy.
 * </p>
 *
 * {@snippet :
 *
 * BulkResult<Note> result = noteService.saveAll(BulkRequest.of(List.of(first, second)), limits);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ServiceSaveAll
 * @see        ServiceOwnedBulkWrites
 * @since      0.9.0
 */
public interface ServiceSaveAllOwned<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends ServiceSaveAll<I, M>, ServiceOwnedBulkWrites<I, M> {

    /**
     * Claims every item, refuses the request when any item may not be stored as
     * the caller asked, then creates the claimed items.
     *
     * @param  request the items as the request supplied them.
     * @param  limits  the resolved per-request caps.
     * @return         the per-item outcomes.
     */
    @Override
    default BulkResult<M> saveAll(final BulkRequest<M> request, final BulkLimits limits) {

        BulkRequestPreconditions.requireWithinItemCap(request.items().size(), limits);
        final BulkRequest<M> claimed = request.map(this::claimed);

        getBulkTransactionExecutor().verify(() -> claimed.items().forEach(this::requireWritableWhenPresent));
        return ServiceSaveAll.super.saveAll(claimed, limits);
    }
}

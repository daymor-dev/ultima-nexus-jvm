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
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Bulk-deletes rows on an entity declaring row ownership, refusing the whole
 * request when any identifier names a row the caller may not change.
 *
 * <p>
 * A single delete of a row outside the caller's writable scope answers
 * {@code 404}, exactly as for an identifier that names no row, so a caller cannot
 * learn which of another subject's rows exist. The bulk delete keeps that
 * invariant, and therefore cannot keep the idempotent "skip an unknown
 * identifier" reading an unowned entity's bulk delete has: were an absent
 * identifier skipped and a foreign one refused, the difference would disclose the
 * foreign row. Every identifier must name a row the caller may change, checked
 * before the first delete; otherwise the request fails with
 * {@link NotFoundException} and removes nothing.
 * </p>
 *
 * {@snippet :
 *
 * BulkResult<UUID> result = noteService.deleteAllById(List.of(first, second), limits);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ServiceDeleteAllById
 * @see        ServiceOwnedBulkWrites
 * @since      0.9.0
 */
public interface ServiceDeleteAllByIdOwned<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends ServiceDeleteAllById<I, M>, ServiceOwnedBulkWrites<I, M> {

    /**
     * Refuses the request when any identifier names a row the caller may not
     * change, then deletes the rows.
     *
     * @param  ids    the identifiers of the rows to delete.
     * @param  limits the resolved per-request caps.
     * @return        the per-item outcomes.
     */
    @Override
    default BulkResult<I> deleteAllById(final List<I> ids, final BulkLimits limits) {

        BulkRequestPreconditions.requireWithinItemCap(ids.size(), limits);
        getBulkTransactionExecutor().verify(() -> ids.forEach(this::requireWritable));
        return ServiceDeleteAllById.super.deleteAllById(ids, limits);
    }
}

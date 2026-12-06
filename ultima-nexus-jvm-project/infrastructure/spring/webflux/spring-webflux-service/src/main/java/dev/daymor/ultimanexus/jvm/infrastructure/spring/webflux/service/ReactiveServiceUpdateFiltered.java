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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.service;

import java.io.Serializable;
import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortFindAllFiltered;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortUpdateById;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortUpdateFiltered;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive Spring service interface for the predicate-driven bulk replace ({@code UPDATE_FILTERED}): the
 * matching rows are read through the filtered find and each is replaced through the entity's own
 * {@code updateById}, in one transaction (see {@link ReactiveFilteredWrites}).
 *
 * <p>
 * The generated service supplies the two entity-specific rebuilds: {@link #rebuildWithIdentity} gives the
 * template the row's identity (id, version, state, inverse collections) and {@link #mergeKeepingMissing} is the
 * {@code Prefer: missing=default} variant that keeps the row's value wherever the template left an attribute
 * {@code null}.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<BulkResult<Item>> result = service.updateAllFiltered(template, filter, limits);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ReactiveFilteredWrites
 * @since      0.9.0
 */
public interface ReactiveServiceUpdateFiltered<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>>
    extends ReactiveInputPortUpdateFiltered<I, M>, ReactiveInputPortFindAllFiltered<I, M>,
    ReactiveInputPortUpdateById<I, M>, ReactiveServiceTransactional {

    /**
     * Gives the template the identity of the row it replaces.
     *
     * @param  template the replacement the client sent.
     * @param  row      the row being replaced.
     * @return          the replacement carrying the row's id, version and state.
     */
    M rebuildWithIdentity(M template, M row);

    /**
     * Gives the template the identity of the row it replaces and keeps the row's value for every attribute the
     * template leaves {@code null}.
     *
     * @param  template the partial replacement the client sent.
     * @param  row      the row being replaced.
     * @return          the merged replacement.
     */
    M mergeKeepingMissing(M template, M row);

    @Override
    default Flow.Publisher<BulkResult<M>> updateAllFiltered(
        final M template, final FilterRequest filter, final BulkLimits limits) {

        return updateAllFiltered(OwnershipScope.closed(), template, filter, limits);
    }

    @Override
    default Flow.Publisher<BulkResult<M>> updateAllFiltered(
        final OwnershipScope scope, final M template, final FilterRequest filter, final BulkLimits limits) {

        final boolean keepMissing = limits.filteredWriteBounds().missingAsDefault();
        return ReactiveFilteredWrites.<I, M, M>run(query -> findAll(scope.writable(), filter, query), row -> {

            final M replacement;

            if (keepMissing) {

                replacement = mergeKeepingMissing(template, row);
            } else {

                replacement = rebuildWithIdentity(template, row);
            }
            return updateById(scope, row.getId(), replacement);
        }, limits, getWriteTransaction());
    }
}

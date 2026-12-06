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
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortDeleteById;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortDeleteFiltered;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortFindAllFiltered;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive Spring service interface for the predicate-driven bulk delete ({@code DELETE_FILTERED},
 * {@code DELETE_ALL}): the matching rows are read through the filtered find and each is removed through the
 * entity's own {@code deleteById}, in one transaction (see {@link ReactiveFilteredWrites}).
 *
 * {@snippet :
 *
 * @Service
 * public class ItemService implements ReactiveServiceDeleteFiltered<UUID, Item> {
 *
 *     // the filtered find, the single-row delete and the write transaction
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ReactiveFilteredWrites
 * @since      0.9.0
 */
public interface ReactiveServiceDeleteFiltered<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>>
    extends ReactiveInputPortDeleteFiltered<I>, ReactiveInputPortFindAllFiltered<I, M>, ReactiveInputPortDeleteById<I>,
    ReactiveServiceTransactional {

    @Override
    default Flow.Publisher<BulkResult<I>> deleteAllFiltered(final FilterRequest filter, final BulkLimits limits) {

        return deleteAllFiltered(OwnershipScope.closed(), filter, limits);
    }

    @Override
    default Flow.Publisher<BulkResult<I>> deleteAllFiltered(
        final OwnershipScope scope, final FilterRequest filter, final BulkLimits limits) {

        return ReactiveFilteredWrites.<I, M, I>run(query -> findAll(scope.writable(), filter, query),
            row -> deleteById(scope, row.getId()), limits, getWriteTransaction());
    }
}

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
import java.util.List;
import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortDeleteAllById;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortDeleteById;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortExistsById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Service-layer mixin for the reactive body-driven bulk-delete use case.
 *
 * <p>
 * Every identifier whose row is there goes through the service's own single-row {@code deleteById}, so the write
 * guards and the cascade of a single delete apply to each row; an identifier whose row is not there is
 * reported {@code SKIPPED}, as on the blocking stack. A delete request carries no strategy override, so the
 * entity's default strategy decides the transaction boundary.
 * </p>
 *
 * {@snippet :
 *
 * @Service
 * public class CompanyService
 *     implements ReactiveServiceDeleteById<UUID, Company>, ReactiveServiceDeleteAllById<UUID, Company> {
 *
 *     // the ports and the write transaction come with the delete mixin
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ReactiveBulkWrites
 * @since      0.9.0
 */
public interface ReactiveServiceDeleteAllById<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends ReactiveInputPortDeleteAllById<I>, ReactiveInputPortDeleteById<I>, ReactiveInputPortExistsById<I>,
    ReactiveServiceBulk, ReactiveServiceTransactional {

    @Override
    default Flow.Publisher<BulkResult<I>> deleteAllById(final List<I> ids, final BulkLimits limits) {

        return ReactiveBulkWrites.deleteAll(ids, limits, defaultBulkStrategy(), this::existsById, this::deleteById,
            getWriteTransaction());
    }
}

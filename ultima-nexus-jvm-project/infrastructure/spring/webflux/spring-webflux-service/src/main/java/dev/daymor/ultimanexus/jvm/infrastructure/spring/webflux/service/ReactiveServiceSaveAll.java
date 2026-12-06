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

import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortSave;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortSaveAll;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Service-layer mixin for the reactive body-driven bulk-create use case.
 *
 * <p>
 * Every item goes through the service's own single-row {@code save}, so the write guards, the preparation of a
 * create, the events and the history of a single create apply to each item exactly as they would to one
 * request per item. {@link ReactiveBulkSave} adds only the sequencing, the per-item outcomes and the
 * transaction boundary of the effective {@link BulkStrategy}.
 * </p>
 *
 * {@snippet :
 *
 * @Service
 * public class CompanyService implements ReactiveServiceSave<UUID, Company>, ReactiveServiceSaveAll<UUID, Company> {
 *
 *     // the output port and the write transaction come with the save mixin
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ReactiveBulkSave
 * @since      0.9.0
 */
public interface ReactiveServiceSaveAll<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends ReactiveInputPortSaveAll<I, M>, ReactiveInputPortSave<I, M>, ReactiveServiceBulk,
    ReactiveServiceTransactional {

    @Override
    default Flow.Publisher<BulkResult<M>> saveAll(final BulkRequest<M> request, final BulkLimits limits) {

        return ReactiveBulkSave.run(request, limits, defaultBulkStrategy(), this::save, getWriteTransaction());
    }
}

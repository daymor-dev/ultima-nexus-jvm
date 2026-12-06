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

package dev.daymor.ultimanexus.jvm.application.port.input.filter;

import java.io.Serializable;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkUpdatableFiltered;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPortUpdateFiltered;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Ready-to-use input port for the predicate-driven
 * full-replacement bulk update.
 *
 * <p>
 * {@code InputPortUpdateFiltered} provides a default
 * implementation of the {@link BulkUpdatableFiltered} capability
 * that delegates to an {@link OutputPortUpdateFiltered}. The
 * unfiltered {@link BulkUpdatableFiltered#updateAll} convenience
 * verb is answered automatically by the inherited default that
 * supplies {@link FilterRequest#empty()}, so an implementing
 * service only needs to supply the output port. The {@code PUT
 * .../bulk} (unfiltered) and {@code PUT ...?...filter...}
 * (filtered) controller paths therefore both resolve to one
 * adapter.
 * </p>
 *
 * {@snippet :
 * @Service
 * @RequiredArgsConstructor
 * public class CompanyService implements InputPortUpdateFiltered<UUID, Company> {
 *
 *     private final CompanyRepository repository;
 *
 *     @Override
 *     public OutputPortUpdateFiltered<UUID, Company> getOutputPortUpdateFiltered() {
 *
 *         return repository;
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        BulkUpdatableFiltered
 * @see        OutputPortUpdateFiltered
 * @since      0.9.0
 */
public interface InputPortUpdateFiltered<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends BulkUpdatableFiltered<I, M> {

    /**
     * Returns the output port used to apply the filtered update.
     *
     * @return The output port.
     */
    OutputPortUpdateFiltered<I, M> getOutputPortUpdateFiltered();

    @Override
    default BulkResult<M> updateAllFiltered(final M template, final FilterRequest filter, final BulkLimits limits) {

        return getOutputPortUpdateFiltered().updateAllFiltered(template, filter, limits);
    }
}

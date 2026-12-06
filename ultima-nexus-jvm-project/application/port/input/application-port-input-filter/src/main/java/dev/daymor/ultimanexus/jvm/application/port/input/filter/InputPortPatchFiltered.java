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
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkPatchableFiltered;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPortPatchFiltered;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Ready-to-use input port for the predicate-driven partial-update
 * bulk operation.
 *
 * <p>
 * {@code InputPortPatchFiltered} provides a default
 * implementation of the {@link BulkPatchableFiltered} capability
 * that delegates to an {@link OutputPortPatchFiltered}. The
 * unfiltered {@link BulkPatchableFiltered#patchAll} convenience
 * verb is answered automatically by the inherited default that
 * supplies {@link FilterRequest#empty()}, so an implementing
 * service only needs to supply the output port. The {@code PATCH
 * .../bulk} (unfiltered) and {@code PATCH ...?...filter...}
 * (filtered) controller paths therefore both resolve to one
 * adapter, parsing the document per the request
 * {@code Content-Type} the same way the single-row PATCH does.
 * </p>
 *
 * {@snippet :
 * @Service
 * @RequiredArgsConstructor
 * public class CompanyService implements InputPortPatchFiltered<UUID, Company> {
 *
 *     private final CompanyRepository repository;
 *
 *     @Override
 *     public OutputPortPatchFiltered<UUID, Company> getOutputPortPatchFiltered() {
 *
 *         return repository;
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        BulkPatchableFiltered
 * @see        OutputPortPatchFiltered
 * @see        Patch
 * @since      0.9.0
 */
public interface InputPortPatchFiltered<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends BulkPatchableFiltered<I, M> {

    /**
     * Returns the output port used to apply the filtered patch.
     *
     * @return The output port.
     */
    OutputPortPatchFiltered<I, M> getOutputPortPatchFiltered();

    @Override
    default BulkResult<M> patchAllFiltered(final Patch patch, final FilterRequest filter, final BulkLimits limits) {

        return getOutputPortPatchFiltered().patchAllFiltered(patch, filter, limits);
    }
}

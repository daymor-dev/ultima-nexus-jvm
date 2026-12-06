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

package dev.daymor.ultimanexus.jvm.application.port.input.projection;

import java.io.Serializable;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.projection.Projection;
import dev.daymor.ultimanexus.jvm.application.port.output.projection.OutputPortFindAllProjected;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Ready-to-use input port for retrieving a page of projected
 * views of an entity.
 *
 * <p>
 * {@code InputPortFindAllProjected} provides a default
 * {@link #findAllProjected(FindAllQuery)} that delegates to an
 * {@link OutputPortFindAllProjected} and returns the backing
 * {@link Page} unchanged. Application services only supply the
 * output port. The {@code Projected} suffix on the method name
 * lets a service implement this port alongside the full
 * {@code InputPortFindAll} without a signature clash.
 * </p>
 *
 * {@snippet :
 * @Service
 * @RequiredArgsConstructor
 * public class CompanySummaryService implements InputPortFindAllProjected<UUID, CompanyEntity, CompanySummary> {
 *
 *     private final CompanySummaryRepository repository;
 *
 *     @Override
 *     public OutputPortFindAllProjected<UUID, CompanyEntity, CompanySummary> getOutputPortFindAllProjected() {
 *
 *         return repository;
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} source entity the
 *             projection views.
 * @param  <P> The {@link Projection} record returned in place of
 *             the entity.
 * @author     Malcolm Rozé
 * @see        OutputPortFindAllProjected
 * @see        Projection
 * @since      0.9.0
 */
public interface InputPortFindAllProjected<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>,
    P extends Projection<M>> {

    /**
     * Returns the output port used to load pages of projected
     * entities.
     *
     * @return The output port.
     */
    OutputPortFindAllProjected<I, M, P> getOutputPortFindAllProjected();

    /**
     * Retrieves a page of projected views matching the given
     * query.
     *
     * @param  query The page request, ordering, and filter.
     * @return       A page of projection records; never
     *               {@code null}. May be empty.
     */
    default Page<P> findAllProjected(final FindAllQuery<M> query) {

        return getOutputPortFindAllProjected().findAllProjected(query);
    }
}

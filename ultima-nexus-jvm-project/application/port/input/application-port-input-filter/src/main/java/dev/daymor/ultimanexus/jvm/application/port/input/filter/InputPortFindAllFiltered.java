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

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.Filterable;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPortFindAllFiltered;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Ready-to-use input port for retrieving a page of entities
 * matching a structured {@link FilterRequest}.
 *
 * <p>
 * {@code InputPortFindAllFiltered} provides a default
 * implementation of the {@link Filterable} contract's primary
 * method that delegates to an
 * {@link OutputPortFindAllFiltered}. Application services only
 * need to supply the output port; the delegation is handled
 * automatically and the returned {@link Page} is propagated
 * unchanged. The inherited paginated overload
 * {@link dev.daymor.ultimanexus.jvm.application.contract.filter.Filterable#findAll(dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery)}
 * and the no-arg
 * {@link dev.daymor.ultimanexus.jvm.application.contract.readable.ListReadable#findAll()}
 * are answered automatically via the {@link Filterable} and
 * {@link dev.daymor.ultimanexus.jvm.application.contract.pagination.Pageable}
 * default methods using {@link FilterRequest#empty()}.
 * </p>
 *
 * {@snippet :
 * @Service
 * @RequiredArgsConstructor
 * public class CompanyService implements InputPortFindAllFiltered<UUID, Company> {
 *
 *     private final CompanyRepository repository;
 *
 *     @Override
 *     public OutputPortFindAllFiltered<UUID, Company> getOutputPortFindAllFiltered() {
 *
 *         return repository;
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        Filterable
 * @see        OutputPortFindAllFiltered
 * @since      0.9.0
 */
public interface InputPortFindAllFiltered<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends Filterable<I, M> {

    /**
     * Returns the output port used to load filtered pages of
     * entities.
     *
     * @return The output port.
     */
    OutputPortFindAllFiltered<I, M> getOutputPortFindAllFiltered();

    @Override
    default Page<M> findAll(final FilterRequest filter, final FindAllQuery<M> query) {

        return getOutputPortFindAllFiltered().findAll(filter, query);
    }
}

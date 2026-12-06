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

package dev.daymor.ultimanexus.jvm.application.port.input.pagination;

import java.io.Serializable;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Pageable;
import dev.daymor.ultimanexus.jvm.application.port.output.pagination.OutputPortFindAll;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Ready-to-use input port for retrieving a page of entities.
 *
 * <p>
 * {@code InputPortFindAll} provides a default
 * {@link #findAll(FindAllQuery)} implementation of the
 * {@link Pageable} contract that delegates to an
 * {@link OutputPortFindAll}. Application services only need to
 * supply the output port; the delegation is handled
 * automatically and the backing {@link Page} is returned
 * unchanged. The no-arg
 * {@link dev.daymor.ultimanexus.jvm.application.contract.readable.ListReadable#findAll()}
 * is inherited from {@link Pageable} and routes through the same
 * delegation.
 * </p>
 *
 * {@snippet :
 * @Service
 * @RequiredArgsConstructor
 * public class CompanyService implements InputPortFindAll<UUID, Company> {
 *
 *     private final CompanyRepository repository;
 *
 *     @Override
 *     public OutputPortFindAll<UUID, Company> getOutputPortFindAll() {
 *
 *         return repository;
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        Pageable
 * @see        OutputPortFindAll
 * @since      0.9.0
 */
public interface InputPortFindAll<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends Pageable<I, M> {

    /**
     * Returns the output port used to load pages of entities.
     *
     * @return The output port.
     */
    OutputPortFindAll<I, M> getOutputPortFindAll();

    @Override
    default Page<M> findAll(final FindAllQuery<M> query) {

        return getOutputPortFindAll().findAll(query);
    }
}

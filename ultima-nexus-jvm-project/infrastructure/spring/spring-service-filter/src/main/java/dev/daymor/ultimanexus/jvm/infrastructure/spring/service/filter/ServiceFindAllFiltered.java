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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.service.filter;

import java.io.Serializable;

import org.springframework.transaction.annotation.Transactional;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.port.input.filter.InputPortFindAllFiltered;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Spring-managed service interface for retrieving a filtered
 * page of entities, extending
 * {@link InputPortFindAllFiltered} with a read-only
 * {@link Transactional} boundary.
 *
 * <p>
 * Implement this interface in a {@code @Service} bean to obtain
 * automatic read-only transaction demarcation for filtered
 * find-many operations. The class-level
 * {@code @Transactional(readOnly = true)} is inherited by
 * implementors.
 * </p>
 *
 * {@snippet :
 * @Service
 * public class CompanyService implements ServiceFindAllFiltered<UUID, Company> {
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
 * @see        InputPortFindAllFiltered
 * @since      0.9.0
 */
@Transactional(readOnly = true)
public interface ServiceFindAllFiltered<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends InputPortFindAllFiltered<I, M> {

    // Re-declared so the transaction applies: Spring resolves @Transactional from the method's declaring
    // type and the target class, never from an interface in between, so the annotation on this type
    // alone leaves a method declared by the port running outside any transaction.
    @Override
    @Transactional(readOnly = true)
    default Page<M> findAll(final FilterRequest filter, final FindAllQuery<M> query) {

        return InputPortFindAllFiltered.super.findAll(filter, query);
    }
}

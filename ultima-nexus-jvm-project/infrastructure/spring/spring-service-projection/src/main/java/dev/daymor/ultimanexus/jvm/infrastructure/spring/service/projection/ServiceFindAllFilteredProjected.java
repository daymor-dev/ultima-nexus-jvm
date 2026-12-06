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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.service.projection;

import java.io.Serializable;

import org.springframework.transaction.annotation.Transactional;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.projection.Projection;
import dev.daymor.ultimanexus.jvm.application.port.input.projection.InputPortFindAllFilteredProjected;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Spring-managed service interface for retrieving a page of
 * projected views of an entity narrowed by a typed filter
 * request, extending {@link InputPortFindAllFilteredProjected}
 * with a read-only {@link Transactional} boundary.
 *
 * <p>
 * Implement this interface in a {@code @Service} bean —
 * supplying both the unfiltered and filtered projected output
 * ports — to obtain automatic read-only transaction demarcation
 * for projected filtered find-all operations on entities marked
 * {@code @Queryable(filterable = true)}.
 * </p>
 *
 * {@snippet :
 * @Service
 * @RequiredArgsConstructor
 * public class CompanySummaryService implements ServiceFindAllFilteredProjected<UUID, CompanyEntity, CompanySummary> {
 *
 *     private final CompanySummaryRepository repository;
 *
 *     @Override
 *     public OutputPortFindAllProjected<UUID, CompanyEntity, CompanySummary> getOutputPortFindAllProjected() {
 *
 *         return repository;
 *     }
 *
 *     @Override
 *     public
 *         OutputPortFindAllFilteredProjected<UUID, CompanyEntity, CompanySummary>
 *         getOutputPortFindAllFilteredProjected() {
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
 * @see        InputPortFindAllFilteredProjected
 * @see        ServiceFindAllProjected
 * @since      0.9.0
 */
@Transactional(readOnly = true)
public interface ServiceFindAllFilteredProjected<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>, P extends Projection<M>> extends InputPortFindAllFilteredProjected<I, M, P> {

    // Re-declared so the transaction applies: Spring resolves @Transactional from the method's declaring
    // type and the target class, never from an interface in between, so the annotation on this type
    // alone leaves a method declared by the port running outside any transaction.
    @Override
    @Transactional(readOnly = true)
    default Page<P> findAllProjected(final FilterRequest filter, final FindAllQuery<M> query) {

        return InputPortFindAllFilteredProjected.super.findAllProjected(filter, query);
    }
}

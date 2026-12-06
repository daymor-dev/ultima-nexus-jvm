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

package dev.daymor.ultimanexus.jvm.application.port.output.filter;

import java.io.Serializable;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkUpdatableFiltered;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Output port for the predicate-driven full-replacement bulk
 * update.
 *
 * <p>
 * {@code OutputPortUpdateFiltered} is the outbound contract the
 * application layer uses to apply a template's values to every
 * row matching a {@link FilterRequest} in a single set-based
 * statement. It carries no behaviour of its own beyond the
 * {@link BulkUpdatableFiltered} capability — a Spring Data
 * adapter implements
 * {@link BulkUpdatableFiltered#updateAllFiltered} by translating
 * the request into a JPA {@code CriteriaUpdate} (or, for an
 * entity with cascade / orphan removal / lifecycle callbacks, a
 * {@code findAll + saveAll} fallback), and the unfiltered
 * {@link BulkUpdatableFiltered#updateAll} convenience verb is
 * answered by the inherited default with
 * {@link FilterRequest#empty()}.
 * </p>
 *
 * {@snippet :
 * @Repository
 * public interface CompanyRepository
 *     extends OutputPortUpdateFiltered<UUID, CompanyEntity>, JpaSpecificationExecutor<CompanyEntity> {
 *     // The Spring Data adapter supplies updateAllFiltered.
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        BulkUpdatableFiltered
 * @see        OutputPortPatchFiltered
 * @see        OutputPortDeleteFiltered
 * @since      0.9.0
 */
public interface OutputPortUpdateFiltered<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends BulkUpdatableFiltered<I, M> {}

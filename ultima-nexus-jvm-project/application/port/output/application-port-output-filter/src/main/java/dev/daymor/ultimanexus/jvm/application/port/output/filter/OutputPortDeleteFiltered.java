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

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkDeletableFiltered;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;

/**
 * Output port for the predicate-driven bulk delete.
 *
 * <p>
 * {@code OutputPortDeleteFiltered} is the outbound contract the
 * application layer uses to delete every row matching a
 * {@link FilterRequest} in a single set-based statement. It
 * carries no behaviour of its own beyond the
 * {@link BulkDeletableFiltered} capability — a Spring Data
 * adapter implements
 * {@link BulkDeletableFiltered#deleteAllFiltered} by translating
 * the request into a JPA {@code CriteriaDelete} (or, for an
 * entity with cascade / orphan removal / lifecycle callbacks, a
 * {@code findAll + deleteAll} fallback); the unfiltered
 * {@link BulkDeletableFiltered#deleteAll} convenience verb is
 * answered by the inherited default with
 * {@link FilterRequest#empty()}.
 * </p>
 *
 * {@snippet :
 * @Repository
 * public interface CompanyRepository extends OutputPortDeleteFiltered<UUID>, JpaSpecificationExecutor<CompanyEntity> {
 *     // The Spring Data adapter supplies deleteAllFiltered.
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable; the
 *             element type of the result envelope's outcomes.
 * @author     Malcolm Rozé
 * @see        BulkDeletableFiltered
 * @see        OutputPortUpdateFiltered
 * @see        OutputPortPatchFiltered
 * @since      0.9.0
 */
public interface OutputPortDeleteFiltered<I extends Comparable<? super I> & Serializable>
    extends BulkDeletableFiltered<I> {}

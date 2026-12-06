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

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkPatchableFiltered;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Output port for the predicate-driven partial-update bulk
 * operation.
 *
 * <p>
 * {@code OutputPortPatchFiltered} is the outbound contract the
 * application layer uses to apply a {@code Patch} document to
 * every row matching a {@link FilterRequest}. It carries no
 * behaviour of its own beyond the {@link BulkPatchableFiltered}
 * capability — a Spring Data adapter implements
 * {@link BulkPatchableFiltered#patchAllFiltered} by asking the
 * entity's {@code PatchApplier} whether the patch reduces to a
 * flat scalar {@code SET} clause (then one {@code CriteriaUpdate})
 * and otherwise falling back to {@code findAll + apply + saveAll};
 * the unfiltered {@link BulkPatchableFiltered#patchAll}
 * convenience verb is answered by the inherited default with
 * {@link FilterRequest#empty()}.
 * </p>
 *
 * {@snippet :
 * @Repository
 * public interface CompanyRepository
 *     extends OutputPortPatchFiltered<UUID, CompanyEntity>, JpaSpecificationExecutor<CompanyEntity> {
 *     // The Spring Data adapter supplies patchAllFiltered.
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        BulkPatchableFiltered
 * @see        OutputPortUpdateFiltered
 * @see        OutputPortDeleteFiltered
 * @since      0.9.0
 */
public interface OutputPortPatchFiltered<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends BulkPatchableFiltered<I, M> {}

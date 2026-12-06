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

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.port.input.filter.InputPortUpdateFiltered;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Spring-managed service interface for the predicate-driven
 * full-replacement bulk update, binding {@link InputPortUpdateFiltered}
 * with {@link Transactional} boundaries.
 *
 * <p>
 * The interface applies {@code @Transactional(readOnly = true)} at
 * the type level and overrides
 * {@link #updateAllFiltered(Identifiable, FilterRequest, BulkLimits)}
 * with a writable {@code @Transactional} so the matched rows are
 * loaded and the replacement template applied within a single
 * read-write transaction — letting JPA dirty checking issue the
 * {@code UPDATE} statements, auto-increment the {@code @Version}
 * column, and run lifecycle callbacks. When the request asked for
 * {@code ?dryRun=true} ({@link BulkLimits#dryRun()}) the write
 * still runs in the transaction so the would-affect count is real,
 * but the transaction is then marked rollback-only so no row
 * actually changes. An implementing service supplies the
 * {@code OutputPortUpdateFiltered}; the unfiltered {@code PUT
 * .../bulk} convenience verb is answered by the inherited default
 * that supplies {@link FilterRequest#empty()}.
 * </p>
 *
 * {@snippet :
 * @Service
 * @RequiredArgsConstructor
 * public class CompanyService implements ServiceUpdateFiltered<UUID, Company> {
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
 * @see        InputPortUpdateFiltered
 * @since      0.9.0
 */
@Transactional(readOnly = true)
public interface ServiceUpdateFiltered<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends InputPortUpdateFiltered<I, M> {

    @Override
    @Transactional
    default BulkResult<M> updateAllFiltered(final M template, final FilterRequest filter, final BulkLimits limits) {

        return FilteredWriteDryRun.previewIfDryRun(
            FilteredWriteCap.enforce(InputPortUpdateFiltered.super.updateAllFiltered(template, filter, limits), limits),
            limits);
    }
}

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

package dev.daymor.ultimanexus.jvm.application.port.input.reactive;

import java.io.Serializable;
import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive input port for the predicate-driven bulk replace ({@code UPDATE_FILTERED}).
 *
 * <p>
 * The reactive peer of the blocking {@code InputPortUpdateFiltered}: every row the filter matches is replaced
 * by the template, keeping the row's own identity, and one {@link BulkResult} reports how many. The publisher
 * emits exactly one result. The scope-taking overload is the one the controller calls; an entity without row
 * ownership ignores the scope.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<BulkResult<Note>> result = port.updateAllFiltered(template, filter, limits);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface ReactiveInputPortUpdateFiltered<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>> {

    /**
     * Replaces every row the filter matches with the template.
     *
     * @param  template the replacement every matched row takes.
     * @param  filter   the filter selecting the rows.
     * @param  limits   the resolved per-request caps and write bounds.
     * @return          a publisher emitting the single aggregate result.
     */
    Flow.Publisher<BulkResult<M>> updateAllFiltered(M template, FilterRequest filter, BulkLimits limits);

    /**
     * Replaces every row the filter matches among those the caller may write.
     *
     * @param  scope    the acting scope.
     * @param  template the replacement every matched row takes.
     * @param  filter   the filter selecting the rows.
     * @param  limits   the resolved per-request caps and write bounds.
     * @return          a publisher emitting the single aggregate result.
     */
    default Flow.Publisher<BulkResult<M>> updateAllFiltered(
        final OwnershipScope scope, final M template, final FilterRequest filter, final BulkLimits limits) {

        return updateAllFiltered(template, filter, limits);
    }
}

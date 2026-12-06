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

package dev.daymor.ultimanexus.jvm.adapter.output.filter;

import java.io.Serializable;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPortDeleteFiltered;

/**
 * Output adapter for the predicate-driven bulk delete against the
 * persistence layer.
 *
 * <p>
 * {@code OutputAdapterDeleteFiltered} implements
 * {@link OutputPortDeleteFiltered} and delegates to a
 * data-source-specific filtered delete via
 * {@link #deleteSourceFiltered(FilterRequest, BulkLimits)}. The
 * {@link FilterRequest} and {@link BulkLimits} are framework-neutral
 * and pass through unchanged, and the returned {@link BulkResult}
 * of a filtered write carries only the affected-row count, so no
 * representation-translation pipeline is needed.
 * </p>
 *
 * {@snippet :
 * public class MyAdapter implements OutputAdapterDeleteFiltered<UUID> {
 *
 *     @Override
 *     public BulkResult<UUID> deleteSourceFiltered(FilterRequest filter, BulkLimits limits) {
 *
 *         return repository.deleteAllFiltered(filter, limits);
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @see        OutputPortDeleteFiltered
 * @since      0.9.0
 */
public interface OutputAdapterDeleteFiltered<I extends Comparable<? super I> & Serializable>
    extends OutputPortDeleteFiltered<I> {

    /**
     * Deletes every source row matching the filter.
     *
     * @param  filter The structured predicate.
     * @param  limits The resolved per-request safety caps.
     * @return        The outcome envelope (affected-row count).
     */
    BulkResult<I> deleteSourceFiltered(FilterRequest filter, BulkLimits limits);

    @Override
    default BulkResult<I> deleteAllFiltered(final FilterRequest filter, final BulkLimits limits) {

        return deleteSourceFiltered(filter, limits);
    }
}

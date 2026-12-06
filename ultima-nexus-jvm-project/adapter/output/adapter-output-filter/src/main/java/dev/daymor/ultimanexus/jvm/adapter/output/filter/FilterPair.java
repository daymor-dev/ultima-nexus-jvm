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

import java.util.Objects;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;

/**
 * Internal pair carrier used by
 * {@link OutputAdapterFindAllFiltered}'s {@link
 * dev.daymor.ultimanexus.jvm.adapter.Adaptable} chain to thread
 * the filter request and find-all query together through a single
 * pipeline stage.
 *
 * <p>
 * Package-private — never crosses the public API surface.
 * Output-adapter implementations express their model-to-source
 * translation as
 * {@code Adaptable<FilterPair<M>, FilterPair<S>, Page<M>>}.
 * </p>
 *
 * @param  filter The structured predicate.
 * @param  query  The page request and ordering directives.
 * @param  <T>    The entity type the ordering is bound to.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
record FilterPair<T>(FilterRequest filter, FindAllQuery<T> query) {

    /**
     * Canonical constructor performing null validation.
     */
    FilterPair {

        Objects.requireNonNull(filter, "filter");
        Objects.requireNonNull(query, "query");
    }
}

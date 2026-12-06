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

package dev.daymor.ultimanexus.jvm.application.contract.graphql;

import java.io.Serializable;
import java.util.Collection;
import java.util.Map;

/**
 * Loads many entities by identifier in one call.
 *
 * <p>
 * This is the seam that keeps a GraphQL query from degenerating into
 * N+1 queries. Selecting a related entity across a list of parents would
 * naively issue one lookup per parent; a resolver instead collects the
 * identifiers and asks this port once, so the cost stays constant in the
 * number of parents.
 * </p>
 *
 * <p>
 * The returned map is keyed by identifier and may be smaller than the
 * requested collection — an identifier with no matching row is simply
 * absent, which the caller renders as {@code null} for that field rather
 * than failing the whole query.
 * </p>
 *
 * {@snippet :
 *
 * Map<UUID, Customer> byId = batchLoader.loadAll(customerIds);
 *
 * Customer customer = byId.get(order.customerId());
 * }
 *
 * @param  <I> the identifier type.
 * @param  <M> the loaded model type.
 * @author     Malcolm Rozé
 * @see        Connection
 * @since      0.9.0
 */
@FunctionalInterface
public interface BatchLoaderPort<I extends Comparable<? super I> & Serializable, M> {

    /**
     * Loads every entity matching the given identifiers in one call.
     *
     * @param  ids the identifiers to load; may contain duplicates.
     * @return     the found entities keyed by identifier, omitting any
     *             identifier that matched nothing.
     */
    Map<I, M> loadAll(Collection<I> ids);
}

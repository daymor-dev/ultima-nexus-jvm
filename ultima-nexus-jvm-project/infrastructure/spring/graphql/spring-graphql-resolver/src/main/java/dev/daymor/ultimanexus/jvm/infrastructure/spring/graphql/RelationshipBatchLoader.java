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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.graphql;

import java.io.Serializable;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.graphql.BatchLoaderPort;

/**
 * Resolves a relationship field for a whole page of parents at once.
 *
 * <p>
 * Resolving a related entity per parent is the classic N+1: a page of
 * fifty orders asking for its customer issues fifty lookups. Collecting
 * the keys first and asking the loader once makes the field cost one
 * query however many parents the page holds — the reason Spring for
 * GraphQL's {@code @BatchMapping} exists, and what a generated resolver
 * delegates here to get.
 * </p>
 *
 * <p>
 * The grouping is deliberately null-tolerant. A parent whose foreign key
 * matched nothing is simply absent from the returned map, which GraphQL
 * renders as {@code null} for that field rather than failing the whole
 * query — one missing row should not cost a client the rest of its
 * response.
 * </p>
 *
 * {@snippet :
 *
 * Map<Order, Customer> byParent = loader.loadToOne(orders, Order::customer, customerBatchLoader);
 * }
 *
 * @author Malcolm Rozé
 * @see    BatchLoaderPort
 * @since  0.9.0
 */
public final class RelationshipBatchLoader {

    /** The name reported when the parents collection is missing. */
    private static final String PARENTS = "parents";

    /**
     * Loads a to-one relationship for every parent in one call.
     *
     * <p>
     * The parents already carry the related instance, but touching it
     * would trigger a lazy load per parent. Reading only its identifier
     * stays within what the parent row already holds, so the single
     * batched lookup is the only query the field costs.
     * </p>
     *
     * @param  <P>       the parent type.
     * @param  <I>       the related entity's identifier type.
     * @param  <T>       the related entity type.
     * @param  parents   the parents of the current page.
     * @param  keyReader reads a parent's foreign key, or {@code null}
     *                   when the parent references nothing.
     * @param  loader    loads the related entities by identifier.
     * @return           the related entity of each parent that has one.
     */
    public <P, I extends Comparable<? super I> & Serializable, T> Map<P, T> loadToOne(
        final Collection<P> parents, final Function<P, @Nullable I> keyReader, final BatchLoaderPort<I, T> loader) {

        Objects.requireNonNull(parents, PARENTS);
        Objects.requireNonNull(keyReader, "keyReader");
        Objects.requireNonNull(loader, "loader");

        final Set<I> keys = new LinkedHashSet<>();

        for (final P parent: parents) {

            final I key = keyReader.apply(parent);

            if (key != null) {

                keys.add(key);
            }
        }

        if (keys.isEmpty()) {

            return Map.of();
        }
        final Map<I, T> byId = loader.loadAll(keys);
        final Map<P, T> byParent = new LinkedHashMap<>();

        for (final P parent: parents) {

            final I key = keyReader.apply(parent);

            if (key == null) {

                continue;
            }
            final T related = byId.get(key);

            if (related != null) {

                byParent.put(parent, related);
            }
        }
        return byParent;
    }

    /**
     * Groups a batched to-many load back onto its parents.
     *
     * <p>
     * The loader returns every related row of the whole page in one
     * query; each row names its owning parent through
     * {@code ownerReader}, which is what lets the rows be handed back to
     * the right parent without a second lookup.
     * </p>
     *
     * @param  <P>         the parent type.
     * @param  <I>         the parent's identifier type.
     * @param  <T>         the related entity type.
     * @param  parents     the parents of the current page.
     * @param  parentKey   reads a parent's identifier.
     * @param  related     every related row loaded for the page.
     * @param  ownerReader reads the parent identifier a related row
     *                     belongs to.
     * @return             the related rows of every parent, empty for a
     *                     parent with none.
     */
    public <P, I extends Comparable<? super I> & Serializable, T> Map<P, List<T>> groupToMany(
        final Collection<P> parents, final Function<P, @Nullable I> parentKey, final Collection<T> related,
        final Function<T, @Nullable I> ownerReader) {

        Objects.requireNonNull(parents, PARENTS);
        Objects.requireNonNull(parentKey, "parentKey");
        Objects.requireNonNull(related, "related");
        Objects.requireNonNull(ownerReader, "ownerReader");

        final Map<I,
            List<T>> byOwner = related.stream()
                .filter(row -> ownerReader.apply(row) != null)
                .collect(Collectors.groupingBy(ownerReader::apply, LinkedHashMap::new, Collectors.toList()));
        final Map<P, List<T>> byParent = new LinkedHashMap<>();

        for (final P parent: parents) {

            final I key = parentKey.apply(parent);
            List<T> owned = List.of();

            if (key != null) {

                owned = List.copyOf(byOwner.getOrDefault(key, List.of()));
            }
            // Every parent gets an entry: a GraphQL list field that is absent reads as null, while a parent
            // with no related rows should answer with an empty list.
            byParent.put(parent, owned);
        }
        return byParent;
    }
}

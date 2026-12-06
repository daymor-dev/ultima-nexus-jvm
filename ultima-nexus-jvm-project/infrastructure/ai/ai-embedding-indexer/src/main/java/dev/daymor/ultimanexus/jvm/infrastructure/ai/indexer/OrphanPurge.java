/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer;

import java.util.List;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.ai.MetadataFilter;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveVectorCatalogPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveVectorStorePort;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingSource;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Removes the vectors of a collection whose row is gone or has no text any more.
 *
 * <p>
 * It pages through the identifiers the store holds under the collection's key and asks the source which are still
 * live; only the vectors of this collection are ever looked at, so another collection sharing the store is untouched.
 * </p>
 */
final class OrphanPurge {

    /** Lists the stored vectors of a collection. */
    private final ReactiveVectorCatalogPort catalog;

    /** Removes vectors. */
    private final ReactiveVectorStorePort store;

    /**
     * Creates the purge.
     *
     * @param vectorCatalog the catalog of the vector store.
     * @param vectorStore   the vector store.
     */
    OrphanPurge(final ReactiveVectorCatalogPort vectorCatalog, final ReactiveVectorStorePort vectorStore) {

        this.catalog = vectorCatalog;
        this.store = vectorStore;
    }

    /**
     * Removes the vectors of a collection that no live row claims.
     *
     * @param  source the collection.
     * @param  tenant the tenant whose vectors are compared, {@code null} for a collection that is not tenant-scoped.
     * @return        the number of vectors removed.
     */
    Mono<Integer> purge(final EmbeddingSource<?> source, final @Nullable String tenant) {

        final String name = source.definition().name();
        final MetadataFilter.Condition collection
            = MetadataFilter.Condition.equalTo(EmbeddingSource.COLLECTION_KEY, name);
        final MetadataFilter mine = MetadataFilter.of(collection).withTenant(tenant);
        final int size = source.definition().pageSize();

        return stored(mine, null, size).expand(page -> next(mine, page, size))
            .concatMap(page -> remove(source, page, tenant))
            .reduce(0, Integer::sum);
    }

    private Mono<List<String>> next(final MetadataFilter filter, final List<String> previous, final int size) {

        if (previous.size() < size) {

            return Mono.empty();
        }
        return stored(filter, previous.getLast(), size);
    }

    private Mono<List<String>> stored(final MetadataFilter filter, final @Nullable String after, final int size) {

        return ReactorFlow.toMono(catalog.ids(filter, after, size));
    }

    private
        Mono<Integer> remove(final EmbeddingSource<?> source, final List<String> page, final @Nullable String tenant) {

        if (page.isEmpty()) {

            return Mono.just(0);
        }
        return ReactorFlow.toFlux(source.existing(page)).collect(Collectors.toSet()).flatMap(live -> {

            final List<String> gone = page.stream().filter(id -> !live.contains(id)).toList();

            if (gone.isEmpty()) {

                return Mono.just(0);
            }
            return ReactorFlow.toMono(store.delete(tenant, gone)).thenReturn(gone.size());
        });
    }
}

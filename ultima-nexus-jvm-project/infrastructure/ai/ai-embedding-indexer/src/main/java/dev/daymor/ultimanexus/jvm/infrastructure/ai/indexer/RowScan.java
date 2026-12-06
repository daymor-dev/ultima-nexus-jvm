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

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveVectorCatalogPort;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingSource;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.RowVersion;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Scans the live rows of a collection page by page and tells, for each, whether its vector is current.
 *
 * <p>
 * One page of rows and one read of their stored metadata at a time: the scan holds at most a page however large the
 * collection is, and a caller that needs only the first pending rows cancels it early.
 * </p>
 */
final class RowScan {

    /** Reads what the stored vectors were made from. */
    private final ReactiveVectorCatalogPort catalog;

    /**
     * Creates the scan.
     *
     * @param vectorCatalog the catalog of the vector store.
     */
    RowScan(final ReactiveVectorCatalogPort vectorCatalog) {

        this.catalog = vectorCatalog;
    }

    /**
     * Classifies every live row of a collection, in the source's identifier order, under the tenant the pipeline
     * carries when the collection is tenant-scoped.
     *
     * @param  source the collection.
     * @return        one entry per live row; an error of {@code TenantRequiredException} for a tenant-scoped collection
     *                with no tenant.
     */
    Flux<Row> rows(final EmbeddingSource<?> source) {

        return IndexTenant.of(source.definition()).flatMapMany(tenant -> rows(source, tenant.orElse(null)));
    }

    /**
     * Classifies every live row of a collection, in the source's identifier order.
     *
     * @param  source the collection.
     * @param  tenant the tenant the rows belong to, {@code null} for a collection that is not tenant-scoped.
     * @return        one entry per live row.
     */
    Flux<Row> rows(final EmbeddingSource<?> source, final @Nullable String tenant) {

        final EmbeddingDefinition definition = source.definition();
        final int size = definition.pageSize();

        return page(source, null, size).expand(page -> next(source, page, size))
            .concatMap(page -> classify(definition, page, tenant));
    }

    private static
        Mono<List<RowVersion>> page(final EmbeddingSource<?> source, final @Nullable String after, final int size) {

        return ReactorFlow.toFlux(source.versions(after, size)).take(size).collectList();
    }

    private static
        Mono<List<RowVersion>> next(final EmbeddingSource<?> source, final List<RowVersion> previous, final int size) {

        if (previous.size() < size) {

            return Mono.empty();
        }

        final Set<String> seen = new HashSet<>();

        previous.forEach(row -> seen.add(row.id()));
        return page(source, previous.getLast().id(), size).doOnNext(page -> {

            if (page.stream().anyMatch(row -> seen.contains(row.id()))) {

                throw new IllegalStateException("The embedding source "
                    + source.definition().name()
                    + " listed a row again on the next page: versions(after, limit) must list only the rows after the "
                    + "given identifier.");
            }
        });
    }

    private Flux<Row> classify(
        final EmbeddingDefinition definition, final List<RowVersion> page, final @Nullable String tenant) {

        if (page.isEmpty()) {

            return Flux.empty();
        }
        return ReactorFlow.toMono(catalog.metadata(tenant, page.stream().map(RowVersion::id).toList()))
            .flatMapMany(stored -> Flux.fromIterable(page)
                .map(row -> new Row(row.id(), IndexMarks.of(definition, row.version(), stored.get(row.id())))));
    }

    /**
     * Adds one row to the counts of a collection.
     *
     * @param  status the counts so far.
     * @param  row    the row.
     * @return        the counts with the row.
     */
    static IndexStatus tally(final IndexStatus status, final Row row) {

        long current = status.current();
        long pending = status.pending();
        long conflicts = status.conflicts();

        if (row.state() == IndexMarks.State.CURRENT) {

            current++;
        } else if (row.state().pending()) {

            pending++;
        } else {

            conflicts++;
        }
        return new IndexStatus(status.source(), status.rows() + 1, current, pending, conflicts);
    }

    /**
     * A live row and the state of its vector.
     *
     * @param id    the row identifier.
     * @param state the state of its vector.
     */
    record Row(String id, IndexMarks.State state) {}
}

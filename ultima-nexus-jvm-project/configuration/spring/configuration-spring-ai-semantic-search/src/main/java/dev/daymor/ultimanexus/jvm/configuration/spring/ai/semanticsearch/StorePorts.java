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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.semanticsearch;

import org.springframework.beans.factory.ObjectProvider;

import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveVectorCatalogPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveVectorSearchPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorCatalogPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorSearchPort;

/**
 * The reactive ports of the vector store the search ranks and counts through.
 *
 * @param  search  ranks a vector inside a metadata filter.
 * @param  catalog counts the documents in a scope.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
record StorePorts(ReactiveVectorSearchPort search, ReactiveVectorCatalogPort catalog) {

    /**
     * Finds the store's ports: the reactive ones when the application has an R2DBC store, otherwise the blocking ones
     * bridged to reactive.
     *
     * @param  reactive    the reactive ranking port, if any.
     * @param  blocking    the blocking ranking port, if any.
     * @param  reactiveIds the reactive catalog port, if any.
     * @param  blockingIds the blocking catalog port, if any.
     * @return             the ports.
     */
    static StorePorts resolve(
        final ObjectProvider<ReactiveVectorSearchPort> reactive, final ObjectProvider<VectorSearchPort> blocking,
        final ObjectProvider<ReactiveVectorCatalogPort> reactiveIds,
        final ObjectProvider<VectorCatalogPort> blockingIds) {

        final ReactiveVectorSearchPort search = reactive.getIfAvailable(() -> bridge(blocking, blockingIds));
        final ReactiveVectorCatalogPort catalog = reactiveIds.getIfAvailable(() -> bridge(blocking, blockingIds));
        return new StorePorts(search, catalog);
    }

    private static BlockingVectorBridge bridge(
        final ObjectProvider<VectorSearchPort> search, final ObjectProvider<VectorCatalogPort> catalog) {

        final VectorSearchPort ranking = search.getIfAvailable();
        final VectorCatalogPort ids = catalog.getIfAvailable();

        if (ranking == null || ids == null) {

            throw new IllegalStateException("Semantic search needs the pgvector store: a ReactiveVectorSearchPort "
                + "(R2DBC) or a VectorSearchPort and VectorCatalogPort (JDBC); enable "
                + "ultima-nexus.ai.pgvector.enabled and provide a database connection");
        }
        return new BlockingVectorBridge(ranking, ids);
    }
}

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

import java.util.List;
import java.util.Map;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import dev.daymor.ultimanexus.jvm.application.contract.ai.MetadataFilter;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveVectorCatalogPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveVectorSearchPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorCatalogPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorDocument;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorSearchPort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * A reactive view of the blocking vector ports, for an application whose pgvector store is the JDBC one: each call runs
 * on the bounded-elastic scheduler, so neither the event loop nor a servlet's async dispatcher waits on the database.
 *
 * @param  search  the blocking ranking port.
 * @param  catalog the blocking catalog port.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
record BlockingVectorBridge(VectorSearchPort search, VectorCatalogPort catalog)
    implements ReactiveVectorSearchPort, ReactiveVectorCatalogPort {

    @Override
    public Flow.Publisher<List<VectorDocument>> searchByVector(
        final float[] vector, final int topK, final double similarityThreshold, final MetadataFilter filter) {

        return ReactorFlow
            .toFlow(Mono.fromCallable(() -> search.searchByVector(vector, topK, similarityThreshold, filter))
                .subscribeOn(Schedulers.boundedElastic()));
    }

    @Override
    public Flow.Publisher<List<String>> ids(final MetadataFilter filter) {

        return ReactorFlow
            .toFlow(Mono.fromCallable(() -> catalog.ids(filter)).subscribeOn(Schedulers.boundedElastic()));
    }

    @Override
    public
        Flow.Publisher<List<String>> ids(final MetadataFilter filter, final @Nullable String after, final int limit) {

        return ReactorFlow.toFlow(
            Mono.fromCallable(() -> catalog.ids(filter, after, limit)).subscribeOn(Schedulers.boundedElastic()));
    }

    @Override
    public Flow.Publisher<Map<String, Map<String, Object>>> metadata(
        final @Nullable String tenant, final List<String> ids) {

        return ReactorFlow
            .toFlow(Mono.fromCallable(() -> catalog.metadata(tenant, ids)).subscribeOn(Schedulers.boundedElastic()));
    }

    @Override
    public Flow.Publisher<Long> count(final MetadataFilter filter) {

        return ReactorFlow
            .toFlow(Mono.fromCallable(() -> catalog.count(filter)).subscribeOn(Schedulers.boundedElastic()));
    }
}

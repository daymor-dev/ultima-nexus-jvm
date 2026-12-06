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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.indexer;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.ai.MetadataFilter;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveVectorCatalogPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveVectorStorePort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorDocument;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorQuery;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingSource;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.RowVersion;
import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobQueuePort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Small in-memory collaborators of the wiring and route tests.
 */
final class Stubs {

    /** The collection name. */
    static final String NAME = "notes";

    private Stubs() {

        // Not instantiable
    }

    /**
     * A collection of two rows that counts how often it is read.
     */
    static final class Source implements EmbeddingSource<RowVersion> {

        /** The rows. */
        private final List<RowVersion> all = List.of(new RowVersion("a", "1"), new RowVersion("b", "1"));

        /** How many pages were read. */
        private final AtomicInteger readCount = new AtomicInteger();

        /** Whether the source is switched on. */
        private final AtomicBoolean on = new AtomicBoolean(true);

        void switchTo(final boolean enabled) {

            on.set(enabled);
        }

        @Override
        public boolean enabled() {

            return on.get();
        }

        int reads() {

            return readCount.get();
        }

        @Override
        public EmbeddingDefinition definition() {

            return EmbeddingDefinition.of(NAME, 1);
        }

        @Override
        public Flow.Publisher<RowVersion> versions(final @Nullable String after, final int limit) {

            readCount.incrementAndGet();
            return ReactorFlow.toFlow(
                Flux.fromIterable(all).filter(row -> after == null || row.id().compareTo(after) > 0).take(limit));
        }

        @Override
        public Flow.Publisher<RowVersion> rows(final List<String> ids) {

            return ReactorFlow.toFlow(Flux.fromIterable(all).filter(row -> ids.contains(row.id())));
        }

        @Override
        public Flow.Publisher<String> existing(final List<String> ids) {

            return ReactorFlow.toFlow(Flux.fromIterable(ids));
        }

        @Override
        public String idOf(final RowVersion row) {

            return row.id();
        }

        @Override
        public String versionOf(final RowVersion row) {

            return row.version();
        }

        @Override
        public String text(final RowVersion row) {

            return "text " + row.id();
        }
    }

    /**
     * An empty vector store that records what it is asked to store.
     */
    static final class Vectors implements ReactiveVectorStorePort, ReactiveVectorCatalogPort {

        /** The documents stored. */
        private final List<VectorDocument> added = new ArrayList<>();

        List<VectorDocument> stored() {

            return List.copyOf(added);
        }

        @Override
        public Flow.Publisher<Void> add(final List<VectorDocument> documents) {

            return ReactorFlow.toFlow(Mono.fromRunnable(() -> added.addAll(documents)));
        }

        @Override
        public Flow.Publisher<List<VectorDocument>> search(final VectorQuery query) {

            return ReactorFlow.toFlow(Mono.just(List.of()));
        }

        @Override
        public Flow.Publisher<Void> delete(final @Nullable String tenant, final List<String> ids) {

            return ReactorFlow.toFlow(Mono.empty());
        }

        @Override
        public Flow.Publisher<List<String>> ids(final MetadataFilter filter) {

            return ReactorFlow.toFlow(Mono.just(List.of()));
        }

        @Override
        public Flow.Publisher<List<String>> ids(
            final MetadataFilter filter, final @Nullable String after, final int limit) {

            return ReactorFlow.toFlow(Mono.just(List.of()));
        }

        @Override
        public Flow.Publisher<Map<String, Map<String, Object>>> metadata(
            final @Nullable String tenant, final List<String> ids) {

            return ReactorFlow.toFlow(Mono.just(new LinkedHashMap<>()));
        }

        @Override
        public Flow.Publisher<Long> count(final MetadataFilter filter) {

            return ReactorFlow.toFlow(Mono.just(0L));
        }
    }

    /**
     * A job queue that counts what it is offered.
     */
    static final class Queue implements ReactiveJobQueuePort {

        /** How many jobs were offered. */
        private final AtomicInteger offeredCount = new AtomicInteger();

        int offered() {

            return offeredCount.get();
        }

        @Override
        public Flow.Publisher<Job> enqueue(final JobRequest request) {

            offeredCount.incrementAndGet();
            return ReactorFlow
                .toFlow(Mono.just(new Job("1", request, JobState.PENDING, 0, null, Instant.EPOCH, Instant.EPOCH)));
        }

        @Override
        public Flow.Publisher<Job> jobs(final String kind, final String key) {

            return ReactorFlow.toFlow(Flux.empty());
        }

        @Override
        public Flow.Publisher<Job> latest(final String kind, final Collection<String> keys) {

            return ReactorFlow.toFlow(Flux.empty());
        }

        @Override
        public Flow.Publisher<Job> find(final String id) {

            return ReactorFlow.toFlow(Flux.empty());
        }

        @Override
        public Flow.Publisher<Job> retry(final String id) {

            return ReactorFlow.toFlow(Flux.empty());
        }

        @Override
        public Flow.Publisher<Job> cancel(final String id) {

            return ReactorFlow.toFlow(Flux.empty());
        }
    }
}

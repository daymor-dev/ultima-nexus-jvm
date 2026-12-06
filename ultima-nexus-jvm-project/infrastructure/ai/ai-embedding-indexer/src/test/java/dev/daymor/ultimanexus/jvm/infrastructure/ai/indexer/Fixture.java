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

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingReprocessRequest;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingReprocessResult;
import dev.daymor.ultimanexus.jvm.application.contract.job.Job;

/**
 * One collection, its vector store, the queue and the budget, wired into an indexer.
 */
final class Fixture {

    /** The collection name. */
    static final String NAME = "notes";

    /** The instant the clock shows. */
    static final Instant NOW = Instant.parse("2026-11-13T12:00:00Z");

    /** The clock. */
    static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    /** The rows. */
    private final FakeSource collection;

    /** The vector store of the current model. */
    private final FakeVectors store;

    /** The job queue. */
    private final FakeQueue jobs = new FakeQueue();

    /** The allowance the budget gives. */
    private final AtomicReference<IndexAllowance> allowance = new AtomicReference<>(IndexAllowance.unlimited());

    /** The counts the observer received, by outcome or reason. */
    private final Map<String, Integer> counts = new ConcurrentHashMap<>();

    /** The indexer under test. */
    private final EmbeddingIndexer engine;

    Fixture(final EmbeddingDefinition definition) {

        this(new FakeSource(definition), new FakeVectors());
    }

    Fixture(final FakeSource rows, final FakeVectors vectorStore) {

        this.collection = rows;
        this.store = vectorStore;
        this.engine = new EmbeddingIndexer(List.of(rows), vectorStore, vectorStore, jobs,
            () -> Mono.fromSupplier(allowance::get), CLOCK, new EmbeddingIndexObserver() {

                @Override
                public void rows(final String name, final String outcome, final int count) {

                    counts.merge(outcome, count, Integer::sum);
                }

                @Override
                public void sweep(final String name, final String reason) {

                    counts.merge(reason, 1, Integer::sum);
                }

                @Override
                public void reprocess(final String name, final String reason) {

                    counts.merge("reprocess-" + reason, 1, Integer::sum);
                }
            });
    }

    static EmbeddingDefinition definition(final int batchSize) {

        return EmbeddingDefinition.of(NAME, 1).withBatchSize(batchSize);
    }

    FakeSource source() {

        return collection;
    }

    FakeVectors vectors() {

        return store;
    }

    FakeQueue queue() {

        return jobs;
    }

    EmbeddingIndexer indexer() {

        return engine;
    }

    int count(final String outcome) {

        return counts.getOrDefault(outcome, 0);
    }

    void allow(final IndexAllowance next) {

        allowance.set(next);
    }

    IndexSweep sweep() {

        return engine.sweep(NAME).block();
    }

    EmbeddingReprocessResult reprocess(final EmbeddingReprocessRequest request) {

        return engine.reprocess(NAME, request).block();
    }

    IndexStatus status() {

        return engine.status(NAME).block();
    }

    /**
     * Runs the oldest waiting job.
     *
     * @return the job that ran.
     */
    Job runNext() {

        final Job job = jobs.take();

        engine.run(job).block();
        return job;
    }

    /**
     * Runs every waiting job.
     */
    void drain() {

        while (!jobs.waiting().isEmpty()) {

            runNext();
        }
    }
}

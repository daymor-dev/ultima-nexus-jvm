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

import java.util.Objects;
import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDedupeScope;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobKeyPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobHandler;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * The job handler of every embedding batch.
 *
 * <p>
 * One kind ({@link EmbeddingIndexer#JOB_KIND}) serves all collections and the collection name is the job key, so the
 * batches of one collection run one at a time and different collections run side by side. The dedupe scope is
 * {@code WHILE_ACTIVE}: a batch is queued once while it waits or runs, and a later sweep may queue the same rows again
 * once it ended, which is what resumes a batch that was given up, because the vector store still shows its rows as
 * pending.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveJobHandler handler = new EmbeddingJobHandler(indexer, EmbeddingIndexSettings.defaults());
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class EmbeddingJobHandler implements ReactiveJobHandler {

    /** The indexer that runs a batch. */
    private final EmbeddingIndexer indexer;

    /** How the jobs run. */
    private final JobDefinition jobDefinition;

    /**
     * Creates the handler.
     *
     * @param embeddingIndexer the indexer.
     * @param settings         the deadline and the retry schedule.
     */
    public EmbeddingJobHandler(final EmbeddingIndexer embeddingIndexer, final EmbeddingIndexSettings settings) {

        this.indexer = Objects.requireNonNull(embeddingIndexer, "indexer");
        this.jobDefinition = JobDefinition.of(EmbeddingIndexer.JOB_KIND)
            .withDeadline(settings.deadline())
            .withRetryPolicy(settings.retryPolicy())
            .withConcurrency(1)
            .withKeyPolicy(JobKeyPolicy.QUEUE)
            .withDedupeScope(JobDedupeScope.WHILE_ACTIVE);
    }

    @Override
    public JobDefinition definition() {

        return jobDefinition;
    }

    @Override
    public Flow.Publisher<Void> handle(final Job job) {

        return ReactorFlow.toFlow(indexer.run(job));
    }
}

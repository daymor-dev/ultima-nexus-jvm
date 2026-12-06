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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment;

import java.util.Objects;
import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDedupeScope;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobKeyPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobHandler;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * The job handler of every enrichment batch.
 *
 * <p>
 * One kind ({@link EnrichmentEngine#JOB_KIND}) serves all sources and the source name is the job key, so the batches
 * of one source run one at a time and different sources run side by side. The dedupe scope is
 * {@code WHILE_ACTIVE}: a batch that waits or runs is not queued a second time by a sweep, an enqueue or a trigger,
 * while the same rows can be queued again once it has ended, so a row that is pending again after an update, or after
 * its rejection cool-off, is asked again. The rows a batch was given up for are reported to the source, whose cool-off
 * keeps them out of the next sweeps; an operator may also retry a failed job through the job queue.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveJobHandler handler = new EnrichmentJobHandler(engine, EnrichmentSettings.defaults());
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class EnrichmentJobHandler implements ReactiveJobHandler {

    /** The engine that runs a batch. */
    private final EnrichmentEngine engine;

    /** How the jobs run. */
    private final JobDefinition jobDefinition;

    /**
     * Creates the handler.
     *
     * @param enrichmentEngine the engine.
     * @param settings         the deadline and the retry schedule.
     */
    public EnrichmentJobHandler(final EnrichmentEngine enrichmentEngine, final EnrichmentSettings settings) {

        this.engine = Objects.requireNonNull(enrichmentEngine, "engine");
        this.jobDefinition = JobDefinition.of(EnrichmentEngine.JOB_KIND)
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

        return ReactorFlow.toFlow(engine.run(job));
    }

    @Override
    public Flow.Publisher<Void> onGiveUp(final Job job, final String reason) {

        return ReactorFlow.toFlow(engine.giveUp(job));
    }
}

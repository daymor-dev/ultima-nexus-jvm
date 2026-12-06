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
import java.util.List;
import java.util.concurrent.Flow;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobQueuePort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * A job queue that keeps what it was offered, so a test can read the jobs back and finish them as a worker would.
 */
final class KeptQueue implements ReactiveJobQueuePort {

    /** The jobs offered, in the state the test left them in. */
    private final List<Job> kept = new ArrayList<>();

    /**
     * Returns how many jobs were offered.
     *
     * @return the count.
     */
    int offered() {

        return kept.size();
    }

    /**
     * Moves every job offered so far to a state, as the workers would.
     *
     * @param state the state.
     */
    void finishAll(final JobState state) {

        kept.replaceAll(job -> new Job(job.id(), job.request(), state, 1, null, Instant.EPOCH, job.enqueuedAt()));
    }

    /**
     * Leaves every job offered so far waiting for its retry, as a worker does after a failed attempt.
     *
     * @param lastError the reason the failed attempt recorded.
     * @param dueAt     when the retry is due.
     */
    void waitForRetry(final String lastError, final Instant dueAt) {

        kept.replaceAll(
            job -> new Job(job.id(), job.request(), JobState.PENDING, 2, lastError, dueAt, job.enqueuedAt()));
    }

    @Override
    public Flow.Publisher<Job> enqueue(final JobRequest request) {

        return ReactorFlow.toFlow(Mono.fromSupplier(() -> {

            final Job job = new Job(Integer.toString(kept.size() + 1), request, JobState.PENDING, 0, null,
                Instant.EPOCH, Instant.EPOCH);

            kept.add(job);
            return job;
        }));
    }

    @Override
    public Flow.Publisher<Job> jobs(final String kind, final String key) {

        return ReactorFlow.toFlow(Flux.fromIterable(List.copyOf(kept)));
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

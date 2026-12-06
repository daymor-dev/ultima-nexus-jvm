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
 * A job queue in memory with the {@code WHILE_ACTIVE} dedupe scope: a key collides only with a job still waitingJobs.
 */
final class FakeQueue implements ReactiveJobQueuePort {

    /** The jobs still waiting, oldest first. */
    private final List<Job> waitingJobs = new ArrayList<>();

    /** Every job ever acceptedJobs. */
    private final List<Job> acceptedJobs = new ArrayList<>();

    List<Job> accepted() {

        return List.copyOf(acceptedJobs);
    }

    List<Job> waiting() {

        return List.copyOf(waitingJobs);
    }

    /**
     * Takes the oldest waiting job off the queue, as a worker claiming it would.
     *
     * @return the job.
     */
    Job take() {

        return waitingJobs.removeFirst();
    }

    /**
     * Moves every accepted job to a state, as the workers and the retention would.
     *
     * @param state      the state.
     * @param finishedAt the instant a job in a finished state ended, its due instant.
     */
    void setAll(final JobState state, final Instant finishedAt) {

        acceptedJobs.replaceAll(job -> new Job(job.id(), job.request(), state, job.attempts(), job.lastError(),
            finishedAt, job.enqueuedAt()));
    }

    /**
     * Moves one accepted job to a state.
     *
     * @param id       the job identifier.
     * @param state    the state.
     * @param attempts how often a worker claimed it.
     */
    void set(final String id, final JobState state, final int attempts) {

        acceptedJobs.replaceAll(job -> {

            if (job.id().equals(id)) {

                return new Job(job.id(), job.request(), state, attempts, job.lastError(), job.dueAt(),
                    job.enqueuedAt());
            }
            return job;
        });
    }

    @Override
    public Flow.Publisher<Job> enqueue(final JobRequest request) {

        return ReactorFlow.toFlow(Mono.fromSupplier(() -> {

            for (final Job existing: waitingJobs) {

                if (request.dedupeKey() != null && request.dedupeKey().equals(existing.request().dedupeKey())) {

                    return existing;
                }
            }

            final Job job = new Job(Integer.toString(acceptedJobs.size()), request, JobState.PENDING, 0, null,
                Instant.EPOCH, Instant.EPOCH);

            waitingJobs.add(job);
            acceptedJobs.add(job);
            return job;
        }));
    }

    @Override
    public Flow.Publisher<Job> jobs(final String kind, final String key) {

        return ReactorFlow.toFlow(Flux.fromIterable(acceptedJobs));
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

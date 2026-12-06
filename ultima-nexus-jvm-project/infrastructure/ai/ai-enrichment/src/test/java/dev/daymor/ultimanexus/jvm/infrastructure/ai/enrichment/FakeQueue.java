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

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.Flow;
import java.util.concurrent.locks.ReentrantLock;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobQueuePort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * A job queue that keeps jobs in memory and collides a dedupe key with a job still waiting or running, like the
 * {@code WHILE_ACTIVE} scope; it is safe to call from several threads.
 */
final class FakeQueue implements ReactiveJobQueuePort {

    /** The jobs in the order they were accepted. */
    private final List<Job> queued = new ArrayList<>();

    /** Guards the jobs, as the store's unique index does. */
    private final ReentrantLock lock = new ReentrantLock();

    List<Job> accepted() {

        lock.lock();

        try {

            return List.copyOf(queued);
        } finally {

            lock.unlock();
        }
    }

    void finishAll() {

        lock.lock();

        try {

            queued.replaceAll(
                job -> new Job(job.id(), job.request(), JobState.SUCCEEDED, 1, null, job.dueAt(), job.enqueuedAt()));
        } finally {

            lock.unlock();
        }
    }

    @Override
    public Flow.Publisher<Job> enqueue(final JobRequest request) {

        return ReactorFlow.toFlow(Mono.fromSupplier(() -> record(request)));
    }

    private Job record(final JobRequest request) {

        lock.lock();

        try {

            for (final Job existing: queued) {

                if (request.dedupeKey() != null
                    && request.dedupeKey().equals(existing.request().dedupeKey())
                    && (existing.state() == JobState.PENDING || existing.state() == JobState.RUNNING)) {

                    return existing;
                }
            }

            final Job job = new Job(Integer.toString(queued.size()), request, JobState.PENDING, 0, null, Instant.EPOCH,
                Instant.EPOCH);

            queued.add(job);
            return job;
        } finally {

            lock.unlock();
        }
    }

    @Override
    public Flow.Publisher<Job> jobs(final String kind, final String key) {

        return ReactorFlow.toFlow(Flux.fromIterable(accepted()));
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

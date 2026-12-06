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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.enrichment;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Flow;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobQueuePort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * A job queue that accepts every job as pending and lists the jobs a test put there.
 */
final class ListedQueue implements ReactiveJobQueuePort {

    /** The jobs listed for every source. */
    private final List<Job> listed = new CopyOnWriteArrayList<>();

    void list(final Job job) {

        listed.add(job);
    }

    @Override
    public Flow.Publisher<Job> enqueue(final JobRequest request) {

        return ReactorFlow
            .toFlow(Mono.just(new Job("1", request, JobState.PENDING, 0, null, Instant.EPOCH, Instant.EPOCH)));
    }

    @Override
    public Flow.Publisher<Job> jobs(final String kind, final String key) {

        return ReactorFlow.toFlow(Flux.fromIterable(listed));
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

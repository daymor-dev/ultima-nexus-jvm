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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.job;

import java.time.Clock;
import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Flow;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobQueuePort;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobStorePort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobTenants;

/**
 * The reactive queue producers and clients call, over a reactive job store.
 *
 * <p>
 * The reactive peer of the blocking queue: a kind no handler declares is
 * refused, signalled as an {@link IllegalArgumentException} rather than
 * recorded as a job nobody will ever run.
 * </p>
 *
 * <p>
 * A job is recorded as the job of the tenant the producer's context carries
 * (or, failing that, its subscribing thread), and a request naming another is
 * refused; reads, retries and cancels answer only that tenant's jobs.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveJobQueuePort queue = new DefaultReactiveJobQueue(store, JobDefinitions.byKind(definitions),
 *     Clock.systemUTC(), JobTenants.of(tenantContext));
 *
 * Flow.Publisher<Job> job = queue.enqueue(JobRequest.of("track.transcode", trackId, fileId));
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveJobWorker
 * @since  0.9.0
 */
public final class DefaultReactiveJobQueue implements ReactiveJobQueuePort {

    /** Records the jobs. */
    private final ReactiveJobStorePort store;

    /** The declared kinds, by name. */
    private final Map<String, JobDefinition> definitions;

    /** Stamps every transition. */
    private final Clock clock;

    /** Reads the producer's tenant. */
    private final ReactiveJobTenants tenants;

    /**
     * Creates the queue.
     *
     * @param store       records the jobs.
     * @param definitions the declared kinds, by name.
     * @param clock       stamps every transition.
     * @param tenants     reads the producer's tenant.
     */
    public DefaultReactiveJobQueue(
        final ReactiveJobStorePort store, final Map<String, JobDefinition> definitions, final Clock clock,
        final JobTenants tenants) {

        this.store = Objects.requireNonNull(store, "store");
        this.definitions = Map.copyOf(definitions);
        this.clock = Objects.requireNonNull(clock, "clock");
        this.tenants = new ReactiveJobTenants(tenants);
    }

    @Override
    public Flow.Publisher<Job> enqueue(final JobRequest request) {

        final JobDefinition definition = definitions.get(request.kind());

        if (definition == null) {

            return ReactorFlow.toFlow(Mono.error(new IllegalArgumentException(
                "No job handler declares the kind '" + request.kind() + "'; declared kinds: " + definitions.keySet())));
        }
        return ReactorFlow.toFlow(Mono
            .deferContextual(context -> ReactorFlow.toMono(store.enqueue(JobTenants.owned(request, tenants.of(context)),
                definition.keyPolicy(), definition.dedupeScope(), clock.instant()))));
    }

    @Override
    public Flow.Publisher<Job> jobs(final String kind, final String key) {

        return ReactorFlow.toFlow(
            Flux.deferContextual(context -> ReactorFlow.toFlux(store.findByKey(tenants.of(context), kind, key))));
    }

    @Override
    public Flow.Publisher<Job> latest(final String kind, final Collection<String> keys) {

        return ReactorFlow.toFlow(Flux
            .deferContextual(context -> ReactorFlow.toFlux(store.findLatestByKeys(tenants.of(context), kind, keys))));
    }

    @Override
    public Flow.Publisher<Job> find(final String id) {

        return ReactorFlow
            .toFlow(Mono.deferContextual(context -> ReactorFlow.toMono(store.find(tenants.of(context), id))));
    }

    @Override
    public Flow.Publisher<Job> retry(final String id) {

        return ReactorFlow.toFlow(Mono.deferContextual(
            context -> ReactorFlow.toMono(store.retryFailed(tenants.of(context), id, clock.instant()))));
    }

    @Override
    public Flow.Publisher<Job> cancel(final String id) {

        return ReactorFlow.toFlow(Mono
            .deferContextual(context -> ReactorFlow.toMono(store.cancel(tenants.of(context), id, clock.instant()))));
    }
}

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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.job;

import java.time.Clock;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobQueuePort;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobStorePort;

/**
 * The blocking queue producers and clients call, over a job store.
 *
 * <p>
 * Refuses a kind no handler declares: a job nobody runs would wait forever
 * with nothing to report, and a misspelt kind is far easier to see at the
 * call that made it than in a queue that never drains.
 * </p>
 *
 * <p>
 * Records each job as the job of the tenant the producer is bound to, and
 * refuses a request naming another; reads, retries and cancels answer only
 * that tenant's jobs.
 * </p>
 *
 * {@snippet :
 *
 * JobQueuePort queue = new DefaultJobQueue(store, JobDefinitions.byKind(definitions), Clock.systemUTC(),
 *     JobTenants.of(tenantContext));
 *
 * Job job = queue.enqueue(JobRequest.of("report.render", reportId, "{}"));
 * }
 *
 * @author Malcolm Rozé
 * @see    JobWorker
 * @since  0.9.0
 */
public final class DefaultJobQueue implements JobQueuePort {

    /** Records the jobs. */
    private final JobStorePort store;

    /** The declared kinds, by name. */
    private final Map<String, JobDefinition> definitions;

    /** Stamps every transition. */
    private final Clock clock;

    /** Reads the producer's tenant. */
    private final JobTenants tenants;

    /**
     * Creates the queue.
     *
     * @param store       records the jobs.
     * @param definitions the declared kinds, by name.
     * @param clock       stamps every transition.
     * @param tenants     reads the producer's tenant.
     */
    public DefaultJobQueue(
        final JobStorePort store, final Map<String, JobDefinition> definitions, final Clock clock,
        final JobTenants tenants) {

        this.store = Objects.requireNonNull(store, "store");
        this.definitions = Map.copyOf(definitions);
        this.clock = Objects.requireNonNull(clock, "clock");
        this.tenants = Objects.requireNonNull(tenants, "tenants");
    }

    @Override
    public Job enqueue(final JobRequest request) {

        final JobDefinition definition = definitionOf(request.kind());
        return store.enqueue(tenants.owned(request), definition.keyPolicy(), definition.dedupeScope(), clock.instant());
    }

    @Override
    public List<Job> jobs(final String kind, final String key) {

        return store.findByKey(tenants.current(), kind, key);
    }

    @Override
    public Map<String, Job> latest(final String kind, final Collection<String> keys) {

        return store.findLatestByKeys(tenants.current(), kind, keys)
            .stream()
            .collect(Collectors.toUnmodifiableMap(Job::key, Function.identity()));
    }

    @Override
    public Optional<Job> find(final String id) {

        return store.find(tenants.current(), id);
    }

    @Override
    public Optional<Job> retry(final String id) {

        return store.retryFailed(tenants.current(), id, clock.instant());
    }

    @Override
    public Optional<Job> cancel(final String id) {

        return store.cancel(tenants.current(), id, clock.instant());
    }

    private JobDefinition definitionOf(final String kind) {

        final JobDefinition definition = definitions.get(kind);

        if (definition == null) {

            throw new IllegalArgumentException(
                "No job handler declares the kind '" + kind + "'; declared kinds: " + definitions.keySet());
        }
        return definition;
    }
}

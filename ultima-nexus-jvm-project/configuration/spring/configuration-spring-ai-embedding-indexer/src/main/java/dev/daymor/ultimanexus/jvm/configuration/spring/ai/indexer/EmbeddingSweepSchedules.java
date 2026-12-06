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

import java.time.Duration;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.SmartInitializingSingleton;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRunDetail;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduledTaskPort;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantPropagation;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer.EmbeddingIndexer;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Registers one fixed-delay sweep schedule per collection, named {@code ai-embedding-sweep:<name>}, so the usual
 * {@code ultima-nexus.schedule.tasks.*} keys retune or disable it and the operator schedule routes list it.
 *
 * <p>
 * Each run reports what it did (batches and rows queued, vectors removed, or why nothing was: nothing pending,
 * paused, quota exhausted) as the detail the schedule routes return and list; a sweep per tenant reports the sum.
 * </p>
 *
 * <p>
 * A schedule runs with no tenant. The sweep of a tenant-scoped source runs once per tenant the application's
 * {@link TenantDirectory} lists, with that tenant carried, so it reads one tenant's rows at a time and never across
 * tenants; without a directory such a source refuses to start rather than never being swept.
 * </p>
 *
 * {@snippet :
 *
 * SmartInitializingSingleton schedules
 *     = new EmbeddingSweepSchedules(indexer, port, Duration.ofMinutes(10), Duration.ofMinutes(1), tenantDirectory);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class EmbeddingSweepSchedules implements SmartInitializingSingleton {

    /** The prefix of every schedule name. */
    public static final String PREFIX = "ai-embedding-sweep:";

    /** The indexer to sweep. */
    private final EmbeddingIndexer indexer;

    /** The scheduler. */
    private final ScheduledTaskPort scheduler;

    /** The pause between two sweeps. */
    private final Duration interval;

    /** The pause before the first sweep. */
    private final Duration initialDelay;

    /** The tenants a tenant-scoped sweep runs once per. */
    private final @Nullable TenantDirectory tenants;

    /**
     * Creates the registrar.
     *
     * @param embeddingIndexer the indexer.
     * @param port             the scheduler.
     * @param sweepInterval    the pause between two sweeps.
     * @param firstDelay       the pause before the first sweep.
     * @param directory        the tenants a tenant-scoped sweep runs once per, {@code null} when the application
     *                         declares none.
     */
    public EmbeddingSweepSchedules(
        final EmbeddingIndexer embeddingIndexer, final ScheduledTaskPort port, final Duration sweepInterval,
        final Duration firstDelay, final @Nullable TenantDirectory directory) {

        this.indexer = embeddingIndexer;
        this.scheduler = port;
        this.interval = sweepInterval;
        this.initialDelay = firstDelay;
        this.tenants = directory;
    }

    @Override
    public void afterSingletonsInstantiated() {

        for (final String name: indexer.names()) {

            final Supplier<Flux<ScheduleRunDetail>> sweep = sweepOf(name);

            scheduler.registerReactive(ScheduleDefinition.fixedDelay(PREFIX + name, interval, initialDelay),
                () -> ReactorFlow.toFlow(sweep.get()));
        }
    }

    // A scheduled run carries no tenant: a tenant-scoped sweep runs once per listed tenant with that tenant carried,
    // one after the other, and a tenant whose sweep fails does not keep the next from running.
    private Supplier<Flux<ScheduleRunDetail>> sweepOf(final String name) {

        if (!indexer.definition(name).orElseThrow().tenantScoped()) {

            return () -> indexer.sweep(name).map(SweepDetails::of).flux();
        }

        final TenantDirectory directory = tenants;

        if (directory == null) {

            throw new IllegalStateException("The sweep of "
                + name
                + " runs once per tenant because an embedding collection is "
                + "tenant-scoped; declare a TenantDirectory bean listing the tenants.");
        }
        return () -> Mono.fromCallable(directory::tenants)
            .subscribeOn(Schedulers.boundedElastic())
            .flatMapMany(Flux::fromIterable)
            .concatMapDelayError(tenant -> indexer.sweep(name)
                .map(SweepDetails::of)
                .contextWrite(context -> context.put(TenantPropagation.CONTEXT_KEY, tenant)));
    }
}

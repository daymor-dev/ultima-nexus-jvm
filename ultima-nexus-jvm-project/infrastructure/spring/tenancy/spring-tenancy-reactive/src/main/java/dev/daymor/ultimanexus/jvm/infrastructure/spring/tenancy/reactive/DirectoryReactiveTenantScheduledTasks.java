/*
 * Copyright (C) 2025 daymor.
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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.reactive;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.Flow;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.ReactiveTenantScheduledTasks;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantPropagation;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Runs a scheduled reactive task once for every tenant of the application's {@link TenantDirectory}.
 *
 * <p>
 * The directory is read when the schedule fires, on a scheduler that may block, so a tenant added since the last run
 * is picked up. Each tenant's run assembles the task's publisher with that tenant bound to the assembling thread and
 * subscribes it with the tenant written into its Reactor context under {@link TenantPropagation#CONTEXT_KEY}, so the
 * statements of the run reach that tenant's rows whichever thread executes them. The runs follow one another; a run
 * that fails is logged and the next tenant still runs, and the failures are raised together, after the last tenant,
 * as one error naming the tenants that failed.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveTenantScheduledTasks tasks = new DirectoryReactiveTenantScheduledTasks(tenantContext, directory);
 *
 * Supplier<Flow.Publisher<?>> eachTenant = tasks.perTenant("invitation-expiry", () -> expireUseCase.invoke(command));
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveTenantScheduledTasks
 * @since  0.9.0
 */
public final class DirectoryReactiveTenantScheduledTasks implements ReactiveTenantScheduledTasks {

    /** The text opening every message about a schedule. */
    private static final String SCHEDULE_PREFIX = "The schedule ";

    /** What the logs say when a tenant's run fails. */
    private static final Logger LOGGER = LoggerFactory.getLogger(DirectoryReactiveTenantScheduledTasks.class);

    /** The thread-confined tenant seam bound while a run is assembled. */
    private final TenantContext tenantContext;

    /** The tenants, {@code null} when the application declares no directory. */
    private final @Nullable TenantDirectory directory;

    /**
     * Creates the per-tenant runner.
     *
     * @param tenantContext the thread-confined tenant seam.
     * @param directory     the tenants, {@code null} when the application declares no directory.
     */
    public DirectoryReactiveTenantScheduledTasks(
        final TenantContext tenantContext, final @Nullable TenantDirectory directory) {

        this.tenantContext = Objects.requireNonNull(tenantContext, "tenantContext");
        this.directory = directory;
    }

    @Override
    public
        Supplier<Flow.Publisher<?>> perTenant(final String schedule, final Supplier<? extends Flow.Publisher<?>> task) {

        Objects.requireNonNull(schedule, "schedule");
        Objects.requireNonNull(task, "task");
        final TenantDirectory tenants = directory;

        if (tenants == null) {

            throw new IllegalStateException(SCHEDULE_PREFIX
                + schedule
                + " acts on a tenant-scoped entity, so it runs once per tenant with that tenant in its context; "
                + "declare a TenantDirectory bean listing the tenants.");
        }
        return () -> ReactorFlow.toFlow(runEach(schedule, task, tenants));
    }

    private Mono<Void> runEach(
        final String schedule, final Supplier<? extends Flow.Publisher<?>> task, final TenantDirectory tenants) {

        return Mono.fromCallable(() -> new LinkedHashSet<>(tenants.tenants()))
            .subscribeOn(Schedulers.boundedElastic())
            .flatMap(listed -> {

                final List<String> failedTenants = new ArrayList<>();
                final List<Throwable> failures = new ArrayList<>();

                return Flux.fromIterable(listed)
                    .concatMap(tenant -> runOne(schedule, task, tenant).onErrorResume(failure -> {

                        failedTenants.add(tenant);
                        failures.add(failure);
                        return Mono.empty();
                    }))
                    .then(Mono.defer(() -> failedWith(schedule, listed.size(), failedTenants, failures)));
            });
    }

    // The isolation boundary between tenants: a tenant's failure is logged and handed on, never dropped.
    private Mono<Void> runOne(
        final String schedule, final Supplier<? extends Flow.Publisher<?>> task, final String tenant) {

        if (tenant.isBlank()) {

            LOGGER.error("{}{} skipped a blank tenant identifier its TenantDirectory listed", SCHEDULE_PREFIX,
                schedule);
            return Mono.error(new IllegalArgumentException("The TenantDirectory listed a blank tenant identifier."));
        }
        return Mono.defer(() -> drained(assembled(task, tenant)))
            .contextWrite(context -> context.put(TenantPropagation.CONTEXT_KEY, tenant))
            .doOnError(
                failure -> LOGGER.error("{}{} failed for tenant {}", SCHEDULE_PREFIX, schedule, tenant, failure));
    }

    // Subscribed through the framework's own bridge, which keeps the context the run writes: a plain Flow adapter
    // would hand the run's statements a context that names no tenant.
    private static <T> Mono<Void> drained(final Flow.Publisher<T> publisher) {

        return ReactorFlow.toFlux(publisher).then();
    }

    // The task assembles its publisher with the tenant bound, as a request does, and gives the previous binding back.
    private Flow.Publisher<?> assembled(final Supplier<? extends Flow.Publisher<?>> task, final String tenant) {

        final Optional<Object> previous = tenantContext.getCurrentTenant();
        tenantContext.set(tenant);

        try {

            return task.get();
        } finally {

            previous.ifPresentOrElse(tenantContext::set, tenantContext::clear);
        }
    }

    private static Mono<Void> failedWith(
        final String schedule, final int listed, final List<String> failedTenants, final List<Throwable> failures) {

        if (failures.isEmpty()) {

            return Mono.empty();
        }
        final IllegalStateException failed = new IllegalStateException(SCHEDULE_PREFIX
            + schedule
            + " failed for "
            + failures.size()
            + " of "
            + listed
            + " tenants: "
            + failedTenants);
        failures.forEach(failed::addSuppressed);
        return Mono.error(failed);
    }
}

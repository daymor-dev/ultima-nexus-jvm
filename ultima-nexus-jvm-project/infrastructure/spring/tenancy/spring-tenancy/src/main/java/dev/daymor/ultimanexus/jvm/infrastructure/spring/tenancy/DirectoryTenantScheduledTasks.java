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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.daymor.ultimanexus.jvm.application.contract.logging.CorrelationKeys;
import dev.daymor.ultimanexus.jvm.application.contract.logging.LoggingContext;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantScheduledTasks;

/**
 * Runs a scheduled task once for every tenant the application's {@link TenantDirectory} lists, with that tenant bound
 * on the thread and in the logging context around its run.
 *
 * <p>
 * The directory is read on every firing and the tenants run one after the other, each listed tenant once. What the
 * thread held before is put back after every run, so a pooled scheduler thread never carries a tenant into its next
 * task. A tenant whose run fails is logged with the tenant and the schedule, and the next tenant still runs; once every
 * tenant had its run, the firing fails with every tenant failure attached, so the scheduler records the run as
 * failed. A blank identifier in the directory is never bound: it counts as a failed tenant rather than a run with no
 * tenant. Each tenant's run is one observation, {@value #OBSERVATION}, tagged with the schedule and the tenant, which
 * the metrics backend turns into a timer per schedule and tenant.
 * </p>
 *
 * {@snippet :
 *
 * TenantScheduledTasks tasks = new DirectoryTenantScheduledTasks(tenantContext, directory, loggingContext, registry);
 * scheduledTaskPort.register(definition, tasks.perTenant("invitation-expiry", () -> useCase.invoke(command)));
 * }
 *
 * @author Malcolm Rozé
 * @see    TenantScheduledTasks
 * @since  0.9.0
 */
public final class DirectoryTenantScheduledTasks implements TenantScheduledTasks {

    /** The name of the observation of one tenant's run. */
    public static final String OBSERVATION = "ultima.nexus.schedule.tenant";

    /** The low-cardinality key naming the schedule. */
    public static final String SCHEDULE_KEY = "schedule.name";

    /** The low-cardinality key naming the tenant. */
    public static final String TENANT_KEY = TenantObservationFilter.TENANT_TAG;

    /** The opening of every failure message. */
    private static final String SCHEDULE_PREFIX = "The schedule ";

    /** The logger of every tenant failure. */
    private static final Logger LOGGER = LoggerFactory.getLogger(DirectoryTenantScheduledTasks.class);

    /** The thread-confined tenant seam. */
    private final TenantContext tenantContext;

    /** The tenants a task runs once per; {@code null} when the application declares none. */
    private final @Nullable TenantDirectory directory;

    /** The logging context the tenant is bound into; {@code null} without the logging runtime. */
    private final @Nullable LoggingContext loggingContext;

    /** The registry every tenant's run is observed in. */
    private final ObservationRegistry observationRegistry;

    /**
     * Creates the per-tenant runner.
     *
     * @param tenantContext       the thread-confined tenant seam.
     * @param directory           the tenants, {@code null} when the application declares no directory.
     * @param loggingContext      the logging context, {@code null} without the logging runtime.
     * @param observationRegistry the registry every tenant's run is observed in.
     */
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP2",
        justification = "The tenant context, the directory, the logging context and the registry are injected "
            + "singleton beans, not encapsulated state.")
    public DirectoryTenantScheduledTasks(
        final TenantContext tenantContext, final @Nullable TenantDirectory directory,
        final @Nullable LoggingContext loggingContext, final ObservationRegistry observationRegistry) {

        this.tenantContext = Objects.requireNonNull(tenantContext, "tenantContext");
        this.directory = directory;
        this.loggingContext = loggingContext;
        this.observationRegistry = Objects.requireNonNull(observationRegistry, "observationRegistry");
    }

    @Override
    public Runnable perTenant(final String schedule, final Runnable task) {

        Objects.requireNonNull(schedule, "schedule");
        Objects.requireNonNull(task, "task");
        final TenantDirectory tenants = directory;

        if (tenants == null) {

            throw new IllegalStateException(SCHEDULE_PREFIX
                + schedule
                + " acts on a tenant-scoped entity, so it runs once per tenant with that tenant bound; declare a "
                + "TenantDirectory bean listing the tenants.");
        }
        return () -> runEach(schedule, task, tenants);
    }

    private void runEach(final String schedule, final Runnable task, final TenantDirectory tenants) {

        final Set<String> listed = new LinkedHashSet<>(tenants.tenants());
        final List<String> failedTenants = new ArrayList<>();
        final List<RuntimeException> failures = new ArrayList<>();

        for (final String tenant: listed) {

            final RuntimeException failure = runOne(schedule, task, tenant);

            if (failure != null) {

                failedTenants.add(tenant);
                failures.add(failure);
            }
        }

        if (!failures.isEmpty()) {

            final IllegalStateException failed = new IllegalStateException(SCHEDULE_PREFIX
                + schedule
                + " failed for "
                + failures.size()
                + " of "
                + listed.size()
                + " tenants: "
                + failedTenants);
            failures.forEach(failed::addSuppressed);
            throw failed;
        }
    }

    // The isolation boundary between tenants: a tenant's failure is logged, observed and rethrown with the others
    // once every tenant had its run, never dropped.
    private @Nullable RuntimeException runOne(final String schedule, final Runnable task, final String tenant) {

        if (tenant.isBlank()) {

            LOGGER.error("The schedule {} skipped a blank tenant identifier its TenantDirectory listed", schedule);
            return new IllegalArgumentException("The TenantDirectory listed a blank tenant identifier.");
        }

        // The tenant stays bound until the observation stops: observation filters, the tenant one included, map the
        // context on stop and read the tenant from the thread.
        try (Bound _ = bind(tenant)) {

            return observed(schedule, task, tenant);
        }
    }

    @SuppressWarnings({
        "checkstyle:IllegalCatch", "PMD.AvoidCatchingGenericException"
    })
    private @Nullable RuntimeException observed(final String schedule, final Runnable task, final String tenant) {

        final Observation observation = Observation.createNotStarted(OBSERVATION, observationRegistry)
            .contextualName("schedule " + schedule)
            .lowCardinalityKeyValue(SCHEDULE_KEY, schedule)
            .lowCardinalityKeyValue(TENANT_KEY, tenant)
            .start();

        try (Observation.Scope _ = observation.openScope()) {

            task.run();
            return null;
        } catch (final RuntimeException failure) {

            LOGGER.error("The schedule {} failed for tenant {}", schedule, tenant, failure);
            observation.error(failure);
            return failure;
        } finally {

            observation.stop();
        }
    }

    private Bound bind(final String tenant) {

        final Optional<Object> previousTenant = tenantContext.getCurrentTenant();
        final LoggingContext logging = loggingContext;

        tenantContext.set(tenant);

        if (logging == null) {

            return () -> previousTenant.ifPresentOrElse(tenantContext::set, tenantContext::clear);
        }
        final @Nullable String previousLogged = logging.get(CorrelationKeys.TENANT_ID);

        logging.bind(CorrelationKeys.TENANT_ID, tenant);
        return () -> {

            previousTenant.ifPresentOrElse(tenantContext::set, tenantContext::clear);
            logging.bind(CorrelationKeys.TENANT_ID, previousLogged);
        };
    }

    /** A bound tenant, put back on {@link #close()}. */
    @FunctionalInterface
    private interface Bound extends AutoCloseable {

        @Override
        void close();
    }
}

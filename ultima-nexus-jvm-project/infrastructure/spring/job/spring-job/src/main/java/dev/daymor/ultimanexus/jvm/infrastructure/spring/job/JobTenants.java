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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.job;

import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;

/**
 * Reads the tenant a job is enqueued under and binds it around the work that runs the job.
 *
 * <p>
 * A queue records the tenant the producer is bound to, never one the producer names, so a producer cannot hand work
 * to another tenant. A worker binds the job's tenant around the handler and its callbacks and puts back what the
 * thread held before, so a pooled thread never carries one job's tenant into the next; a job enqueued with no tenant
 * runs with none, and a tenant-scoped store refuses it. Without the tenancy runtime nothing is recorded, and a job
 * that carries a tenant is refused rather than run where nothing would confine it to that tenant.
 * </p>
 *
 * {@snippet :
 *
 * JobTenants tenants = JobTenants.of(tenantContext);
 *
 * try (JobTenants.Scope _ = tenants.bind(job.tenant())) {
 *
 *     handler.handle(job);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    DefaultJobQueue
 * @see    JobWorker
 * @since  0.9.0
 */
public final class JobTenants {

    /** The instance of an application without the tenancy runtime. */
    private static final JobTenants WITHOUT_TENANCY = new JobTenants(null);

    /** The thread-confined tenant seam; {@code null} without the tenancy runtime. */
    private final @Nullable TenantContext tenantContext;

    private JobTenants(final @Nullable TenantContext context) {

        this.tenantContext = context;
    }

    /**
     * Returns the tenants of an application without the tenancy runtime: no job records a tenant.
     *
     * {@snippet :
     *
     * JobTenants tenants = tenantContexts.getIfAvailable() == null ? JobTenants.none() : JobTenants.of(context);
     * }
     *
     * @return the instance that records and binds nothing.
     */
    public static JobTenants none() {

        return WITHOUT_TENANCY;
    }

    /**
     * Returns the tenants read from and bound into the application's tenant seam.
     *
     * {@snippet :
     *
     * JobTenants tenants = JobTenants.of(tenantContext);
     * }
     *
     * @param  context the thread-confined tenant seam.
     * @return         the instance.
     */
    public static JobTenants of(final TenantContext context) {

        return new JobTenants(Objects.requireNonNull(context, "context"));
    }

    /**
     * Returns the tenant the current thread is bound to.
     *
     * {@snippet :
     *
     * String tenant = tenants.current();
     * }
     *
     * @return the tenant identifier, or {@code null} when none is bound or it renders blank.
     */
    public @Nullable String current() {

        if (tenantContext == null) {

            return null;
        }
        return normalized(tenantContext.getCurrentTenantId());
    }

    /**
     * Returns a request recorded as the job of the tenant the current thread is bound to.
     *
     * {@snippet :
     *
     * Job job = store.enqueue(tenants.owned(request), keyPolicy, dedupeScope, now);
     * }
     *
     * @param  request                  the producer's request.
     * @return                          the request under the producer's tenant.
     * @throws IllegalArgumentException when the request names a tenant other than the producer's own.
     */
    public JobRequest owned(final JobRequest request) {

        return owned(request, current());
    }

    /**
     * Returns a request recorded as the job of a producer's tenant.
     *
     * <p>
     * A request names no tenant, or the producer's own: a producer can never hand work to another tenant, and a
     * producer bound to no tenant cannot name one.
     * </p>
     *
     * {@snippet :
     *
     * JobRequest recorded = JobTenants.owned(request, tenantOfTheReactiveContext);
     * }
     *
     * @param  request                  the producer's request.
     * @param  producer                 the tenant the producer is bound to, or {@code null} for none.
     * @return                          the request under the producer's tenant.
     * @throws IllegalArgumentException when the request names a tenant other than the producer's own.
     */
    public static JobRequest owned(final JobRequest request, final @Nullable String producer) {

        final String named = request.tenant();

        if (named != null && !named.equals(producer)) {

            throw new IllegalArgumentException(
                "A job is recorded under the tenant its producer is bound to; this request names another tenant.");
        }
        return request.underTenant(producer);
    }

    /**
     * Binds a job's tenant on the current thread until the returned scope is closed, which puts back what the thread
     * held before.
     *
     * <p>
     * A {@code null} tenant clears the thread's tenant for the scope, so a job enqueued with none never runs under a
     * tenant the thread happened to hold.
     * </p>
     *
     * {@snippet :
     *
     * try (JobTenants.Scope _ = tenants.bind(job.tenant())) {
     *
     *     handler.handle(job);
     * }
     * }
     *
     * @param  tenant                the job's tenant, or {@code null} for none.
     * @return                       the scope to close when the work is done.
     * @throws IllegalStateException when the job carries a tenant and the application runs without the tenancy
     *                               runtime, which could not confine the work to it.
     */
    public Scope bind(final @Nullable String tenant) {

        final TenantContext context = tenantContext;

        if (context == null) {

            if (tenant != null) {

                throw new IllegalStateException(
                    "A job enqueued under a tenant cannot run without the tenancy runtime, which confines its work to "
                        + "that tenant; enable ultima-nexus.tenancy on every instance that runs jobs.");
            }
            return Scope.NONE;
        }

        final Optional<Object> previous = context.getCurrentTenant();

        if (tenant == null) {

            context.clear();
        } else {

            context.set(tenant);
        }
        return () -> previous.ifPresentOrElse(context::set, context::clear);
    }

    /**
     * Returns a tenant identifier as a job records it: a blank one is no tenant.
     *
     * {@snippet :
     *
     * String tenant = JobTenants.normalized(context.getOrDefault(TenantPropagation.CONTEXT_KEY, null));
     * }
     *
     * @param  tenant the identifier, or {@code null}.
     * @return        the identifier, or {@code null} when it is absent or blank.
     */
    public static @Nullable String normalized(final @Nullable Object tenant) {

        if (tenant == null) {

            return null;
        }

        final String rendered = tenant.toString();

        if (rendered.isBlank()) {

            return null;
        }
        return rendered;
    }

    /**
     * Returns a job's tenant as the store's {@code tenant_id} column holds it: no tenant is the empty string, which no
     * tenant can be, so keys and dedupe keys of the jobs enqueued with none still collide with each other.
     *
     * {@snippet :
     *
     * jdbcClient.sql(JobStatement.FIND.sql()).param("tenant", JobTenants.stored(tenant));
     * }
     *
     * @param  tenant the job's tenant, or {@code null} for none.
     * @return        the column value.
     */
    public static String stored(final @Nullable String tenant) {

        return Objects.requireNonNullElse(normalized(tenant), "");
    }

    /**
     * A bound tenant, put back on {@link #close()}.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @FunctionalInterface
    public interface Scope extends AutoCloseable {

        /** The scope that bound nothing. */
        Scope NONE = () -> {

            // nothing was bound
        };

        @Override
        void close();
    }
}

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

package dev.daymor.ultimanexus.jvm.application.contract.tenancy;

/**
 * Turns a scheduled task over tenant-scoped rows into one run per tenant.
 *
 * <p>
 * A schedule fires with no tenant, and a store that confines rows to a tenant refuses to run without one. A task over
 * tenant-scoped rows, such as the {@code @Schedule} of a bulk action on a {@code @TenantScoped} entity, therefore runs
 * once for every tenant the application's {@link TenantDirectory} lists, with that tenant bound around its run and
 * cleared after it, so it never reads or writes another tenant's rows. A tenant whose run fails does not keep the next
 * one from running; the firing fails once every tenant had its run, naming the tenants that failed.
 * </p>
 *
 * {@snippet :
 *
 * ScheduleDefinition nightly
 *     = ScheduleDefinition.cron("invitation-expiry", "0 0 2 * * *", ZoneId.of("UTC"), Duration.ZERO);
 *
 * scheduledTaskPort.register(nightly,
 *     tenantScheduledTasks.perTenant("invitation-expiry", () -> expireUseCase.invoke(command)));
 * }
 *
 * @author Malcolm Rozé
 * @see    TenantDirectory
 * @since  0.9.0
 */
@FunctionalInterface
public interface TenantScheduledTasks {

    /**
     * Returns the task that runs {@code task} once per listed tenant, with that tenant bound.
     *
     * <p>
     * The tenants are read from the directory on every firing, so a tenant the application adds is picked up by the
     * next run without a restart.
     * </p>
     *
     * {@snippet :
     *
     * Runnable eachTenant = tenantScheduledTasks.perTenant("invitation-expiry", () -> expireUseCase.invoke(command));
     * }
     *
     * @param  schedule              the schedule name, carried in the logs and metrics of every tenant's run.
     * @param  task                  the work one tenant's run performs.
     * @return                       the task to register with the scheduler.
     * @throws IllegalStateException when the application lists no tenants to run the task for, so it fails at startup
     *                               rather than never running.
     */
    Runnable perTenant(String schedule, Runnable task);

    /**
     * Returns the instance of an application without the tenancy runtime, which refuses every per-tenant task with a
     * message naming the schedule and the remedy.
     *
     * {@snippet :
     *
     * TenantScheduledTasks tasks = tenantScheduledTasks.getIfAvailable(TenantScheduledTasks::unavailable);
     * }
     *
     * @return the instance whose {@link #perTenant(String, Runnable)} always throws {@link IllegalStateException}.
     */
    static TenantScheduledTasks unavailable() {

        return (schedule, task) -> {

            throw new IllegalStateException("The schedule "
                + schedule
                + " acts on a tenant-scoped entity, so it runs once per tenant with that tenant bound, but the "
                + "tenancy runtime is not enabled: set ultima-nexus.tenancy.enabled=true and declare a "
                + "TenantDirectory bean listing the tenants.");
        };
    }
}

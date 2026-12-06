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

package dev.daymor.ultimanexus.jvm.application.contract.tenancy;

import java.util.concurrent.Flow;
import java.util.function.Supplier;

/**
 * Runs a scheduled reactive task once for every tenant the application lists, each run carrying its tenant.
 *
 * <p>
 * A schedule fires with no tenant, and a tenant-scoped store refuses to run without one. On the reactive stack the
 * use case a schedule fires answers a publisher, so the task handed to the scheduler is a supplier of publishers: the
 * supplier this contract returns subscribes the task's publisher once per listed tenant, one tenant after the other,
 * with that tenant written into the context of its run, so every statement the run issues reaches that tenant's rows
 * only. A tenant whose run fails does not keep the next from running: the failures are reported together once every
 * tenant had its run. The blocking counterpart is {@link TenantScheduledTasks}.
 * </p>
 *
 * {@snippet :
 *
 * Supplier<Flow.Publisher<?>> eachTenant
 *     = tenantScheduledTasks.perTenant("invitation-expiry", () -> expireUseCase.invoke(command));
 * }
 *
 * @author Malcolm Rozé
 * @see    TenantScheduledTasks
 * @since  0.9.0
 */
@FunctionalInterface
public interface ReactiveTenantScheduledTasks {

    /**
     * Returns the task that runs {@code task} once per listed tenant, with that tenant in the context of its run.
     *
     * <p>
     * The tenants are read from the directory on every firing, so a tenant the application adds is picked up by the
     * next run without a restart.
     * </p>
     *
     * {@snippet :
     *
     * Supplier<Flow.Publisher<?>> eachTenant
     *     = tenantScheduledTasks.perTenant("invitation-expiry", () -> expireUseCase.invoke(command));
     * }
     *
     * @param  schedule              the schedule name, carried in the logs of every tenant's run.
     * @param  task                  the work one tenant's run performs, assembled once per tenant.
     * @return                       the task to register with the scheduler.
     * @throws IllegalStateException when the application lists no tenants to run the task for, so it fails at startup
     *                               rather than never running.
     */
    Supplier<Flow.Publisher<?>> perTenant(String schedule, Supplier<? extends Flow.Publisher<?>> task);

    /**
     * Returns the instance of an application without the tenancy runtime, which refuses every per-tenant task with a
     * message naming the schedule and the remedy.
     *
     * {@snippet :
     *
     * ReactiveTenantScheduledTasks tasks = provider.getIfAvailable(ReactiveTenantScheduledTasks::unavailable);
     * }
     *
     * @return the instance whose {@link #perTenant(String, Supplier)} always throws {@link IllegalStateException}.
     */
    static ReactiveTenantScheduledTasks unavailable() {

        return (schedule, task) -> {

            throw new IllegalStateException("The schedule "
                + schedule
                + " acts on a tenant-scoped entity, so it runs once per tenant with that tenant in its context, but "
                + "the reactive tenancy runtime is not enabled: set ultima-nexus.tenancy.enabled=true on a reactive "
                + "application and declare a TenantDirectory bean listing the tenants.");
        };
    }
}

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

package dev.daymor.ultimanexus.jvm.configuration.spring.tenancy;

import io.micrometer.observation.ObservationRegistry;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.logging.LoggingContext;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.DirectoryTenantRuns;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.ReactiveTenantScheduledTasks;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantRuns;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantScheduledTasks;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.DirectoryTenantScheduledTasks;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.reactive.DirectoryReactiveTenantScheduledTasks;

/**
 * Wires the runner that turns a scheduled task over tenant-scoped rows into one run per tenant.
 *
 * <p>
 * The generated registrar of a {@code @Schedule} on a {@code @TenantScoped} entity hands its task to this runner,
 * which runs it once for every tenant the application's {@link TenantDirectory} bean lists, with that tenant bound.
 * Without a directory the registrar refuses to start, naming the schedule, rather than registering a task that a
 * tenant-scoped store would refuse on every firing. Imported by {@link TenancyAutoConfig}, so it applies only where
 * the tenancy runtime does.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    DirectoryTenantScheduledTasks
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
public class ScheduleTenancyConfig {

    /**
     * Registers the per-tenant runner of scheduled tasks.
     *
     * @param  tenantContext       the per-thread tenant holder.
     * @param  directory           the application's tenants, when it lists them.
     * @param  loggingContext      the logging context the tenant is bound into, when logging is wired.
     * @param  observationRegistry the registry each tenant's run is observed in, when observation is wired.
     * @return                     the runner.
     */
    @Bean
    @ConditionalOnMissingBean
    public TenantScheduledTasks ultimaNexusTenantScheduledTasks(
        final TenantContext tenantContext, final ObjectProvider<TenantDirectory> directory,
        final ObjectProvider<LoggingContext> loggingContext,
        final ObjectProvider<ObservationRegistry> observationRegistry) {

        return new DirectoryTenantScheduledTasks(tenantContext, directory.getIfAvailable(),
            loggingContext.getIfAvailable(), observationRegistry.getIfAvailable(() -> ObservationRegistry.NOOP));
    }

    /**
     * Registers the tenants of the application, each run as itself, for work that must visit every tenant's schema:
     * the reconciliation of stored files and the polling of the background-job queues of a schema-isolated
     * application.
     *
     * @param  directory     the application's tenants.
     * @param  tenantContext the per-thread tenant holder.
     * @return               the runs.
     */
    @Bean
    @ConditionalOnBean(TenantDirectory.class)
    @ConditionalOnMissingBean
    public TenantRuns ultimaNexusTenantRuns(final TenantDirectory directory, final TenantContext tenantContext) {

        return new DirectoryTenantRuns(directory, tenantContext);
    }

    /**
     * Registers the per-tenant runner of the scheduled use cases that answer a publisher, when the reactive tenancy
     * runtime is on the class path.
     *
     * @param  tenantContext the per-thread tenant holder.
     * @param  directory     the application's tenants, when it lists them.
     * @return               the runner.
     */
    @Bean
    @ConditionalOnClass(DirectoryReactiveTenantScheduledTasks.class)
    @ConditionalOnMissingBean
    public ReactiveTenantScheduledTasks ultimaNexusReactiveTenantScheduledTasks(
        final TenantContext tenantContext, final ObjectProvider<TenantDirectory> directory) {

        return new DirectoryReactiveTenantScheduledTasks(tenantContext, directory.getIfAvailable());
    }
}

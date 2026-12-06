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

package dev.daymor.ultimanexus.jvm.configuration.spring.job;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobTenants;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobWorkerSettings;

/**
 * Publishes the worker settings and the job tenants every background-job backend reads.
 *
 * <p>
 * Held apart from the backends' own configurations because both need them: the
 * relational and the reactive wiring each run after this one and contribute
 * only their store, queue and worker. The job tenants read and bind the
 * application's tenant when the tenancy runtime is on, and nothing otherwise.
 * </p>
 *
 * {@snippet lang=properties :
 *
 * ultima-nexus.job.poll-interval=2s
 * }
 *
 * @author Malcolm Rozé
 * @see    JobProperties
 * @since  0.9.0
 */
@AutoConfiguration
@EnableConfigurationProperties(JobProperties.class)
public class JobSupportAutoConfig {

    /**
     * Publishes the worker settings.
     *
     * @param  properties the per-environment values.
     * @return            the settings every worker runs with.
     */
    @Bean
    @ConditionalOnMissingBean(JobWorkerSettings.class)
    public JobWorkerSettings ultimaNexusJobWorkerSettings(final JobProperties properties) {

        return properties.toSettings();
    }

    /**
     * Publishes the job tenants: each job is recorded under its producer's tenant and runs under it.
     *
     * @param  tenantContexts the application's tenant seam, absent without the tenancy runtime.
     * @return                the job tenants.
     */
    @Bean
    @ConditionalOnMissingBean(JobTenants.class)
    public JobTenants ultimaNexusJobTenants(final ObjectProvider<TenantContext> tenantContexts) {

        final TenantContext tenantContext = tenantContexts.getIfAvailable();

        if (tenantContext == null) {

            return JobTenants.none();
        }
        return JobTenants.of(tenantContext);
    }
}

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

package dev.daymor.ultimanexus.jvm.configuration.spring.job.jdbc;

import java.time.Clock;

import javax.sql.DataSource;

import io.micrometer.observation.ObservationRegistry;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnSingleCandidate;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.simple.JdbcClient;

import dev.daymor.ultimanexus.jvm.application.contract.job.JobDefinitions;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobHandler;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobQueuePort;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobStatsPort;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobStorePort;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantRuns;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.DefaultJobQueue;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobTenants;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobWorker;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobWorkerSettings;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.SchemaQueues;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.jdbc.JdbcJobStats;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.jdbc.JdbcJobStore;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.jdbc.JobSchemaInitializer;

/**
 * Publishes the relational background-job queue when the application
 * declares a {@link JobHandler} and defines a data source.
 *
 * <p>
 * An application with no handler gets no table and no worker: the queue is a
 * capability an application opts into by declaring the work it runs, not a
 * table every application carries. The bean conditions are safe only because
 * of the explicit ordering after the data-source configuration — a condition
 * sees the definitions processed so far. The store is built on the data source
 * itself, so an enqueue joins whatever transaction the caller holds on it.
 * </p>
 *
 * {@snippet lang=properties :
 *
 * # An instance that only enqueues, leaving the jobs to other instances:
 * ultima-nexus.job.worker.enabled=false
 * }
 *
 * @author Malcolm Rozé
 * @see    JobWorker
 * @since  0.9.0
 */
@AutoConfiguration(
    after = DataSourceAutoConfiguration.class,
    afterName = "dev.daymor.ultimanexus.jvm.configuration.spring.job.JobSupportAutoConfig")
@ConditionalOnClass({
    JdbcClient.class, DataSource.class
})
@ConditionalOnSingleCandidate(DataSource.class)
@ConditionalOnBean(JobHandler.class)
public class JdbcJobAutoConfig {

    /**
     * Provisions the job table at startup, unless {@code ultima-nexus.job.initialize-schema} is {@code false}
     * because the application's migration chain creates it.
     *
     * @param  dataSource the data source the table lives in.
     * @return            the schema initializer.
     */
    @Bean
    @ConditionalOnProperty(prefix = "ultima-nexus.job", name = "initialize-schema", matchIfMissing = true)
    @ConditionalOnMissingBean(JobSchemaInitializer.class)
    public JobSchemaInitializer ultimaNexusJobSchemaInitializer(final DataSource dataSource) {

        return new JobSchemaInitializer(dataSource);
    }

    /**
     * Publishes the relational job store.
     *
     * @param  dataSource the data source the jobs are kept in.
     * @return            the store.
     */
    @Bean
    @ConditionalOnMissingBean(JobStorePort.class)
    public JobStorePort ultimaNexusJobStore(final DataSource dataSource) {

        return new JdbcJobStore(JdbcClient.create(dataSource));
    }

    /**
     * Publishes the read-only job statistics an operator's queue view reads.
     *
     * @param  dataSource the data source the jobs are kept in.
     * @return            the statistics.
     */
    @Bean
    @ConditionalOnMissingBean(JobStatsPort.class)
    public JobStatsPort ultimaNexusJobStats(final DataSource dataSource) {

        return new JdbcJobStats(JdbcClient.create(dataSource));
    }

    /**
     * Publishes the queue producers and clients call.
     *
     * @param  store    records the jobs.
     * @param  handlers every declared handler, whose kinds the queue accepts.
     * @param  tenants  reads the producer's tenant.
     * @return          the queue.
     */
    @Bean
    @ConditionalOnMissingBean(JobQueuePort.class)
    public JobQueuePort ultimaNexusJobQueue(
        final JobStorePort store, final ObjectProvider<JobHandler> handlers, final JobTenants tenants) {

        return new DefaultJobQueue(store,
            JobDefinitions.byKind(handlers.orderedStream().map(JobHandler::definition).toList()), Clock.systemUTC(),
            tenants);
    }

    /**
     * Publishes the worker running every declared kind.
     *
     * @param  store        records the jobs.
     * @param  handlers     every declared handler.
     * @param  settings     how the worker polls, leases and lets go.
     * @param  observations the registry each attempt is observed in, when
     *                      one is configured.
     * @param  tenants      binds each job's tenant around its handler.
     * @param  environment  tells whether each tenant keeps a queue in a schema of its own.
     * @param  tenantRuns   the application's tenants, which a schema-isolated application's worker polls the queues of.
     * @return              the worker, started with the context.
     */
    @Bean
    @ConditionalOnMissingBean(JobWorker.class)
    @ConditionalOnProperty(prefix = "ultima-nexus.job.worker", name = "enabled", matchIfMissing = true)
    public JobWorker ultimaNexusJobWorker(
        final JobStorePort store, final ObjectProvider<JobHandler> handlers, final JobWorkerSettings settings,
        final ObjectProvider<ObservationRegistry> observations, final JobTenants tenants, final Environment environment,
        final ObjectProvider<TenantRuns> tenantRuns) {

        return new JobWorker(store, handlers.orderedStream().toList(), settings, Clock.systemUTC(),
            observations.getIfAvailable(() -> ObservationRegistry.NOOP), tenants,
            SchemaQueues.of(environment, tenantRuns.getIfAvailable()));
    }
}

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

package dev.daymor.ultimanexus.jvm.configuration.spring.job.r2dbc;

import java.time.Clock;

import io.micrometer.observation.ObservationRegistry;
import io.r2dbc.spi.ConnectionFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnSingleCandidate;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.r2dbc.core.binding.BindMarkersFactory;

import dev.daymor.ultimanexus.jvm.application.contract.job.JobDefinitions;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobHandler;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobQueuePort;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobStatsPort;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobStorePort;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantRuns;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.job.DefaultReactiveJobQueue;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.job.R2dbcJobStats;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.job.R2dbcJobStore;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.job.ReactiveJobSchemaInitializer;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.job.ReactiveJobWorker;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.startup.StartupBlocking;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobTenants;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobWorkerSettings;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.SchemaQueues;

/**
 * Publishes the reactive background-job queue when the application declares
 * a {@link ReactiveJobHandler} and defines an R2DBC connection factory.
 *
 * <p>
 * The reactive peer of the relational wiring, with the same opt-in: no
 * handler, no table and no worker. The store's client is built on the
 * connection factory itself rather than on Spring Data's client, so the
 * configuration needs only the connection factory — ordered after the
 * configuration defining it, since a bean condition sees only the definitions
 * processed so far — and an enqueue still joins the caller's reactive
 * transaction, which is bound to that connection factory.
 * </p>
 *
 * {@snippet lang=properties :
 *
 * # An instance that only enqueues, leaving the jobs to other instances:
 * ultima-nexus.job.worker.enabled=false
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveJobWorker
 * @since  0.9.0
 */
// Ordered by name so this module needs neither spring-boot-r2dbc nor the shared job configuration on its compile
// classpath; the ordering is what makes the bean conditions below see the connection factory and the settings.
@AutoConfiguration(afterName = {
    "org.springframework.boot.r2dbc.autoconfigure.R2dbcAutoConfiguration",
    "dev.daymor.ultimanexus.jvm.configuration.spring.job.JobSupportAutoConfig"
})
@ConditionalOnClass(DatabaseClient.class)
@ConditionalOnSingleCandidate(ConnectionFactory.class)
@ConditionalOnBean(ReactiveJobHandler.class)
public class R2dbcJobAutoConfig {

    /**
     * Provisions the job table over the reactive connection factory, unless
     * {@code ultima-nexus.job.initialize-schema} is {@code false} because the application's migration chain creates it.
     *
     * @param  connectionFactory the application's reactive connection factory.
     * @param  environment       the application's environment, read for the startup timeout.
     * @return                   the schema initializer.
     */
    @Bean
    @ConditionalOnProperty(prefix = "ultima-nexus.job", name = "initialize-schema", matchIfMissing = true)
    @ConditionalOnMissingBean(ReactiveJobSchemaInitializer.class)
    public ReactiveJobSchemaInitializer ultimaNexusReactiveJobSchemaInitializer(
        final ConnectionFactory connectionFactory, final Environment environment) {

        return new ReactiveJobSchemaInitializer(connectionFactory, StartupBlocking.from(environment));
    }

    /**
     * Publishes the reactive job store.
     *
     * <p>
     * The client is given PostgreSQL's {@code $n} bind markers rather than
     * left to detect them: the job statements are PostgreSQL's, and detecting
     * the dialect would open a connection while the context is still being
     * built.
     * </p>
     *
     * @param  connectionFactory the connection factory the jobs are kept
     *                           through.
     * @return                   the store.
     */
    @Bean
    @ConditionalOnMissingBean(ReactiveJobStorePort.class)
    public ReactiveJobStorePort ultimaNexusReactiveJobStore(final ConnectionFactory connectionFactory) {

        return new R2dbcJobStore(client(connectionFactory));
    }

    /**
     * Publishes the read-only job statistics an operator's queue view reads.
     *
     * @param  connectionFactory the connection factory the jobs are kept
     *                           through.
     * @return                   the statistics.
     */
    @Bean
    @ConditionalOnMissingBean(ReactiveJobStatsPort.class)
    public ReactiveJobStatsPort ultimaNexusReactiveJobStats(final ConnectionFactory connectionFactory) {

        return new R2dbcJobStats(client(connectionFactory));
    }

    private static DatabaseClient client(final ConnectionFactory connectionFactory) {

        return DatabaseClient.builder()
            .connectionFactory(connectionFactory)
            .bindMarkers(BindMarkersFactory.indexed("$", 1))
            .build();
    }

    /**
     * Publishes the reactive queue producers and clients call.
     *
     * @param  store    records the jobs.
     * @param  handlers every declared handler, whose kinds the queue accepts.
     * @param  tenants  reads the producer's tenant.
     * @return          the queue.
     */
    @Bean
    @ConditionalOnMissingBean(ReactiveJobQueuePort.class)
    public ReactiveJobQueuePort ultimaNexusReactiveJobQueue(
        final ReactiveJobStorePort store, final ObjectProvider<ReactiveJobHandler> handlers, final JobTenants tenants) {

        return new DefaultReactiveJobQueue(store,
            JobDefinitions.byKind(handlers.orderedStream().map(ReactiveJobHandler::definition).toList()),
            Clock.systemUTC(), tenants);
    }

    /**
     * Publishes the reactive worker running every declared kind.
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
    @ConditionalOnMissingBean(ReactiveJobWorker.class)
    @ConditionalOnProperty(prefix = "ultima-nexus.job.worker", name = "enabled", matchIfMissing = true)
    public ReactiveJobWorker ultimaNexusReactiveJobWorker(
        final ReactiveJobStorePort store, final ObjectProvider<ReactiveJobHandler> handlers,
        final JobWorkerSettings settings, final ObjectProvider<ObservationRegistry> observations,
        final JobTenants tenants, final Environment environment, final ObjectProvider<TenantRuns> tenantRuns) {

        return new ReactiveJobWorker(store, handlers.orderedStream().toList(), settings, Clock.systemUTC(),
            observations.getIfAvailable(() -> ObservationRegistry.NOOP), tenants,
            SchemaQueues.of(environment, tenantRuns.getIfAvailable()));
    }
}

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

import java.time.Clock;
import java.util.List;

import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveVectorCatalogPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveVectorStorePort;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingSource;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobQueuePort;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduledTaskPort;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantDirectory;
import dev.daymor.ultimanexus.jvm.configuration.spring.job.LazyJobQueue;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer.EmbeddingBudget;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer.EmbeddingIndexObserver;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer.EmbeddingIndexer;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer.EmbeddingJobHandler;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer.IndexAllowance;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer.QuotaEmbeddingBudget;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.AiQuotaGovernor;

/**
 * Wires the embedding indexer when {@code ultima-nexus.ai.embedding-indexer.enabled=true}.
 *
 * <p>
 * It needs an {@link EmbeddingSource} bean and the reactive vector store and its catalog (the R2DBC pgvector store);
 * without any of them nothing is wired. The store is injected by its interface, so it embeds through the embedding
 * port the pgvector configuration chose, which the quota governor wraps when the quota is on. The sweep schedules
 * exist only with a {@link ScheduledTaskPort}, and the operator routes only when
 * {@code ultima-nexus.ai.embedding-indexer.admin.role} names a role. Every bean is replaceable.
 * </p>
 *
 * <p>
 * The batch-job handler registered here is what starts the reactive job queue, which opens only for an application
 * declaring a handler: this configuration is therefore ordered before the queue's, and the indexer resolves the queue
 * on first use rather than requiring it here, so an application without job handlers of its own still gets one.
 * </p>
 *
 * {@snippet lang=properties :
 * # application.properties
 * ultima-nexus.ai.embedding-indexer.enabled=true
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@AutoConfiguration(afterName = {
    "dev.daymor.ultimanexus.jvm.configuration.spring.ai.pgvector.PgVectorAutoConfig",
    "dev.daymor.ultimanexus.jvm.configuration.spring.ai.AiAutoConfig",
    "dev.daymor.ultimanexus.jvm.configuration.spring.ai.AiReactiveAutoConfig",
    "dev.daymor.ultimanexus.jvm.configuration.spring.ai.quota.AiQuotaAutoConfig",
    "dev.daymor.ultimanexus.jvm.configuration.spring.schedule.ScheduleAutoConfig"
}, beforeName = "dev.daymor.ultimanexus.jvm.configuration.spring.job.r2dbc.R2dbcJobAutoConfig")
@ConditionalOnProperty(prefix = "ultima-nexus.ai.embedding-indexer", name = "enabled", havingValue = "true")
@ConditionalOnBean({
    EmbeddingSource.class, ReactiveVectorStorePort.class, ReactiveVectorCatalogPort.class
})
@EnableConfigurationProperties(AiEmbeddingIndexerProperties.class)
@Import({
    EmbeddingAdminRoutes.class, EmbeddingReprocessConfiguration.class
})
public class AiEmbeddingIndexerAutoConfig {

    /**
     * Registers the budget read from the quota governor's embedding model, when the quota is enabled.
     *
     * @param  governor   the governor.
     * @param  properties the settings.
     * @return            the budget.
     */
    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnBean(AiQuotaGovernor.class)
    public EmbeddingBudget ultimaNexusEmbeddingQuotaBudget(
        final AiQuotaGovernor governor, final AiEmbeddingIndexerProperties properties) {

        return new QuotaEmbeddingBudget(governor, properties.reserveRequests());
    }

    /**
     * Registers the budget of an application without the quota governor: only the batches per run of each collection
     * bound a sweep.
     *
     * @return the budget.
     */
    @Bean
    @ConditionalOnMissingBean
    public EmbeddingBudget ultimaNexusEmbeddingOpenBudget() {

        return () -> Mono.just(IndexAllowance.unlimited());
    }

    /**
     * Registers the indexer.
     *
     * @param  sources the declared collections.
     * @param  store   the vector store.
     * @param  catalog the catalog of the vector store.
     * @param  queue   the job queue, resolved on first use.
     * @param  budget  what the quota leaves a sweep.
     * @param  clock   the application clock, if any.
     * @param  metrics the observer, if any.
     * @return         the indexer.
     */
    @Bean
    @ConditionalOnMissingBean
    public EmbeddingIndexer ultimaNexusEmbeddingIndexer(
        final List<EmbeddingSource<?>> sources, final ReactiveVectorStorePort store,
        final ReactiveVectorCatalogPort catalog, final ObjectProvider<ReactiveJobQueuePort> queue,
        final EmbeddingBudget budget, final ObjectProvider<Clock> clock,
        final ObjectProvider<EmbeddingIndexObserver> metrics) {

        return new EmbeddingIndexer(sources, store, catalog, new LazyJobQueue(queue), budget,
            clock.getIfAvailable(Clock::systemUTC), metrics.getIfAvailable(() -> EmbeddingIndexObserver.NONE));
    }

    /**
     * Registers the handler of the batch jobs.
     *
     * @param  indexer    the indexer.
     * @param  properties the settings.
     * @return            the handler.
     */
    @Bean
    @ConditionalOnMissingBean
    public EmbeddingJobHandler ultimaNexusEmbeddingJobHandler(
        final EmbeddingIndexer indexer, final AiEmbeddingIndexerProperties properties) {

        return new EmbeddingJobHandler(indexer, properties.toSettings());
    }

    /**
     * Registers the sweep schedules.
     *
     * @param  indexer    the indexer.
     * @param  port       the scheduler.
     * @param  properties the settings.
     * @param  tenants    the tenants a tenant-scoped sweep runs once per, when the application lists them.
     * @return            the registrar.
     */
    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnBean(ScheduledTaskPort.class)
    public EmbeddingSweepSchedules ultimaNexusEmbeddingSweepSchedules(
        final EmbeddingIndexer indexer, final ScheduledTaskPort port, final AiEmbeddingIndexerProperties properties,
        final ObjectProvider<TenantDirectory> tenants) {

        return new EmbeddingSweepSchedules(indexer, port, properties.sweep().interval(),
            properties.sweep().initialDelay(), tenants.getIfAvailable());
    }

    /**
     * Names the work the embedding sweep schedules queued, for the schedule routes.
     *
     * @return the follower.
     */
    @Bean
    @ConditionalOnMissingBean
    public EmbeddingSweepFollower ultimaNexusEmbeddingSweepFollower() {

        return new EmbeddingSweepFollower();
    }

    /**
     * The counters, present only with Micrometer.
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(MeterRegistry.class)
    @ConditionalOnBean(MeterRegistry.class)
    static class MetricsConfiguration {

        /**
         * Registers the observer.
         *
         * @param  registry the registry.
         * @return          the observer.
         */
        @Bean
        @ConditionalOnMissingBean
        EmbeddingIndexObserver ultimaNexusEmbeddingIndexObserver(final MeterRegistry registry) {

            return new MicrometerEmbeddingIndexObserver(registry);
        }
    }
}

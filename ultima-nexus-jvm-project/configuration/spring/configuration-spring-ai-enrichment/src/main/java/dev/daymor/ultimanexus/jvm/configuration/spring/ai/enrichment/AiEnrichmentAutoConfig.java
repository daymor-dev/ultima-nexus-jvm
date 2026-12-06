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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.enrichment;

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

import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveAiStructuredPort;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentSource;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.ReactiveEnrichmentQueuePort;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.ReactiveEnrichmentReprocessPort;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobQueuePort;
import dev.daymor.ultimanexus.jvm.configuration.spring.job.LazyJobQueue;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment.Allowance;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment.BatchBudget;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment.EngineEnrichmentQueue;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment.EngineEnrichmentReprocess;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment.EnrichmentEngine;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment.EnrichmentJobHandler;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment.EnrichmentObserver;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment.QuotaBatchBudget;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.AiQuotaGovernor;

/**
 * Wires the background AI enrichment when {@code ultima-nexus.ai.enrichment.enabled=true}.
 *
 * <p>
 * It needs an {@link EnrichmentSource} bean and the reactive structured AI port; without either nothing is wired. The
 * reactive port is usually registered by an auto-configuration of its own (the framework's
 * AI wiring builds it from the blocking ports), so this one is ordered after it. The AI port is injected by its
 * interface, so the quota governor's wrapper stays in the path.
 * The sweep schedules exist only with a
 * {@link dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduledTaskPort}, the trigger listener only when
 * the application
 * declares an {@link dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentTrigger}, and the operator
 * routes only when
 * {@code ultima-nexus.ai.enrichment.admin.role} names a role. The {@link ReactiveEnrichmentQueuePort} application code
 * enqueues rows with, and the {@link ReactiveEnrichmentReprocessPort} it asks to redo rows with, are always registered
 * with the engine. Every bean is replaceable.
 * </p>
 *
 * <p>
 * The batch-job handler registered here is what starts the reactive job queue, which opens only for an application
 * declaring a handler: this configuration is therefore ordered before the queue's, and the engine resolves the queue
 * on first use rather than requiring it here, so an application without job handlers of its own still gets one.
 * </p>
 *
 * {@snippet lang=properties :
 * # application.properties
 * ultima-nexus.ai.enrichment.enabled=true
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@AutoConfiguration(afterName = {
    "dev.daymor.ultimanexus.jvm.configuration.spring.ai.AiAutoConfig",
    "dev.daymor.ultimanexus.jvm.configuration.spring.ai.AiReactiveAutoConfig",
    "dev.daymor.ultimanexus.jvm.configuration.spring.ai.quota.AiQuotaAutoConfig",
    "dev.daymor.ultimanexus.jvm.configuration.spring.schedule.ScheduleAutoConfig"
}, beforeName = "dev.daymor.ultimanexus.jvm.configuration.spring.job.r2dbc.R2dbcJobAutoConfig")
@ConditionalOnProperty(prefix = "ultima-nexus.ai.enrichment", name = "enabled", havingValue = "true")
@ConditionalOnBean({
    EnrichmentSource.class, ReactiveAiStructuredPort.class
})
@EnableConfigurationProperties(AiEnrichmentProperties.class)
@Import({
    EnrichmentSweepConfiguration.class, EnrichmentTriggerConfiguration.class, EnrichmentAdminRoutes.class
})
public class AiEnrichmentAutoConfig {

    /**
     * Registers the budget read from the quota governor, when the quota is enabled.
     *
     * @param  governor   the governor.
     * @param  properties the settings.
     * @return            the budget.
     */
    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnBean(AiQuotaGovernor.class)
    public BatchBudget ultimaNexusEnrichmentQuotaBudget(
        final AiQuotaGovernor governor, final AiEnrichmentProperties properties) {

        return new QuotaBatchBudget(governor, properties.reserveRequests());
    }

    /**
     * Registers the budget of an application without the quota governor: no limit of its own, only the batches per
     * run of each source.
     *
     * @return the budget.
     */
    @Bean
    @ConditionalOnMissingBean
    public BatchBudget ultimaNexusEnrichmentOpenBudget() {

        return () -> Mono.just(Allowance.unlimited());
    }

    /**
     * Registers the engine.
     *
     * @param  sources the declared sources.
     * @param  ai      the structured AI port, governed when the quota is enabled.
     * @param  queue   the job queue, resolved on first use.
     * @param  budget  what the quota leaves a sweep.
     * @param  clock   the application clock, if any.
     * @param  metrics the observer, if any.
     * @return         the engine.
     */
    @Bean
    @ConditionalOnMissingBean
    public EnrichmentEngine ultimaNexusEnrichmentEngine(
        final List<EnrichmentSource<?, ?, ?, ?>> sources, final ReactiveAiStructuredPort ai,
        final ObjectProvider<ReactiveJobQueuePort> queue, final BatchBudget budget, final ObjectProvider<Clock> clock,
        final ObjectProvider<EnrichmentObserver> metrics) {

        return new EnrichmentEngine(sources, ai, new LazyJobQueue(queue), budget,
            clock.getIfAvailable(Clock::systemUTC), metrics.getIfAvailable(() -> EnrichmentObserver.NONE));
    }

    /**
     * Registers the handler of the batch jobs.
     *
     * @param  engine     the engine.
     * @param  properties the settings.
     * @return            the handler.
     */
    @Bean
    @ConditionalOnMissingBean
    public EnrichmentJobHandler ultimaNexusEnrichmentJobHandler(
        final EnrichmentEngine engine, final AiEnrichmentProperties properties) {

        return new EnrichmentJobHandler(engine, properties.toSettings());
    }

    /**
     * Registers the port application code enqueues rows with.
     *
     * @param  engine the engine.
     * @return        the port.
     */
    @Bean
    @ConditionalOnMissingBean
    public ReactiveEnrichmentQueuePort ultimaNexusEnrichmentQueue(final EnrichmentEngine engine) {

        return new EngineEnrichmentQueue(engine);
    }

    /**
     * Registers the port application code asks to redo rows that already have a value.
     *
     * @param  engine the engine.
     * @return        the port.
     */
    @Bean
    @ConditionalOnMissingBean
    public ReactiveEnrichmentReprocessPort ultimaNexusEnrichmentReprocess(final EnrichmentEngine engine) {

        return new EngineEnrichmentReprocess(engine);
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
        EnrichmentObserver ultimaNexusEnrichmentObserver(final MeterRegistry registry) {

            return new MicrometerEnrichmentObserver(registry);
        }
    }
}

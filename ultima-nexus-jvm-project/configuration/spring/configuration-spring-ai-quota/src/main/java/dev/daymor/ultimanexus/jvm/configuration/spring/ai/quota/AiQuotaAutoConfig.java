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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.quota;

import java.time.Clock;

import io.r2dbc.spi.ConnectionFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnSingleCandidate;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.r2dbc.core.DatabaseClient;

import dev.daymor.ultimanexus.jvm.application.contract.job.JobHandler;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.AiFallback;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.AiQuotaGovernor;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.AiUsageLedger;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.GovernedCalls;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.InMemoryAiUsageLedger;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.aiquota.AiUsageSchemaInitializer;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.aiquota.R2dbcAiUsageLedger;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.startup.StartupBlocking;

/**
 * Wires the AI quota governor when {@code ultima-nexus.ai.quota.enabled=true}.
 *
 * <p>
 * Publishes the {@link AiQuotaGovernor} (its {@code status()} is the quota status an application exposes), the
 * ledger (R2DBC when the application has a connection factory, otherwise in memory), an optional {@link AiFallback}
 * and the post-processor that governs the application's AI port beans. Every bean is replaceable: declare your own
 * {@link AiUsageLedger}, for instance a JDBC one, and the default steps aside.
 * </p>
 *
 * {@snippet lang=properties :
 * # application.properties
 * ultima-nexus.ai.quota.enabled=true
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@AutoConfiguration(afterName = "org.springframework.boot.r2dbc.autoconfigure.R2dbcAutoConfiguration")
@ConditionalOnProperty(prefix = "ultima-nexus.ai.quota", name = "enabled", havingValue = "true")
@EnableConfigurationProperties(AiQuotaProperties.class)
public class AiQuotaAutoConfig {

    /**
     * Registers the processor that governs the AI port beans.
     *
     * @param  calls the lazily resolved runner.
     * @return       the processor.
     */
    @Bean
    static BeanPostProcessor ultimaNexusGovernedAiPorts(final ObjectProvider<GovernedCalls> calls) {

        return new GovernedPortsPostProcessor(calls);
    }

    /**
     * Registers the governor.
     *
     * @param  properties the settings.
     * @param  ledger     the persistent counters.
     * @param  clock      the application clock, if any; UTC system time otherwise.
     * @return            the governor.
     */
    @Bean
    @ConditionalOnMissingBean
    public AiQuotaGovernor ultimaNexusAiQuotaGovernor(
        final AiQuotaProperties properties, final AiUsageLedger ledger, final ObjectProvider<Clock> clock) {

        return new AiQuotaGovernor(properties.toPolicy(), ledger, clock.getIfAvailable(Clock::systemUTC));
    }

    /**
     * Registers the runner the governed ports share.
     *
     * @param  governor the governor.
     * @param  fallback the non-AI path, if the application declares one.
     * @return          the runner.
     */
    @Bean
    @ConditionalOnMissingBean
    public GovernedCalls ultimaNexusGovernedCalls(
        final AiQuotaGovernor governor, final ObjectProvider<AiFallback> fallback) {

        return new GovernedCalls(governor, fallback.getIfAvailable(AiFallback::none));
    }

    /**
     * Registers the in-memory ledger when nothing persistent was registered. The nested R2DBC configuration is
     * registered before this method of the enclosing class, so its ledger wins when it applies.
     *
     * @return the ledger.
     */
    @Bean
    @ConditionalOnMissingBean(AiUsageLedger.class)
    AiUsageLedger ultimaNexusInMemoryAiUsageLedger() {

        return new InMemoryAiUsageLedger();
    }

    /**
     * The bridge from a refused AI call to a job retry, present only with the job contract.
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(JobHandler.class)
    static final class JobRetryConfiguration {

        private JobRetryConfiguration() {

            // Only its static bean method is used
        }

        /**
         * Registers the processor that makes job handlers retry at the instant the quota opens.
         *
         * @return the processor.
         */
        @Bean
        static BeanPostProcessor ultimaNexusQuotaJobRetries() {

            return new QuotaRetryJobHandlers();
        }
    }

    /**
     * The R2DBC ledger and its table.
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass({
        DatabaseClient.class, R2dbcAiUsageLedger.class
    })
    @ConditionalOnSingleCandidate(ConnectionFactory.class)
    static class R2dbcLedgerConfiguration {

        /**
         * Provisions the usage table at startup, unless {@code ultima-nexus.ai.quota.initialize-schema} is
         * {@code false}, because the application's migration chain creates it.
         *
         * @param  connectionFactory the application's connection factory.
         * @param  environment       the application's environment, read for the startup timeout.
         * @return                   the initializer.
         */
        @Bean
        @ConditionalOnProperty(prefix = "ultima-nexus.ai.quota", name = "initialize-schema", matchIfMissing = true)
        @ConditionalOnMissingBean
        AiUsageSchemaInitializer ultimaNexusAiUsageSchemaInitializer(
            final ConnectionFactory connectionFactory, final Environment environment) {

            return new AiUsageSchemaInitializer(connectionFactory, StartupBlocking.from(environment));
        }

        /**
         * Registers the persistent ledger.
         *
         * @param  connectionFactory the application's connection factory.
         * @return                   the ledger.
         */
        @Bean
        @ConditionalOnMissingBean(AiUsageLedger.class)
        AiUsageLedger ultimaNexusAiUsageLedger(final ConnectionFactory connectionFactory) {

            return new R2dbcAiUsageLedger(DatabaseClient.create(connectionFactory));
        }
    }
}

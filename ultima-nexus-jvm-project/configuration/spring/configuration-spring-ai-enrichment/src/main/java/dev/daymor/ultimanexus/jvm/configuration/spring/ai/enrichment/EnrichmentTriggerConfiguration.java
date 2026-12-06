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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.enrichment;

import java.util.List;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentTrigger;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment.EnrichmentEngine;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobTenants;

/**
 * The trigger listener, present only when the application declares a trigger: without one, rows wait for the sweep.
 *
 * <p>
 * Imported by {@link AiEnrichmentAutoConfig}, so it applies only where the enrichment does.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnClass(name = "org.springframework.transaction.event.TransactionalEventListener")
@ConditionalOnBean(EnrichmentTrigger.class)
class EnrichmentTriggerConfiguration {

    /**
     * Registers the listener.
     *
     * @param  engine   the engine.
     * @param  triggers the declared triggers.
     * @param  tenants  reads the tenant that wrote a row.
     * @return          the listener.
     */
    @Bean
    @ConditionalOnMissingBean
    EnrichmentTriggerListener ultimaNexusEnrichmentTriggerListener(
        final EnrichmentEngine engine, final List<EnrichmentTrigger<?>> triggers,
        final ObjectProvider<JobTenants> tenants) {

        return new EnrichmentTriggerListener(engine, triggers, tenants.getIfAvailable(JobTenants::none));
    }
}

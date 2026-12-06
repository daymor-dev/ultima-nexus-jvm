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

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduledTaskPort;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantDirectory;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment.EnrichmentEngine;

/**
 * The sweep schedules, present only with a scheduler: one per source, once per listed tenant for a tenant-scoped one.
 *
 * <p>
 * Imported by {@link AiEnrichmentAutoConfig}, so it applies only where the enrichment does.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnBean(ScheduledTaskPort.class)
class EnrichmentSweepConfiguration {

    /**
     * Registers the sweep schedules.
     *
     * @param  engine     the engine.
     * @param  port       the scheduler.
     * @param  properties the settings.
     * @param  tenants    the tenants a tenant-scoped sweep runs once per, when the application lists them.
     * @return            the registrar.
     */
    @Bean
    @ConditionalOnMissingBean
    EnrichmentSweepSchedules ultimaNexusEnrichmentSweepSchedules(
        final EnrichmentEngine engine, final ScheduledTaskPort port, final AiEnrichmentProperties properties,
        final ObjectProvider<TenantDirectory> tenants) {

        return new EnrichmentSweepSchedules(engine, port, properties.sweep().interval(),
            properties.sweep().initialDelay(), tenants.getIfAvailable());
    }
}

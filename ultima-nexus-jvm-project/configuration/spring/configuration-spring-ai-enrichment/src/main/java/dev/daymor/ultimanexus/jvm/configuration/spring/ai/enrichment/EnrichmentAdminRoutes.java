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

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.configuration.spring.admin.RunRoutes;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment.EnrichmentEngine;

/**
 * The operator routes of the enrichment, one controller per web stack, each present only when
 * {@code ultima-nexus.ai.enrichment.admin.role} names a role. Imported by {@link AiEnrichmentAutoConfig}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
class EnrichmentAdminRoutes {

    /**
     * Registers the follower that names the batches a sweep schedule's run queued.
     *
     * @return the follower.
     */
    @Bean
    @ConditionalOnMissingBean
    EnrichmentRunFollower ultimaNexusEnrichmentRunFollower() {

        return new EnrichmentRunFollower();
    }

    private static RunRoutes runsOf(final ObjectProvider<RunRoutes> runs) {

        return runs.getIfAvailable(() -> new RunRoutes(Clock.systemUTC(), EnrichmentAdmin.DEFAULT_RETENTION));
    }

    /**
     * The operator routes (list, run now, enqueue, reprocess) on the blocking stack, present only when a role is
     * configured.
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    @ConditionalOnClass(name = "org.springframework.security.core.Authentication")
    @ConditionalOnProperty(prefix = "ultima-nexus.ai.enrichment.admin", name = "role")
    static class ServletAdminRoutesConfiguration {

        /**
         * Registers the route.
         *
         * @param  engine     the engine.
         * @param  properties the settings.
         * @param  runs       the rules every route that starts or follows a run shares.
         * @return            the controller.
         */
        @Bean
        @ConditionalOnMissingBean
        ServletEnrichmentAdminController ultimaNexusServletEnrichmentAdminController(
            final EnrichmentEngine engine, final AiEnrichmentProperties properties,
            final ObjectProvider<RunRoutes> runs) {

            return new ServletEnrichmentAdminController(engine, properties, runsOf(runs));
        }
    }

    /**
     * The operator routes (list, run now, enqueue, reprocess) on the reactive stack, present only when a role is
     * configured.
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
    @ConditionalOnClass(name = "org.springframework.security.core.Authentication")
    @ConditionalOnProperty(prefix = "ultima-nexus.ai.enrichment.admin", name = "role")
    static class AdminRoutesConfiguration {

        /**
         * Registers the route.
         *
         * @param  engine     the engine.
         * @param  properties the settings.
         * @param  runs       the rules every route that starts or follows a run shares.
         * @return            the controller.
         */
        @Bean
        @ConditionalOnMissingBean
        EnrichmentAdminController ultimaNexusEnrichmentAdminController(
            final EnrichmentEngine engine, final AiEnrichmentProperties properties,
            final ObjectProvider<RunRoutes> runs) {

            return new EnrichmentAdminController(engine, properties, runsOf(runs));
        }
    }
}

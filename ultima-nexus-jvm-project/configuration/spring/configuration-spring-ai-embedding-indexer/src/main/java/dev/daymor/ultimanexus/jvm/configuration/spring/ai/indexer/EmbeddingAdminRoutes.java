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

import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.configuration.spring.admin.RunRoutes;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer.EmbeddingIndexer;

/**
 * The operator routes of the embedding indexer, one controller per web stack, each present only when
 * {@code ultima-nexus.ai.embedding-indexer.admin.role} names a role. Imported by {@link AiEmbeddingIndexerAutoConfig}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
class EmbeddingAdminRoutes {

    /**
     * The operator routes on the blocking stack, present only when a role is configured.
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    @ConditionalOnClass(name = "org.springframework.security.core.Authentication")
    @ConditionalOnProperty(prefix = "ultima-nexus.ai.embedding-indexer.admin", name = "role")
    static class ServletAdminRoutesConfiguration {

        /**
         * Registers the routes.
         *
         * @param  indexer    the indexer.
         * @param  properties the settings.
         * @param  runs       the rules of the routes that start and follow a run.
         * @return            the controller.
         */
        @Bean
        @ConditionalOnMissingBean
        ServletEmbeddingAdminController ultimaNexusServletEmbeddingAdminController(
            final EmbeddingIndexer indexer, final AiEmbeddingIndexerProperties properties, final RunRoutes runs) {

            return new ServletEmbeddingAdminController(indexer, properties, runs);
        }
    }

    /**
     * The operator routes on the reactive stack, present only when a role is configured.
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
    @ConditionalOnClass(name = "org.springframework.security.core.Authentication")
    @ConditionalOnProperty(prefix = "ultima-nexus.ai.embedding-indexer.admin", name = "role")
    static class AdminRoutesConfiguration {

        /**
         * Registers the routes.
         *
         * @param  indexer    the indexer.
         * @param  properties the settings.
         * @param  runs       the rules of the routes that start and follow a run.
         * @return            the controller.
         */
        @Bean
        @ConditionalOnMissingBean
        EmbeddingAdminController ultimaNexusEmbeddingAdminController(
            final EmbeddingIndexer indexer, final AiEmbeddingIndexerProperties properties, final RunRoutes runs) {

            return new EmbeddingAdminController(indexer, properties, runs);
        }
    }
}

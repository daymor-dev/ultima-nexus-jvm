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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.semanticsearch;

import java.util.Map;

import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;

import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveVectorCatalogPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveVectorSearchPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorCatalogPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorSearchPort;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.configuration.spring.ai.pgvector.PgVectorEmbeddingProperties;
import dev.daymor.ultimanexus.jvm.configuration.spring.ai.pgvector.PgVectorEmbeddings;
import dev.daymor.ultimanexus.jvm.configuration.spring.ai.pgvector.PgVectorProperties;

/**
 * Publishes the semantic-search endpoint when {@code ultima-nexus.ai.semantic-search.enabled=true} and the pgvector
 * store is enabled.
 *
 * <p>
 * The endpoint embeds through the very embedding port the pgvector store uses (so the quota governor counts a search
 * once), ranks through the store's reactive or, for a JDBC application, blocking vector port, and serves every
 * {@link SemanticCollection} bean under {@code /{collection}/semantic-search} on Spring MVC or WebFlux, whichever the
 * application is. Every bean backs off when the application declares its own.
 * </p>
 *
 * {@snippet lang=properties :
 *
 * ultima-nexus.ai.pgvector.enabled=true
 * ultima-nexus.ai.pgvector.dimension=768
 * ultima-nexus.ai.pgvector.embedding-model=my-embedding-model
 * ultima-nexus.ai.semantic-search.enabled=true
 * }
 *
 * @author Malcolm Rozé
 * @see    SemanticSearchProperties
 * @since  0.9.0
 */
@AutoConfiguration(afterName = "dev.daymor.ultimanexus.jvm.configuration.spring.ai.pgvector.PgVectorAutoConfig")
@ConditionalOnProperty(prefix = "ultima-nexus.ai.semantic-search", name = "enabled", havingValue = "true")
@ConditionalOnProperty(prefix = "ultima-nexus.ai.pgvector", name = "enabled", havingValue = "true")
@EnableConfigurationProperties({
    SemanticSearchProperties.class, PgVectorProperties.class, PgVectorEmbeddingProperties.class
})
public class SemanticSearchAutoConfig {

    /**
     * The bounded query-vector cache.
     *
     * @param  properties the bound properties.
     * @return            the cache.
     */
    @Bean
    @ConditionalOnMissingBean
    public QueryVectorCache ultimaNexusQueryVectorCache(final SemanticSearchProperties properties) {

        return new QueryVectorCache(properties.cache().maxSize(), properties.cache().ttl());
    }

    /**
     * The ports the search ranks and counts through: the R2DBC store's, or the JDBC store's bridged to reactive.
     *
     * @param  reactive    the reactive ranking port, when the store is the R2DBC one.
     * @param  blocking    the blocking ranking port, when the store is the JDBC one.
     * @param  reactiveIds the reactive catalog port.
     * @param  blockingIds the blocking catalog port.
     * @return             the ports.
     */
    @Bean
    @ConditionalOnMissingBean
    StorePorts ultimaNexusSemanticStorePorts(
        final ObjectProvider<ReactiveVectorSearchPort> reactive, final ObjectProvider<VectorSearchPort> blocking,
        final ObjectProvider<ReactiveVectorCatalogPort> reactiveIds,
        final ObjectProvider<VectorCatalogPort> blockingIds) {

        return StorePorts.resolve(reactive, blocking, reactiveIds, blockingIds);
    }

    /**
     * The search service.
     *
     * @param  properties  the bound properties.
     * @param  pgvector    the pgvector properties, for the model.
     * @param  embedding   the pgvector embedder selection, shared so a search is governed like the store.
     * @param  cache       the query-vector cache.
     * @param  ports       the store ports.
     * @param  beans       resolves the embedding port on first use, and the tenant runtime when there is one.
     * @param  environment tells whether the quota capability is on.
     * @return             the service.
     */
    @Bean
    @ConditionalOnMissingBean
    public SemanticSearchService ultimaNexusSemanticSearchService(
        final SemanticSearchProperties properties, final PgVectorProperties pgvector,
        final PgVectorEmbeddingProperties embedding, final QueryVectorCache cache, final StorePorts ports,
        final BeanFactory beans, final Environment environment) {

        return new SemanticSearchService(PgVectorEmbeddings.reactive(beans, environment, embedding.embeddingBean()),
            ports.search(), ports.catalog(), cache, properties.settings(pgvector.settings().model()),
            new BoundTenant(beans.getBeanProvider(TenantContext.class).getIfAvailable()));
    }

    /**
     * The collections by route segment, checked at startup.
     *
     * @param  properties  the bound properties.
     * @param  service     the search service.
     * @param  collections every collection bean.
     * @return             the handler.
     */
    @Bean
    @ConditionalOnMissingBean
    public SemanticSearchHandler ultimaNexusSemanticSearchHandler(
        final SemanticSearchProperties properties, final SemanticSearchService service,
        final ObjectProvider<SemanticCollection<?>> collections) {

        final Map<String, SemanticCollection<?>> byName = SemanticCollections.byName(collections.orderedStream());
        return new SemanticSearchHandler(byName, service, properties.limits().maxQueryLength(),
            properties.requireAuthentication());
    }

    /**
     * The controller of a Spring MVC application.
     */
    @AutoConfiguration
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    @ConditionalOnClass(name = "org.springframework.web.servlet.DispatcherServlet")
    public static class MvcConfiguration {

        /**
         * Publishes the controller.
         *
         * @param  handler answers the request.
         * @return         the controller.
         */
        @Bean
        @ConditionalOnMissingBean
        public SemanticSearchMvcController ultimaNexusSemanticSearchMvcController(final SemanticSearchHandler handler) {

            return new SemanticSearchMvcController(handler);
        }
    }

    /**
     * The controller of a WebFlux application.
     */
    @AutoConfiguration
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
    @ConditionalOnClass(name = "org.springframework.web.reactive.DispatcherHandler")
    public static class FluxConfiguration {

        /**
         * Publishes the controller.
         *
         * @param  handler answers the request.
         * @return         the controller.
         */
        @Bean
        @ConditionalOnMissingBean
        public
            SemanticSearchFluxController ultimaNexusSemanticSearchFluxController(final SemanticSearchHandler handler) {

            return new SemanticSearchFluxController(handler);
        }
    }
}

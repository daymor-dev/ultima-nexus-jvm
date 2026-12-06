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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.pgvector;

import javax.sql.DataSource;

import io.r2dbc.spi.ConnectionFactory;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnSingleCandidate;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.r2dbc.core.DatabaseClient;

import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveVectorCatalogPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveVectorStorePort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorStorePort;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorSettings;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.jdbc.JdbcPgVectorSchemaInitializer;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.jdbc.JdbcPgVectorStore;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.pgvector.R2dbcPgVectorCatalog;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.pgvector.R2dbcPgVectorSchemaInitializer;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.pgvector.R2dbcPgVectorStore;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.startup.StartupBlocking;

/**
 * Publishes the opt-in pgvector store when
 * {@code ultima-nexus.ai.pgvector.enabled=true}.
 *
 * <p>
 * An application with a {@link DataSource} (JPA, jOOQ or plain JDBC) gets a
 * {@link VectorStorePort}; one with an R2DBC {@link ConnectionFactory} gets a
 * {@link ReactiveVectorStorePort}; one with both gets both, over the same
 * table. This configuration runs before the Spring AI one so an explicitly
 * enabled pgvector store wins over a Spring AI {@code VectorStore} bean. The
 * embedding port is resolved when the first document is embedded, not when
 * the store is created, so its position in the auto-configuration order does
 * not matter; see {@link PgVectorEmbeddings} for which port is chosen. PostgreSQL is the only supported database; any
 * other fails
 * startup with a message naming it.
 * </p>
 *
 * {@snippet lang=properties :
 *
 * ultima-nexus.ai.pgvector.enabled=true
 * ultima-nexus.ai.pgvector.dimension=768
 * ultima-nexus.ai.pgvector.embedding-model=my-embedding-model
 * }
 *
 * @author Malcolm Rozé
 * @see    PgVectorProperties
 * @since  0.9.0
 */
@AutoConfiguration(afterName = {
    "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration",
    "org.springframework.boot.r2dbc.autoconfigure.R2dbcAutoConfiguration"
}, beforeName = "dev.daymor.ultimanexus.jvm.configuration.spring.ai.AiAutoConfig")
@ConditionalOnProperty(prefix = "ultima-nexus.ai.pgvector", name = "enabled", havingValue = "true")
@EnableConfigurationProperties({
    PgVectorProperties.class, PgVectorEmbeddingProperties.class
})
public class PgVectorAutoConfig {

    /**
     * Wires the blocking store over the application's data source.
     */
    @AutoConfiguration
    @ConditionalOnClass(NamedParameterJdbcTemplate.class)
    @ConditionalOnSingleCandidate(DataSource.class)
    public static class JdbcConfiguration {

        /**
         * Provisions the extension, table and index over the data source.
         *
         * @param  dataSource the application's data source.
         * @param  properties the bound properties.
         * @return            the initializer.
         */
        @Bean
        @ConditionalOnMissingBean(JdbcPgVectorSchemaInitializer.class)
        @ConditionalOnProperty(
            prefix = "ultima-nexus.ai.pgvector",
            name = "initialize-schema",
            havingValue = "true",
            matchIfMissing = true)
        public JdbcPgVectorSchemaInitializer ultimaNexusPgVectorSchemaInitializer(
            final DataSource dataSource, final PgVectorProperties properties) {

            return new JdbcPgVectorSchemaInitializer(dataSource, properties.settings());
        }

        /**
         * Publishes the blocking vector-store port.
         *
         * @param  dataSource the application's data source.
         * @param  properties the bound properties.
         * @param  embedding  the embedder selection.
         * @param  beans      resolves the embedding port on first use.
         * @return            the store.
         */
        @Bean
        @ConditionalOnMissingBean(VectorStorePort.class)
        public JdbcPgVectorStore ultimaNexusPgVectorStore(
            final DataSource dataSource, final PgVectorProperties properties,
            final PgVectorEmbeddingProperties embedding, final BeanFactory beans) {

            final PgVectorSettings settings = properties.settings();
            return new JdbcPgVectorStore(dataSource, settings,
                PgVectorEmbeddings.blocking(beans, embedding.embeddingBean()));
        }
    }

    /**
     * Wires the reactive store over the application's R2DBC connection
     * factory.
     */
    @AutoConfiguration
    @ConditionalOnClass(DatabaseClient.class)
    @ConditionalOnSingleCandidate(ConnectionFactory.class)
    public static class R2dbcConfiguration {

        /**
         * Provisions the extension, table and index over the connection
         * factory.
         *
         * @param  connectionFactory the application's connection factory.
         * @param  properties        the bound properties.
         * @param  environment       the application's environment, read for the startup timeout.
         * @return                   the initializer.
         */
        @Bean
        @ConditionalOnMissingBean(R2dbcPgVectorSchemaInitializer.class)
        @ConditionalOnProperty(
            prefix = "ultima-nexus.ai.pgvector",
            name = "initialize-schema",
            havingValue = "true",
            matchIfMissing = true)
        public R2dbcPgVectorSchemaInitializer ultimaNexusReactivePgVectorSchemaInitializer(
            final ConnectionFactory connectionFactory, final PgVectorProperties properties,
            final Environment environment) {

            return new R2dbcPgVectorSchemaInitializer(connectionFactory, properties.settings(),
                StartupBlocking.from(environment));
        }

        /**
         * Publishes the reactive vector-store port.
         *
         * @param  connectionFactory the application's connection factory.
         * @param  properties        the bound properties.
         * @param  embedding         the embedder selection.
         * @param  beans             resolves the embedding port on first use.
         * @param  environment       tells whether the quota capability is on.
         * @return                   the store.
         */
        @Bean
        @ConditionalOnMissingBean(ReactiveVectorStorePort.class)
        public R2dbcPgVectorStore ultimaNexusReactivePgVectorStore(
            final ConnectionFactory connectionFactory, final PgVectorProperties properties,
            final PgVectorEmbeddingProperties embedding, final BeanFactory beans, final Environment environment) {

            return new R2dbcPgVectorStore(connectionFactory, properties.settings(),
                PgVectorEmbeddings.reactive(beans, environment, embedding.embeddingBean()));
        }

        /**
         * Publishes the reactive catalog port over the same table.
         *
         * @param  connectionFactory the application's connection factory.
         * @param  properties        the bound properties.
         * @return                   the catalog.
         */
        @Bean
        @ConditionalOnMissingBean(ReactiveVectorCatalogPort.class)
        public R2dbcPgVectorCatalog ultimaNexusReactivePgVectorCatalog(
            final ConnectionFactory connectionFactory, final PgVectorProperties properties) {

            return new R2dbcPgVectorCatalog(connectionFactory, properties.settings());
        }
    }
}

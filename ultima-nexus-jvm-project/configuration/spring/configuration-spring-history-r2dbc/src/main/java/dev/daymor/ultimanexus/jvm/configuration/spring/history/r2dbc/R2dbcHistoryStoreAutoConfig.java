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

package dev.daymor.ultimanexus.jvm.configuration.spring.history.r2dbc;

import java.util.concurrent.Flow;

import io.r2dbc.spi.ConnectionFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnSingleCandidate;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.r2dbc.core.DatabaseClient;
import tools.jackson.databind.ObjectMapper;

import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryQuery;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryRecord;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryStateCodec;
import dev.daymor.ultimanexus.jvm.application.contract.history.ReactiveHistoryPort;
import dev.daymor.ultimanexus.jvm.application.contract.history.ReactiveHistoryWriterPort;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.history.R2dbcHistoryStore;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.history.ReactiveHistorySchemaInitializer;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.startup.StartupBlocking;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.history.HistoryPortBeans;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.history.JacksonHistoryStateCodec;

/**
 * Spring Boot auto-configuration wiring the reactive R2DBC audit-history
 * store — one bean per reactive history port, the codec the recorded state
 * is stored through, and the initializer that provisions the shared trail
 * table.
 *
 * <p>
 * The store half of the reactive history configuration, split from the
 * {@link R2dbcHistoryAutoConfig recording half} the way the blocking
 * {@code JpaHistoryAutoConfig} is split from {@code HistoryAutoConfig}: the
 * store is backend-specific, the recording bridge and disclosing wrapper are
 * backend-neutral. The store works the {@code entity_history} table through a
 * {@link DatabaseClient} rather than a mapped entity, so the framework-owned
 * trail never registers a repository that would replace the application's own
 * R2DBC repository scanning. Each port bean is
 * {@link ConditionalOnMissingBean}, so an application supplying its own
 * port implementations replaces the defaults without further
 * configuration.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    R2dbcHistoryStore
 * @since  0.9.0
 */
// Ordered by name so this module needs no spring-boot-r2dbc dependency; the ordering is what makes
// the bean condition reliable, and the condition is required because r2dbc on the classpath does not
// imply the application defines a connection factory.
@AutoConfiguration(afterName = "org.springframework.boot.r2dbc.autoconfigure.R2dbcAutoConfiguration")
@ConditionalOnClass({
    DatabaseClient.class, ConnectionFactory.class
})
@ConditionalOnSingleCandidate(ConnectionFactory.class)
public class R2dbcHistoryStoreAutoConfig {

    /**
     * Provisions the shared trail table before anything writes to it.
     *
     * <p>
     * Not registered when {@code ultima-nexus.history.initialize-schema} is {@code false}, because the application's
     * generated migration chain creates the table.
     * </p>
     *
     * @param  connectionFactory the application's reactive connection
     *                           factory.
     * @param  environment       the application's environment, read for the startup timeout.
     * @return                   the reactive schema initializer.
     */
    @Bean
    @ConditionalOnProperty(prefix = "ultima-nexus.history", name = "initialize-schema", matchIfMissing = true)
    @ConditionalOnMissingBean(ReactiveHistorySchemaInitializer.class)
    public ReactiveHistorySchemaInitializer ultimaNexusReactiveHistorySchemaInitializer(
        final ConnectionFactory connectionFactory, final Environment environment) {

        return new ReactiveHistorySchemaInitializer(connectionFactory, StartupBlocking.from(environment));
    }

    /**
     * Registers the codec the recorded state is stored through, bound to the
     * application's mapper.
     *
     * @param  objectMapper the application's mapper.
     * @return              the recorded-state codec.
     */
    @Bean
    @ConditionalOnMissingBean(HistoryStateCodec.class)
    public HistoryStateCodec ultimaNexusHistoryStateCodec(final ObjectMapper objectMapper) {

        return new JacksonHistoryStateCodec(objectMapper);
    }

    /**
     * Registers the reactive append-only recording seam.
     *
     * <p>
     * The bean's runtime type implements only
     * {@link ReactiveHistoryWriterPort}, never the store's full surface: a
     * bean whose instance also implemented the read port would become a
     * second injection candidate for it, and which candidate wins would
     * depend on bean-creation order.
     * </p>
     *
     * @param  databaseClient the reactive database client.
     * @param  codec          the recorded-state codec.
     * @return                the reactive history writer port.
     */
    @Bean
    @ConditionalOnMissingBean(ReactiveHistoryWriterPort.class)
    public ReactiveHistoryWriterPort ultimaNexusReactiveHistoryWriterPort(
        final DatabaseClient databaseClient, final HistoryStateCodec codec) {

        final R2dbcHistoryStore store = new R2dbcHistoryStore(databaseClient, codec);
        return store::append;
    }

    /**
     * Registers the raw reactive read seam.
     *
     * <p>
     * Like the writer, its runtime type implements only the read port, so
     * it can never double as a writer injection candidate.
     * </p>
     *
     * @param  databaseClient the reactive database client.
     * @param  codec          the recorded-state codec.
     * @return                the raw reactive history read port.
     */
    @Bean(HistoryPortBeans.RAW_REACTIVE_READ_PORT)
    @ConditionalOnMissingBean(name = HistoryPortBeans.RAW_REACTIVE_READ_PORT)
    public ReactiveHistoryPort ultimaNexusRawReactiveHistoryPort(
        final DatabaseClient databaseClient, final HistoryStateCodec codec) {

        final R2dbcHistoryStore store = new R2dbcHistoryStore(databaseClient, codec);

        return new ReactiveHistoryPort() {

            @Override
            public
                Flow.Publisher<Page<HistoryRecord>> findRevisions(final HistoryQuery query, final PageRequest request) {

                return store.findRevisions(query, request);
            }

            @Override
            public Flow.Publisher<HistoryRecord> findRevision(final HistoryQuery query) {

                return store.findRevision(query);
            }
        };
    }
}

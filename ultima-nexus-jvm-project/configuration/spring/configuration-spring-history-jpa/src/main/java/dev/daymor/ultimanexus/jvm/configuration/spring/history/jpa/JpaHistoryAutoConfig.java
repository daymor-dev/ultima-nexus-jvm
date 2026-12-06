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

package dev.daymor.ultimanexus.jvm.configuration.spring.history.jpa;

import java.util.Optional;

import javax.sql.DataSource;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnSingleCandidate;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.ObjectMapper;

import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryPort;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryQuery;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryRecord;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryStateCodec;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryWriterPort;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.history.HistoryPortBeans;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.history.JacksonHistoryStateCodec;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.history.jpa.HistorySchemaInitializer;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.history.jpa.JdbcHistoryStore;

/**
 * Spring Boot auto-configuration wiring the relational audit-history
 * store.
 *
 * <p>
 * Registers one bean per history port over the application's data
 * source — never one bean serving both, whose runtime type would make it
 * an injection candidate for each — along with the codec the recorded
 * state is stored through (bound by default to the application's own
 * {@link ObjectMapper} so a recorded value serializes exactly as the
 * application's API renders it) and the initializer that provisions the
 * shared trail table at startup.
 * </p>
 *
 * <p>
 * The store is deliberately JDBC-based rather than a mapped entity: a
 * framework-owned entity and repository would have to be registered
 * through {@code @EnableJpaRepositories}, which replaces Spring Boot's
 * default repository scanning and would silently stop an application's
 * own repositories from being found. Plain JDBC also lets the same store
 * serve a JPA, jOOQ, or R2DBC application that shares the datasource.
 * </p>
 *
 * <p>
 * Each bean is {@link ConditionalOnMissingBean}, so an application that
 * supplies its own store — against a separate audit datasource, or over a
 * different backend entirely — replaces the default without further
 * configuration.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    JdbcHistoryStore
 * @since  0.9.0
 */
// The bean condition is safe ONLY because of the explicit `after` ordering: it sees just the bean
// definitions processed so far, and without the ordering this configuration once ran before
// DataSourceAutoConfiguration and silently skipped itself. It is also required: spring-jdbc on the
// classpath does not imply the application defines a data source, and without the condition a
// data-source-less application fails at startup on the injected DataSource.
@AutoConfiguration(after = DataSourceAutoConfiguration.class)
@ConditionalOnClass({
    JdbcTemplate.class, DataSource.class
})
@ConditionalOnSingleCandidate(DataSource.class)
public class JpaHistoryAutoConfig {

    /**
     * Provisions the shared trail table before anything writes to it.
     *
     * <p>
     * Not registered when {@code ultima-nexus.history.initialize-schema} is {@code false}, because the application's
     * generated migration chain creates the table.
     * </p>
     *
     * @param  dataSource the application's data source.
     * @return            the schema initializer.
     */
    @Bean
    @ConditionalOnProperty(prefix = "ultima-nexus.history", name = "initialize-schema", matchIfMissing = true)
    @ConditionalOnMissingBean(HistorySchemaInitializer.class)
    public HistorySchemaInitializer ultimaNexusHistorySchemaInitializer(final DataSource dataSource) {

        return new HistorySchemaInitializer(dataSource);
    }

    /**
     * Registers the codec the recorded state is stored through, bound to
     * the application's mapper.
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
     * Registers the append-only seam a revision is recorded through.
     *
     * <p>
     * The bean's runtime type implements only {@link HistoryWriterPort},
     * never the store's full surface: a bean whose instance also
     * implemented the read port would become a second injection candidate
     * for it, and which candidate wins would depend on bean-creation
     * order.
     * </p>
     *
     * @param  dataSource the application's data source.
     * @param  codec      the recorded-state codec.
     * @return            the history writer port.
     */
    @Bean
    @ConditionalOnMissingBean(HistoryWriterPort.class)
    public HistoryWriterPort ultimaNexusHistoryWriterPort(final DataSource dataSource, final HistoryStateCodec codec) {

        final JdbcHistoryStore store = new JdbcHistoryStore(new JdbcTemplate(dataSource), codec);
        return store::append;
    }

    /**
     * Exposes the store as the raw seam a trail is read from.
     *
     * <p>
     * Raw because a caller reads the trail through the primary
     * {@code HistoryPort}, which applies the caller's field restrictions
     * before handing a revision back. This bean is the unfiltered store
     * that wrapper delegates to, and the one the recording bridge's
     * previous-state lookup uses — that lookup must see the entity's real
     * values to compute an honest diff. Like the writer, its runtime type
     * implements only the read port, so it can never double as a writer
     * injection candidate.
     * </p>
     *
     * @param  dataSource the application's data source.
     * @param  codec      the recorded-state codec.
     * @return            the raw history read port.
     */
    @Bean(HistoryPortBeans.RAW_READ_PORT)
    @ConditionalOnMissingBean(name = HistoryPortBeans.RAW_READ_PORT)
    public HistoryPort ultimaNexusRawHistoryPort(final DataSource dataSource, final HistoryStateCodec codec) {

        final JdbcHistoryStore store = new JdbcHistoryStore(new JdbcTemplate(dataSource), codec);

        return new HistoryPort() {

            @Override
            public Page<HistoryRecord> findRevisions(final HistoryQuery query, final PageRequest request) {

                return store.findRevisions(query, request);
            }

            @Override
            public Optional<HistoryRecord> findRevision(final HistoryQuery query) {

                return store.findRevision(query);
            }
        };
    }
}

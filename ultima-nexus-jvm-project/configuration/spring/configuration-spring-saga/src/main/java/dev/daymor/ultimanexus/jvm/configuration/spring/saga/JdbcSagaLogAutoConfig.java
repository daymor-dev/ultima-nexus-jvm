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

package dev.daymor.ultimanexus.jvm.configuration.spring.saga;

import javax.sql.DataSource;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnSingleCandidate;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;

import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaLogPort;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.saga.jpa.JdbcSagaLog;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.saga.jpa.SagaLogSchemaInitializer;

/**
 * Spring Boot auto-configuration wiring the relational saga log.
 *
 * <p>
 * An application with a data source gets the persistent log, which is
 * what makes saga recovery real: a coordinator that dies mid-transaction
 * leaves an accurate record of which steps took effect, so a restarted
 * application can finish or unwind the saga rather than leave it
 * half-applied. Without a data source, {@link SagaAutoConfig} falls back
 * to the in-memory log.
 * </p>
 *
 * <p>
 * The log is deliberately JDBC-based rather than a mapped entity: a
 * framework-owned entity and repository would have to be registered
 * through {@code @EnableJpaRepositories}, which replaces Spring Boot's
 * default repository scanning and would silently stop an application's
 * own repositories from being found. Plain JDBC also lets the same log
 * serve a JPA, jOOQ, or R2DBC application sharing the datasource.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    JdbcSagaLog
 * @since  0.9.0
 */
// The bean condition is safe ONLY because of the explicit `after` ordering: it sees just the bean
// definitions processed so far, so without the ordering it would silently skip this configuration
// and leave sagas on the in-memory log with no recovery and no error. It is also required: spring-jdbc
// on the classpath does not imply the application defines a data source, and without the condition a
// data-source-less application fails at startup on the injected DataSource.
@AutoConfiguration(after = DataSourceAutoConfiguration.class)
@ConditionalOnClass({
    JdbcTemplate.class, DataSource.class
})
@ConditionalOnSingleCandidate(DataSource.class)
public class JdbcSagaLogAutoConfig {

    /**
     * Provisions the saga-log tables before any saga writes to them.
     *
     * <p>
     * Not registered when {@code ultima-nexus.saga.initialize-schema} is {@code false}, because the application's
     * generated migration chain creates the table.
     * </p>
     *
     * @param  dataSource the application's data source.
     * @return            the schema initializer.
     */
    @Bean
    @ConditionalOnProperty(prefix = "ultima-nexus.saga", name = "initialize-schema", matchIfMissing = true)
    @ConditionalOnMissingBean(SagaLogSchemaInitializer.class)
    public SagaLogSchemaInitializer ultimaNexusSagaLogSchemaInitializer(final DataSource dataSource) {

        return new SagaLogSchemaInitializer(dataSource);
    }

    /**
     * Registers the relational saga log.
     *
     * @param  dataSource the application's data source.
     * @return            the saga log.
     */
    @Bean
    @ConditionalOnMissingBean(SagaLogPort.class)
    public SagaLogPort ultimaNexusJdbcSagaLog(final DataSource dataSource) {

        return new JdbcSagaLog(new JdbcTemplate(dataSource));
    }
}

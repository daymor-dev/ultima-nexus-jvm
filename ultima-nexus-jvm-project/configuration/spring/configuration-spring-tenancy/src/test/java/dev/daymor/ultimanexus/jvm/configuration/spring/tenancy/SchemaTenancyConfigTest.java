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

package dev.daymor.ultimanexus.jvm.configuration.spring.tenancy;

import java.io.PrintWriter;
import java.sql.SQLException;
import java.util.logging.Logger;

import javax.sql.DataSource;

import io.r2dbc.spi.Connection;
import io.r2dbc.spi.ConnectionFactory;
import io.r2dbc.spi.ConnectionFactoryMetadata;
import org.jooq.impl.DefaultConfiguration;
import org.junit.jupiter.api.Test;
import org.reactivestreams.Publisher;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.jooq.autoconfigure.DefaultConfigurationCustomizer;
import org.springframework.boot.test.context.runner.ReactiveWebApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.logging.LoggingContext;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantSchemaProvisioner;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidTenantException;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.SchemaPerTenantConnectionProvider;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.TenantSchemaDataSource;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.reactive.TenantSchemaConnectionFactory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Boot-context test of {@link SchemaTenancyConfig}: under {@code strategy=SCHEMA} the application's data source and
 * R2DBC connection factory are routed to the current tenant's schema, and jOOQ renders its tables without a schema.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SchemaTenancyConfigTest {

    /** The property enabling the tenancy runtime. */
    private static final String ENABLED = "ultima-nexus.tenancy.enabled=true";

    /** The product name PostgreSQL's driver reports. */
    private static final String POSTGRESQL = "PostgreSQL";

    /** The property selecting the schema strategy. */
    private static final String SCHEMA = "ultima-nexus.tenancy.strategy=SCHEMA";

    /** Runner pre-loaded with the tenancy auto-configuration and the beans it routes. */
    private final WebApplicationContextRunner runner
        = new WebApplicationContextRunner().withConfiguration(AutoConfigurations.of(TenancyAutoConfig.class))
            .withUserConfiguration(RoutedBeans.class);

    @Test
    void shouldRouteTheDataSourceToTheTenantSchemaWhenTheStrategyIsSchema() {

        runner.withPropertyValues(ENABLED, SCHEMA, "ultima-nexus.tenancy.default-schema=app").run(context -> {

            assertThat(context.getBean(DataSource.class)).isInstanceOf(TenantSchemaDataSource.class);
            final TenantContext tenant = context.getBean(TenantContext.class);
            tenant.set("public");

            try {

                assertThatThrownBy(() -> context.getBean(DataSource.class).getConnection())
                    .as("the default schema named by the property is no tenant's")
                    .hasMessageContaining("schema");
            } finally {

                tenant.clear();
            }
        });
    }

    @Test
    void shouldRouteTheConnectionFactoryWhenTheStrategyIsSchema() {

        runner.withPropertyValues(ENABLED, SCHEMA)
            .run(context -> assertThat(context.getBean(ConnectionFactory.class))
                .isInstanceOf(TenantSchemaConnectionFactory.class));
    }

    @Test
    void shouldRefuseToStartWhenTheConnectionFactoryIsNotPostgresql() {

        runner.withUserConfiguration(H2Factory.class)
            .withAllowBeanDefinitionOverriding(true)
            .withPropertyValues(ENABLED, SCHEMA)
            .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void shouldRenderJooqTablesWithoutTheirSchemaWhenTheStrategyIsSchema() {

        runner.withPropertyValues(ENABLED, SCHEMA).run(context -> {

            final DefaultConfiguration configuration = new DefaultConfiguration();
            context.getBeansOfType(DefaultConfigurationCustomizer.class)
                .values()
                .forEach(c -> c.customize(configuration));

            assertThat(configuration.settings().isRenderSchema()).isFalse();
        });
    }

    @Test
    void shouldProvideProvisionerRefusingHostileTenantWhenStrategyIsSchema() {

        runner.withPropertyValues(ENABLED, SCHEMA).run(context -> {

            final TenantSchemaProvisioner provisioner = context.getBean(TenantSchemaProvisioner.class);

            assertThatThrownBy(() -> provisioner.provision("pg_catalog")).isInstanceOf(InvalidTenantException.class);
        });
    }

    @Test
    void shouldStartReactiveApplicationWithNoDataSourceWhenTheStrategyIsSchema() {

        new ReactiveWebApplicationContextRunner().withConfiguration(AutoConfigurations.of(TenancyAutoConfig.class))
            .withUserConfiguration(ReactiveBeans.class)
            .withPropertyValues(ENABLED, SCHEMA)
            .run(context -> {

                assertThat(context).hasNotFailed();
                assertThat(context).doesNotHaveBean(SchemaPerTenantConnectionProvider.class);
                assertThat(context.getBean(ConnectionFactory.class)).isInstanceOf(TenantSchemaConnectionFactory.class);
            });
    }

    @Test
    void shouldProvideTheHibernateSchemaConnectionProviderWhenDataSourceExists() {

        runner.withPropertyValues(ENABLED, SCHEMA)
            .run(context -> assertThat(context).hasSingleBean(SchemaPerTenantConnectionProvider.class));
    }

    @Test
    void shouldLeaveEverythingAloneUnderTheRowLevelStrategy() {

        runner.withPropertyValues(ENABLED).run(context -> {

            assertThat(context.getBean(DataSource.class)).isNotInstanceOf(TenantSchemaDataSource.class);
            assertThat(context.getBean(ConnectionFactory.class)).isNotInstanceOf(TenantSchemaConnectionFactory.class);
            assertThat(context).doesNotHaveBean(DefaultConfigurationCustomizer.class)
                .doesNotHaveBean(TenantSchemaProvisioner.class);
        });
    }

    @Configuration
    static class RoutedBeans {

        @Bean
        LoggingContext loggingContext() {

            return new NoOpLoggingContext();
        }

        @Bean
        DataSource dataSource() {

            return new StubDataSource();
        }

        @Bean
        ConnectionFactory connectionFactory() {

            return new StubConnectionFactory(POSTGRESQL);
        }
    }

    @Configuration
    static class ReactiveBeans {

        @Bean
        LoggingContext loggingContext() {

            return new NoOpLoggingContext();
        }

        @Bean
        ConnectionFactory connectionFactory() {

            return new StubConnectionFactory(POSTGRESQL);
        }
    }

    @Configuration
    static class H2Factory {

        @Bean
        ConnectionFactory connectionFactory() {

            return new StubConnectionFactory("H2");
        }
    }

    private static final class StubConnectionFactory implements ConnectionFactory {

        /** The metadata the factory reports. */
        private final ConnectionFactoryMetadata metadata;

        StubConnectionFactory(final String product) {

            this.metadata = () -> product;
        }

        @Override
        public Publisher<? extends Connection> create() {

            return Mono.empty();
        }

        @Override
        public ConnectionFactoryMetadata getMetadata() {

            return metadata;
        }
    }

    private static final class StubDataSource implements DataSource {

        @Override
        public java.sql.Connection getConnection() throws SQLException {

            throw new SQLException("no database in a unit test");
        }

        @Override
        public java.sql.Connection getConnection(final String username, final String password) throws SQLException {

            return getConnection();
        }

        @Override
        public PrintWriter getLogWriter() {

            return null;
        }

        @Override
        public void setLogWriter(final PrintWriter out) {

            // Not used
        }

        @Override
        public void setLoginTimeout(final int seconds) {

            // Not used
        }

        @Override
        public int getLoginTimeout() {

            return 0;
        }

        @Override
        public Logger getParentLogger() {

            return Logger.getGlobal();
        }

        @Override
        public <T> T unwrap(final Class<T> type) throws SQLException {

            throw new SQLException("Not a wrapper");
        }

        @Override
        public boolean isWrapperFor(final Class<?> type) {

            return false;
        }
    }
}

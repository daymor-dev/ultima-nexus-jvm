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

import java.util.List;

import javax.sql.DataSource;

import io.r2dbc.spi.ConnectionFactory;
import org.flywaydb.core.Flyway;
import org.jooq.DSLContext;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.flyway.autoconfigure.FlywayConnectionDetails;
import org.springframework.boot.jooq.autoconfigure.DefaultConfigurationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantSchemaProvisioner;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.CachingTenantSchemaProvisioner;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.FlywayTenantSchemaApplier;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.TenantSchemaDataSource;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.reactive.TenantSchemaConnectionFactory;

/**
 * Routes the application's Spring Data JDBC, jOOQ and R2DBC connections to the current tenant's schema when
 * {@code ultima-nexus.tenancy.strategy} is {@code SCHEMA}.
 *
 * <p>
 * Every {@code DataSource} bean is replaced by a {@code TenantSchemaDataSource} over it, and every R2DBC
 * {@code ConnectionFactory} bean (the pool Spring Boot builds) by a {@code TenantSchemaConnectionFactory} over it, so
 * each connection is lent on the schema of the tenant bound to the borrowing thread or carried by the subscribing
 * Reactor context, and put back on {@code ultima-nexus.tenancy.default-schema} when it is released. The Hibernate
 * provider of {@link HibernateTenancyConfig} borrows from the same routed data source; selecting the schema twice is
 * harmless. jOOQ renders its tables without the schema generated into them, so the connection's schema decides.
 * </p>
 *
 * {@snippet :
 *
 * ultima-nexus.tenancy.enabled = true
 * ultima-nexus.tenancy.strategy = SCHEMA
 * ultima-nexus.tenancy.default-schema = public
 * }
 *
 * @author Malcolm Rozé
 * @see    TenancyAutoConfig
 * @since  0.9.0
 */
// Every bean method of this class is static, as a post-processor's must be: it is built before the beans it routes.
@SuppressWarnings({
    "PMD.UseUtilityClass", "checkstyle:HideUtilityClassConstructor"
})
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "ultima-nexus.tenancy", name = "strategy", havingValue = "SCHEMA")
public class SchemaTenancyConfig {

    /** The property naming the schema a released connection rests on. */
    static final String DEFAULT_SCHEMA_PROPERTY = "ultima-nexus.tenancy.default-schema";

    /**
     * Routes the connections of every {@link DataSource} bean.
     *
     * @param  environment the environment holding {@code ultima-nexus.tenancy.default-schema}.
     * @param  tenant      the tenant holder, read when a connection is borrowed.
     * @return             the post-processor wrapping the data sources.
     */
    @Bean
    static BeanPostProcessor ultimaNexusTenantSchemaDataSourcePostProcessor(
        final Environment environment, final ObjectProvider<TenantContext> tenant) {

        return new TenantSchemaDataSourcePostProcessor(defaultSchema(environment),
            () -> tenant.getObject().getCurrentTenantId());
    }

    static String defaultSchema(final Environment environment) {

        return environment.getProperty(DEFAULT_SCHEMA_PROPERTY, TenancyProperties.DEFAULT_SCHEMA);
    }

    /** The provisioning half: a tenant's schema is created and migrated with the application's Flyway migrations. */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass({
        Flyway.class, FlywayConnectionDetails.class
    })
    static class FlywaySchemaTenancyConfig {

        /** Where the framework's generated migrations live, when the application sets no location. */
        private static final String[] DEFAULT_LOCATIONS = {
            "classpath:db/migration", "classpath:/META-INF/db/migration"
        };

        /**
         * Provisions a tenant's schema with the application's own migrations.
         *
         * <p>
         * The migrations run through the connection details Spring Boot's Flyway support resolved ({@code
         * spring.flyway.url}, a service connection of a test container), which is how a reactive application, with no
         * JDBC data source, migrates. Without a JDBC URL they run through the application's data source, looked up
         * when the first tenant is provisioned, so an application with neither starts and only fails if it provisions
         * through this bean.
         * </p>
         *
         * @param  dataSource  the routed data source, whose pool Flyway migrates through without a JDBC URL.
         * @param  details     the connection details of Spring Boot's Flyway support.
         * @param  environment the environment holding {@code spring.flyway.*} and the default schema.
         * @return             the provisioner, remembering each tenant it has applied.
         */
        @Bean
        @ConditionalOnMissingBean(TenantSchemaProvisioner.class)
        TenantSchemaProvisioner ultimaNexusTenantSchemaProvisioner(
            final ObjectProvider<DataSource> dataSource, final ObjectProvider<FlywayConnectionDetails> details,
            final Environment environment) {

            final Binder binder = Binder.get(environment);
            final List<String> locations
                = List.of(binder.bind("spring.flyway.locations", String[].class).orElse(DEFAULT_LOCATIONS));
            final boolean baseline = binder.bind("spring.flyway.baseline-on-migrate", Boolean.class).orElse(false);
            return new CachingTenantSchemaProvisioner(defaultSchema(environment), schema -> {

                final FlywayConnectionDetails connection = details.getIfAvailable();

                if (connection != null && connection.getJdbcUrl() != null) {

                    new FlywayTenantSchemaApplier(connection.getJdbcUrl(), connection.getUsername(),
                        connection.getPassword(), locations, baseline).accept(schema);
                    return;
                }
                new FlywayTenantSchemaApplier(poolOf(dataSource.getObject()), locations, baseline).accept(schema);
            });
        }

        private static DataSource poolOf(final DataSource dataSource) {

            if (dataSource instanceof final TenantSchemaDataSource routed) {

                return routed.pool();
            }
            return dataSource;
        }
    }

    /** The R2DBC half: the connection factory is routed when the reactive classes are present. */
    @SuppressWarnings({
        "PMD.UseUtilityClass", "checkstyle:HideUtilityClassConstructor"
    })
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass({
        ConnectionFactory.class, TenantSchemaConnectionFactory.class
    })
    static class R2dbcSchemaTenancyConfig {

        /**
         * Routes the connections of every R2DBC {@code ConnectionFactory} bean.
         *
         * @param  environment the environment holding {@code ultima-nexus.tenancy.default-schema}.
         * @param  tenant      the tenant holder, read when the subscribing context carries none.
         * @return             the post-processor wrapping the connection factories.
         */
        @Bean
        static BeanPostProcessor ultimaNexusTenantSchemaConnectionFactoryPostProcessor(
            final Environment environment, final ObjectProvider<TenantContext> tenant) {

            return new TenantSchemaConnectionFactoryPostProcessor(defaultSchema(environment),
                () -> tenant.getObject().getCurrentTenantId());
        }
    }

    /** The jOOQ half: tables render without their generated schema so the connection's schema decides. */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass({
        DSLContext.class, DefaultConfigurationCustomizer.class
    })
    static class JooqSchemaTenancyConfig {

        /**
         * Stops jOOQ qualifying the tables it renders with the schema the generator saw.
         *
         * @return the customizer.
         */
        @Bean
        @ConditionalOnMissingBean(name = "ultimaNexusTenantSchemaJooqCustomizer")
        DefaultConfigurationCustomizer ultimaNexusTenantSchemaJooqCustomizer() {

            return configuration -> configuration.settings().setRenderSchema(false);
        }
    }
}

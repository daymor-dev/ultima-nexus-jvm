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

import javax.sql.DataSource;

import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.hibernate.autoconfigure.HibernatePropertiesCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.RepositoryBootstrapTenantScope;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.SchemaPerTenantConnectionProvider;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.TenantContextIdentifierResolver;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.ThreadLocalSystemWorkScope;

/**
 * Wires the Hibernate persistence side of multi-tenancy when Hibernate
 * is on the classpath.
 *
 * <p>
 * Isolated behind {@code @ConditionalOnClass} so {@link TenancyAutoConfig}
 * never references a Hibernate type directly: an application that
 * enables tenancy for the cache and logging dimensions without a JPA
 * persistence layer still starts. When Hibernate is present this
 * registers the {@link TenantContextIdentifierResolver}, which both
 * resolves the current tenant for Hibernate and registers itself into
 * Hibernate's properties — after which Hibernate auto-populates and
 * filters every {@code @TenantId} column by the current tenant. A session
 * opened with no tenant bound is refused with
 * {@code TenantRequiredException}; when Spring Data is present a
 * {@link RepositoryBootstrapTenantScope} lets its repositories check their
 * JPQL queries at startup, and a {@link ThreadLocalSystemWorkScope} lets
 * framework bookkeeping off a request open its session; both get a
 * reserved tenant that holds no row.
 * </p>
 *
 * <p>
 * When {@code ultima-nexus.tenancy.strategy = SCHEMA}, a
 * {@link SchemaPerTenantConnectionProvider} is also registered: Hibernate
 * then partitions tenants by routing each connection to the tenant's
 * schema rather than reading a discriminator column. The two providers
 * are complementary — the resolver supplies the tenant, the connection
 * provider applies it to the schema.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    TenantContextIdentifierResolver
 * @see    SchemaPerTenantConnectionProvider
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnClass({
    CurrentTenantIdentifierResolver.class, HibernatePropertiesCustomizer.class
})
public class HibernateTenancyConfig {

    /**
     * Registers the Hibernate tenant resolver backed by the framework's
     * {@link TenantContext}.
     *
     * @param  tenantContext  the per-thread tenant holder.
     * @param  bootstrapScope the scope open while a Spring Data repository
     *                        initialises, absent without Spring Data.
     * @param  systemWork     the scope framework bookkeeping enters.
     * @return                the Hibernate tenant resolver.
     */
    @Bean
    @ConditionalOnMissingBean
    public TenantContextIdentifierResolver ultimaNexusTenantContextIdentifierResolver(
        final TenantContext tenantContext, final ObjectProvider<RepositoryBootstrapTenantScope> bootstrapScope,
        final ThreadLocalSystemWorkScope systemWork) {

        final RepositoryBootstrapTenantScope bootstrap = bootstrapScope.getIfAvailable();

        if (bootstrap == null) {

            return new TenantContextIdentifierResolver(tenantContext, systemWork::active);
        }
        return new TenantContextIdentifierResolver(tenantContext, () -> bootstrap.active() || systemWork.active());
    }

    /**
     * Registers the scope framework bookkeeping (an outbox relay, a webhook
     * drain) enters to open its session with no tenant bound.
     *
     * @return the per-thread system work scope.
     */
    @Bean
    @ConditionalOnMissingBean
    public ThreadLocalSystemWorkScope ultimaNexusSystemWorkScope() {

        return new ThreadLocalSystemWorkScope();
    }

    /**
     * Registers the schema-per-tenant connection provider when the
     * {@code SCHEMA} isolation strategy is selected and the application has a
     * {@link DataSource}: an application that reaches its database through
     * R2DBC alone has none, and Hibernate may still be on its test classpath.
     *
     * @param  dataSource the shared application data source.
     * @param  properties the tenancy properties (supplies the default
     *                    schema).
     * @return            the schema-routing connection provider.
     */
    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnBean(DataSource.class)
    @ConditionalOnProperty(prefix = "ultima-nexus.tenancy", name = "strategy", havingValue = "SCHEMA")
    public SchemaPerTenantConnectionProvider ultimaNexusSchemaPerTenantConnectionProvider(
        final DataSource dataSource, final TenancyProperties properties) {

        return new SchemaPerTenantConnectionProvider(dataSource, properties.defaultSchema());
    }

    /**
     * Opens the repository bootstrap scope around each Spring Data
     * repository's initialisation, only with Spring Data on the classpath
     * since the scope recognises its repository factory beans. Static
     * because it is a bean post-processor, which must not pull this
     * configuration in early.
     *
     * @return the repository bootstrap scope.
     */
    @Bean
    @ConditionalOnClass(name = "org.springframework.data.repository.core.support.RepositoryFactoryBeanSupport")
    @ConditionalOnMissingBean
    public static RepositoryBootstrapTenantScope ultimaNexusRepositoryBootstrapTenantScope() {

        return new RepositoryBootstrapTenantScope();
    }
}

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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.EntityManagerFactory;
import javax.sql.DataSource;

import org.hibernate.cfg.AvailableSettings;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.persistenceunit.PersistenceManagedTypes;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.SystemWorkScope;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.application.exception.TenantRequiredException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

/**
 * Proves the JPA path fails closed against Hibernate, Spring Data JPA, Spring's JPA transaction manager and a live
 * PostgreSQL.
 *
 * <p>
 * With no tenant bound, every repository call and every transaction is refused with {@link TenantRequiredException}
 * (the transaction manager reports it wrapped), instead of running under a shared fallback tenant. A repository
 * still starts with no tenant bound, because its JPQL queries are checked inside the
 * {@link RepositoryBootstrapTenantScope}; without the scope the application would not start. With a tenant bound,
 * rows are written under it and stay invisible to another tenant. Framework bookkeeping inside the
 * {@link SystemWorkScope} still begins its transaction with no tenant bound, and sees no tenant's row; background
 * work that binds its tenant reaches that tenant's rows.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class TenantContextIdentifierResolverIT {

    /** The first tenant. */
    private static final String ACME = "acme";

    /** The second tenant. */
    private static final String GLOBEX = "globex";

    /** The note text both tenants query by. */
    private static final String TEXT = "quarterly report";

    /** PostgreSQL container shared across the test methods. */
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    /** The persistence context with the repository bootstrap scope, as the auto-configuration wires it. */
    private static AnnotationConfigApplicationContext context;

    @BeforeAll
    static void start() {

        POSTGRES.start();
        context = new AnnotationConfigApplicationContext();
        context.register(JpaConfig.class);
        context.registerBean(RepositoryBootstrapTenantScope.class);
        context.refresh();
    }

    @AfterAll
    static void stop() {

        context.close();
        POSTGRES.stop();
    }

    @AfterEach
    void clearTenant() {

        context.getBean(TenantContext.class).clear();
    }

    @Test
    void shouldStartRepositoryWithJpqlQueryWhenNoTenantIsBound() {

        assertThat(context.getBean(TenantNoteRepository.class)).isNotNull();
    }

    @Test
    void shouldFailToStartWithoutTheRepositoryBootstrapScope() {

        final Throwable failure = catchThrowable(() -> new AnnotationConfigApplicationContext(JpaConfig.class).close());

        assertThat(TenantRequiredException.foundIn(failure)).isPresent();
    }

    @Test
    void shouldRefuseRepositoryCallWhenNoTenantIsBound() {

        final Throwable failure = catchThrowable(() -> context.getBean(TenantNoteRepository.class).findAll());

        assertThat(TenantRequiredException.foundIn(failure)).isPresent();
    }

    @Test
    void shouldRefuseTransactionWhenNoTenantIsBound() {

        final TransactionTemplate transaction
            = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));

        final Throwable failure = catchThrowable(() -> transaction.executeWithoutResult(status -> {

            // The transaction itself is refused before this runs.
        }));

        assertThat(failure).isInstanceOf(CannotCreateTransactionException.class);
        assertThat(TenantRequiredException.foundIn(failure)).isPresent();
    }

    @Test
    void shouldRefuseCallerNamingTheReservedBootstrapTenant() {

        context.getBean(TenantContext.class).set(TenantContextIdentifierResolver.SYSTEM_TENANT);

        final Throwable failure = catchThrowable(() -> context.getBean(TenantNoteRepository.class).findAll());

        assertThat(TenantRequiredException.foundIn(failure)).isPresent();
    }

    @Test
    void shouldRunSystemWorkTransactionWhenNoTenantIsBound() {

        final TransactionTemplate transaction
            = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
        final UUID id = seedAcmeNote();

        final TenantNoteRepository repository = context.getBean(TenantNoteRepository.class);
        final long counted;
        final boolean found;

        try (SystemWorkScope.Scope _ = context.getBean(SystemWorkScope.class).enter()) {

            counted = Objects.requireNonNull(transaction.execute(status -> repository.count()));
            found = Objects.requireNonNull(transaction.execute(status -> repository.existsById(id)));
        }

        assertThat(counted).isZero();
        assertThat(found).isFalse();
        assertThat(TenantRequiredException.foundIn(catchThrowable(
            () -> transaction.executeWithoutResult(status -> context.getBean(TenantNoteRepository.class).count()))))
            .isPresent();
    }

    @Test
    void shouldRunBackgroundWorkThatBindsItsTenant() throws InterruptedException {

        final UUID id = seedAcmeNote();
        final TenantContext tenantContext = context.getBean(TenantContext.class);
        final boolean[] found = new boolean[1];

        final Thread worker = Thread.ofVirtual().start(() -> {

            tenantContext.set(ACME);

            try {

                found[0] = context.getBean(TenantNoteRepository.class).existsById(id);
            } finally {

                tenantContext.clear();
            }
        });
        worker.join();

        assertThat(found[0]).isTrue();
    }

    @Test
    void shouldConfineRowsToTheBoundTenant() {

        final TenantContext tenantContext = context.getBean(TenantContext.class);
        final TenantNoteRepository repository = context.getBean(TenantNoteRepository.class);
        final UUID id = UUID.randomUUID();
        tenantContext.set(ACME);
        repository.save(new TenantNote(id, TEXT));

        tenantContext.set(GLOBEX);
        final boolean globexSeesIt = repository.findById(id).isPresent();
        final int globexMatches = repository.findByTextQuery(TEXT).size();
        tenantContext.set(ACME);

        assertThat(globexSeesIt).isFalse();
        assertThat(globexMatches).isZero();
        assertThat(repository.findById(id)).get().extracting(TenantNote::getTenantId).isEqualTo(ACME);
        assertThat(repository.findByTextQuery(TEXT)).extracting(TenantNote::getId).contains(id);
    }

    private static UUID seedAcmeNote() {

        final TenantContext tenantContext = context.getBean(TenantContext.class);
        final UUID id = UUID.randomUUID();
        tenantContext.set(ACME);

        try {

            context.getBean(TenantNoteRepository.class).save(new TenantNote(id, TEXT));
        } finally {

            tenantContext.clear();
        }
        return id;
    }

    /**
     * The persistence layer of a tenant-scoped JPA application, wired as the tenancy auto-configuration and Spring
     * Boot wire it.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    @EnableJpaRepositories(
        basePackageClasses = TenantNoteRepository.class,
        includeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = TenantNoteRepository.class))
    static class JpaConfig {

        @Bean
        TenantContext tenantContext() {

            return new ThreadLocalTenantContext();
        }

        @Bean
        ThreadLocalSystemWorkScope systemWorkScope() {

            return new ThreadLocalSystemWorkScope();
        }

        @Bean
        TenantContextIdentifierResolver tenantContextIdentifierResolver(
            final TenantContext tenantContext, final ObjectProvider<RepositoryBootstrapTenantScope> scope,
            final ThreadLocalSystemWorkScope systemWork) {

            final RepositoryBootstrapTenantScope bootstrap = scope.getIfAvailable();

            if (bootstrap == null) {

                return new TenantContextIdentifierResolver(tenantContext, systemWork::active);
            }
            return new TenantContextIdentifierResolver(tenantContext, () -> bootstrap.active() || systemWork.active());
        }

        @Bean
        DataSource dataSource() {

            final PGSimpleDataSource dataSource = new PGSimpleDataSource();
            dataSource.setUrl(POSTGRES.getJdbcUrl());
            dataSource.setUser(POSTGRES.getUsername());
            dataSource.setPassword(POSTGRES.getPassword());
            return dataSource;
        }

        @Bean
        LocalContainerEntityManagerFactoryBean
            entityManagerFactory(final DataSource dataSource, final TenantContextIdentifierResolver resolver) {

            final LocalContainerEntityManagerFactoryBean factory = new LocalContainerEntityManagerFactoryBean();
            factory.setDataSource(dataSource);
            factory.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
            factory.setManagedTypes(PersistenceManagedTypes.of(TenantNote.class.getName()));
            factory.setJpaPropertyMap(Map.of(AvailableSettings.MULTI_TENANT_IDENTIFIER_RESOLVER, resolver,
                AvailableSettings.JAKARTA_HBM2DDL_DATABASE_ACTION, "drop-and-create"));
            return factory;
        }

        @Bean
        JpaTransactionManager transactionManager(final EntityManagerFactory entityManagerFactory) {

            return new JpaTransactionManager(entityManagerFactory);
        }
    }
}

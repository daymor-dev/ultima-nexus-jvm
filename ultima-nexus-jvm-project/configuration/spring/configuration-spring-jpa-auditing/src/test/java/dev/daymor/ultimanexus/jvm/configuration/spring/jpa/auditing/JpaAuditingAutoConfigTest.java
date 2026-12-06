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

package dev.daymor.ultimanexus.jvm.configuration.spring.jpa.auditing;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurationPackage;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.AuditingHandler;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link JpaAuditingAutoConfig}: JPA auditing is
 * switched on only in an application that has a JPA persistence.
 *
 * <p>
 * A Spring Data JDBC or jOOQ application still has Spring Data JPA on
 * its class path (the shared framework starters bring it), but no
 * entity-manager factory. Spring Data JPA's auditing handler reads the
 * JPA metamodel of the factories of the context, so registering it
 * there failed the start with "JPA metamodel must not be empty".
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JpaAuditingAutoConfigTest {

    /** The bean name Spring Data JPA gives its auditing handler. */
    private static final String JPA_AUDITING_HANDLER = "jpaAuditingHandler";

    /** The bean name Spring Data JPA gives the mapping context the handler reads. */
    private static final String JPA_MAPPING_CONTEXT = "jpaMappingContext";

    /** The identifier of the record the JPA scenario persists. */
    private static final long RECORD_ID = 1L;

    /** A JPA application: an embedded data source, Hibernate, the auto-configuration under test. */
    private final ApplicationContextRunner jpaApplication
        = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(DataSourceAutoConfiguration.class,
                HibernateJpaAutoConfiguration.class, JpaAuditingAutoConfig.class))
            .withUserConfiguration(EntityPackage.class);

    /** A JDBC or jOOQ application: the same data source and Spring Data JPA on the class path, no Hibernate. */
    private final ApplicationContextRunner nonJpaApplication = new ApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(DataSourceAutoConfiguration.class, JpaAuditingAutoConfig.class))
        .withUserConfiguration(EntityPackage.class);

    @Test
    void shouldNotEnableJpaAuditingWithoutAnEntityManagerFactory() {

        nonJpaApplication.run(context -> assertThat(context).hasNotFailed()
            .doesNotHaveBean(EntityManagerFactory.class)
            .doesNotHaveBean(JPA_AUDITING_HANDLER)
            .doesNotHaveBean(JPA_MAPPING_CONTEXT));
    }

    @Test
    void shouldEnableJpaAuditingWhenHibernateRuns() {

        jpaApplication.run(context -> assertThat(context).hasNotFailed()
            .hasBean(JPA_AUDITING_HANDLER)
            .hasSingleBean(AuditingHandler.class));
    }

    @Test
    void shouldStampTheCreationDateOfPersistedEntity() {

        jpaApplication.run(context -> {

            try (EntityManager entityManager = context.getBean(EntityManagerFactory.class).createEntityManager()) {

                entityManager.getTransaction().begin();
                entityManager.persist(new AuditedRecord(RECORD_ID));
                entityManager.getTransaction().commit();
                entityManager.clear();

                assertThat(entityManager.find(AuditedRecord.class, RECORD_ID).getCreatedAt()).isNotNull();
            }
        });
    }

    /**
     * Marks this package as the application's package, so Hibernate
     * finds {@link AuditedRecord}.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    @AutoConfigurationPackage
    static class EntityPackage {}
}

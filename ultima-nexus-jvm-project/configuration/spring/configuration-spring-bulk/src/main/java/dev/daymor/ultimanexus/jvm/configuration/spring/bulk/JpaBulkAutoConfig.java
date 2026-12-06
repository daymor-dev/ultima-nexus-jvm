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

package dev.daymor.ultimanexus.jvm.configuration.spring.bulk;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceException;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.dao.DataAccessException;
import org.springframework.orm.jpa.EntityManagerFactoryUtils;
import org.springframework.orm.jpa.JpaSystemException;
import org.springframework.orm.jpa.SharedEntityManagerCreator;

/**
 * The JPA part of the bulk wiring, present only when JPA is on the classpath: a {@link BulkItemFlush} flushing the
 * shared transaction-aware entity manager, and the startup diagnostics for JDBC batching.
 *
 * <p>
 * It is a configuration of its own, selected by the class names in {@code @ConditionalOnClass}, so an application with
 * no JPA jar never loads a JPA type from this module.
 * </p>
 *
 * {@snippet :
 *
 * BulkItemFlush flush = new JpaBulkAutoConfig().bulkItemFlush(entityManagerFactory);
 * }
 *
 * @author Malcolm Rozé
 * @see    BulkAutoConfig
 * @since  0.9.0
 */
@AutoConfiguration(afterName = "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration")
@ConditionalOnClass(name = {
    "jakarta.persistence.EntityManagerFactory", "org.springframework.orm.jpa.SharedEntityManagerCreator"
})
public class JpaBulkAutoConfig {

    /**
     * Flushes the shared transaction-aware entity manager after each item, translating a persistence failure into
     * Spring's data-access hierarchy.
     *
     * @param  entityManagerFactory the application's JPA factory.
     * @return                      the flush.
     */
    @Bean
    @ConditionalOnBean(EntityManagerFactory.class)
    @ConditionalOnMissingBean
    public BulkItemFlush bulkItemFlush(final EntityManagerFactory entityManagerFactory) {

        final EntityManager shared = SharedEntityManagerCreator.createSharedEntityManager(entityManagerFactory);
        return () -> flush(shared);
    }

    /**
     * Startup diagnostics that warn when the persistence configuration defeats JDBC batching for bulk inserts: a low
     * {@code hibernate.jdbc.batch_size}, or entities using {@code GenerationType.IDENTITY}. Logs nothing when the
     * configuration is sound.
     *
     * @param  entityManagerFactory the application's JPA factory.
     * @return                      the diagnostics bean.
     */
    @Bean
    @ConditionalOnBean(EntityManagerFactory.class)
    @ConditionalOnMissingBean
    public BulkBatchingDiagnostics bulkBatchingDiagnostics(final EntityManagerFactory entityManagerFactory) {

        return new BulkBatchingDiagnostics(entityManagerFactory);
    }

    static void flush(final EntityManager shared) {

        try {

            shared.flush();
        } catch (final PersistenceException failure) {

            final DataAccessException translated
                = EntityManagerFactoryUtils.convertJpaAccessExceptionIfPossible(failure);

            if (translated == null) {

                throw new JpaSystemException(failure);
            }
            throw translated;
        }
    }
}

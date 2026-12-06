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

package dev.daymor.ultimanexus.jvm.test.functional.spring.jpa;

import java.util.Map;

import jakarta.persistence.EntityManagerFactory;

import org.hibernate.cfg.AvailableSettings;
import org.springframework.boot.hibernate.autoconfigure.HibernatePropertiesCustomizer;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Test configuration that counts the SQL statements Hibernate issues over a
 * measured block, so functional tests can detect the N+1 query problem
 * deterministically — including under parallel execution.
 *
 * <p>
 * One {@link CountingStatementInspector} is installed per application
 * {@code SessionFactory} through a {@link HibernatePropertiesCustomizer}. Unlike
 * the global Hibernate {@code Statistics} counter, the inspector counts each
 * statement at prepare time on the executing thread (including a server worker
 * thread serving an HTTP request) within an armed, lock-serialised window, so
 * there is no read-after-write race when an assertion drives a read endpoint
 * over HTTP. Because the inspector is per context — resolved from the entity
 * manager factory under test — measurements running concurrently against
 * different cached contexts never share counting state.
 * </p>
 *
 * <p>
 * Import this configuration alongside
 * {@link dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig} when
 * an FT exercises a read endpoint that should benefit from {@code ?expand=...}
 * eager fetching:
 * </p>
 *
 * {@snippet :
 * @SpringBootTest
 * @Import({
 *     PostgresContainerTestConfig.class, HibernateStatisticsTestConfig.class
 * })
 * class CompanyExpandFT {
 *
 *     @Autowired
 *     EntityManagerFactory emf;
 *
 *     @Test
 *     void shouldNotIssueExtraQueryWhenExpandIsRequested() {
 *
 *         HibernateStatisticsTestConfig.assertQueryCount(emf, 1,
 *             () -> client.get().uri("/companies?expand=address").exchange());
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@TestConfiguration(proxyBeanMethods = false)
public class HibernateStatisticsTestConfig {

    /**
     * Registers a {@link CountingStatementInspector} on the application's
     * {@code SessionFactory} so {@link #assertQueryCount} reads a race-free,
     * per-context statement count.
     *
     * @return the Hibernate properties customizer installing the inspector.
     */
    @Bean
    public HibernatePropertiesCustomizer countingStatementInspectorCustomizer() {

        final CountingStatementInspector inspector = new CountingStatementInspector();
        return (final Map<String, Object> properties) -> properties.put(AvailableSettings.STATEMENT_INSPECTOR,
            inspector);
    }

    /**
     * Runs the given block and asserts that exactly
     * {@code expectedQueryCount} prepared statements were issued. Use this to
     * lock down the SELECT count for a single read endpoint regardless of page
     * size, proving that an {@code @EntityGraph} (or wire-form
     * {@code ?expand=}) actually prevents N+1.
     *
     * @param entityManagerFactory The application's JPA factory.
     * @param expectedQueryCount   The exact prepared-statement count expected
     *                             during the block.
     * @param block                The code under measurement.
     */
    public static void assertQueryCount(
        final EntityManagerFactory entityManagerFactory, final long expectedQueryCount, final Runnable block) {

        final Object inspector = entityManagerFactory.getProperties().get(AvailableSettings.STATEMENT_INSPECTOR);

        if (!(inspector instanceof final CountingStatementInspector counting)) {

            throw new IllegalStateException(
                "CountingStatementInspector is not installed — import HibernateStatisticsTestConfig");
        }
        final long observed = counting.measure(block);
        assertThat(observed).as("expected %d prepared statements but observed N+1 or under-fetch", expectedQueryCount)
            .isEqualTo(expectedQueryCount);
    }
}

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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.FetchPlan;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.jpa.HibernateStatisticsTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Programmatic functional test demonstrating that a custom caller (no
 * HTTP endpoint involved) can build a {@link FindAllQuery} with a
 * {@link FetchPlan} and call the generated repository directly to obtain
 * a page with eagerly-fetched {@code @ManyToOne} relationships.
 *
 * <p>
 * The test bypasses the Spring MVC controller stack entirely, proving
 * the fetch-graph mechanism is wired into the persistence layer (not the
 * web layer) and works for any non-HTTP caller — background jobs,
 * scheduled pickTasks, batch processors. This is a white-box repository call
 * that the black-box HTTP harness cannot express, so it lives in the
 * customized example rather than the pure-annotation tier.
 * </p>
 *
 * <p>
 * Asserts the exact prepared-statement count via Hibernate
 * {@link org.hibernate.stat.Statistics} so the absence of N+1 queries is
 * detected deterministically: with the {@code project} relationship in
 * the fetch plan, the whole page loads in a single statement.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest
@Import({
    PostgresContainerTestConfig.class, HibernateStatisticsTestConfig.class
})
@ActiveProfiles("test")
class PickTaskProgrammaticFetchPlanFT {

    /** Project name prefix shared by the seeded projects. */
    private static final String PROJECT_PREFIX = "Apollo";

    /** First pickTask description. */
    private static final String DESIGN = "Design";

    /** Second pickTask description. */
    private static final String BUILD = "Build";

    /** Third pickTask description. */
    private static final String SHIP = "Ship";

    /** Page size used by the programmatic page request. */
    private static final int PAGE_SIZE = 50;

    /** Expected exact prepared-statement count when the fetch plan is honoured. */
    private static final long EXPECTED_QUERY_COUNT = 1L;

    /** Expected number of seeded pickTasks returned by the programmatic page request. */
    private static final int EXPECTED_TASK_COUNT = 3;

    /** Generated repository injected directly — bypasses the HTTP layer. */
    @Autowired
    private PickTaskRepository pickTaskRepository;

    /** Entity manager factory used to seed test data and read Hibernate statistics. */
    @Autowired
    private EntityManagerFactory emf;

    @BeforeEach
    void setUp() {

        try (EntityManager em = emf.createEntityManager()) {

            em.getTransaction().begin();
            em.createQuery("delete from PickTaskEntity").executeUpdate();
            em.createQuery("delete from ProjectEntity").executeUpdate();

            final ProjectEntity apolloOne = persistProject(em, PROJECT_PREFIX + " One");
            final ProjectEntity apolloTwo = persistProject(em, PROJECT_PREFIX + " Two");

            persistTask(em, DESIGN, apolloOne);
            persistTask(em, BUILD, apolloOne);
            persistTask(em, SHIP, apolloTwo);

            em.getTransaction().commit();
        }
    }

    @Test
    void shouldHonourProgrammaticFetchPlanWhenCustomCallerHitsRepositoryDirectly() {

        final FindAllQuery<PickTaskEntity> query = new FindAllQuery<>(PageRequest.ofPage(1, PAGE_SIZE, false),
            Order.unsorted(), FetchPlan.of(PickTaskFetchPaths.PROJECT));

        HibernateStatisticsTestConfig.assertQueryCount(emf, EXPECTED_QUERY_COUNT, () -> {

            final Page<PickTaskEntity> page = pickTaskRepository.findAll(query);

            assertThat(page.content()).hasSize(EXPECTED_TASK_COUNT);

            for (final PickTaskEntity pickTask: page.content()) {

                assertThat(pickTask.getProject()).isNotNull();
                assertThat(pickTask.getProject().getName()).startsWith(PROJECT_PREFIX);
            }
        });
    }

    private static ProjectEntity persistProject(final EntityManager em, final String name) {

        final ProjectEntity project = ProjectEntity.builder().name(name).build();
        em.persist(project);
        return project;
    }

    private static void persistTask(final EntityManager em, final String description, final ProjectEntity project) {

        em.persist(PickTaskEntity.builder().description(description).project(project).build());
    }
}

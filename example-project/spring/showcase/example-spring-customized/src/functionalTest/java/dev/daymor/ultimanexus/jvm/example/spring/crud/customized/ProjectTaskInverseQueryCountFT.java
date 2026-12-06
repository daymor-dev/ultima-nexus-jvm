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

import java.util.UUID;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.AuthenticatedFtTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.jpa.HibernateStatisticsTestConfig;

/**
 * Functional test proving the inverse-relationship filter
 * ({@code GET /projects?pickTasksIdEq=<pickTaskId>}) is satisfied by a single
 * prepared statement (no N+1) on a cold persistence cache.
 *
 * <p>
 * The generated {@code FTRelationshipTraversalTest} suite seeds its
 * dataset and reads it back inside the same test, warming the
 * persistence cache before the read runs — so it asserts only the
 * functional inverse-filter contract, not an exact prepared-statement
 * count. This hand-written test seeds the owner / target rows directly
 * through a committed-and-closed {@link EntityManager}, giving a
 * deterministic cold-cache window in which the inverse
 * {@code EXISTS (SELECT 1 FROM PickTaskEntity t WHERE t.project = root AND
 * t.id = :pickTaskId)} subquery runs exactly once.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import({
    PostgresContainerTestConfig.class, HibernateStatisticsTestConfig.class, AuthenticatedFtTestConfig.class
})
@ActiveProfiles("test")
class ProjectTaskInverseQueryCountFT {

    /** Name of the seeded project owning the looked-up pickTask. */
    private static final String PROJECT_NAME = "Atlas";

    /** Description of the seeded pickTask whose id drives the inverse filter. */
    private static final String PICK_TASK_DESCRIPTION = "Inverse query-count probe";

    /** JSON path expression for the page-content array length. */
    private static final String CONTENT_LENGTH_PATH = "$.content.length()";

    /** HTTP base path for the generated project controller. */
    private static final String PROJECTS_PATH = "/api/projects";

    /** Wire-form query fragment carrying the inverse-side {@code pickTasksIdEq} component. */
    private static final String PICK_TASKS_ID_EQ_QUERY = "?pickTasksIdEq=";

    /** Status code for HTTP 200 responses. */
    private static final int HTTP_OK = 200;

    /** Number of projects expected to match the seeded pickTask's id. */
    private static final int MATCHING_PROJECT_COUNT = 1;

    /** Expected exact prepared-statement count (one inverse EXISTS-subquery SELECT). */
    private static final long EXPECTED_QUERY_COUNT = 1L;

    /** REST test client wired to the running application. */
    @Autowired
    private RestTestClient client;

    /** Entity manager factory used to seed and clean test data. */
    @Autowired
    private EntityManagerFactory emf;

    /** Id of the seeded pickTask; resolved during {@link #setUp()}. */
    private UUID pickTaskId;

    @BeforeEach
    void setUp() {

        try (EntityManager em = emf.createEntityManager()) {

            em.getTransaction().begin();
            em.createQuery("delete from PickTaskEntity").executeUpdate();
            em.createQuery("delete from ProjectEntity").executeUpdate();

            final ProjectEntity project = ProjectEntity.builder().name(PROJECT_NAME).build();
            em.persist(project);
            final PickTaskEntity pickTask
                = PickTaskEntity.builder().description(PICK_TASK_DESCRIPTION).project(project).build();
            em.persist(pickTask);
            pickTaskId = pickTask.getId();
            em.getTransaction().commit();
        }
    }

    @Test
    void shouldExecuteSinglePreparedStatementForInverseFilteredFind() {

        HibernateStatisticsTestConfig.assertQueryCount(emf, EXPECTED_QUERY_COUNT,
            () -> client.get()
                .uri(PROJECTS_PATH + PICK_TASKS_ID_EQ_QUERY + pickTaskId)
                .exchange()
                .expectStatus()
                .isEqualTo(HTTP_OK)
                .expectBody()
                .jsonPath(CONTENT_LENGTH_PATH)
                .isEqualTo(MATCHING_PROJECT_COUNT));
    }
}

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

import org.junit.jupiter.api.AfterEach;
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
 * Functional test proving the {@code @ManyToMany} find-linked and
 * count sub-resources are each satisfied by a single prepared
 * statement (no N+1) on a cold persistence cache.
 *
 * <p>
 * The generated {@code FTRelationshipFindLinkedTest} suite seeds its
 * links through the public {@code PUT} link API, which warms the
 * persistence cache before the read runs — so it asserts only the
 * functional read contract, not an exact prepared-statement count.
 * This hand-written test seeds the join rows directly through a
 * {@link EntityManager} that is committed and closed before the
 * read, giving a deterministic cold-cache window in which the
 * {@code EXISTS}-subquery {@code Specification} backing both
 * endpoints runs exactly once.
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
class CompanyLabelsLinkedQueryCountFT {

    /** Acme name used by the seeded company linked to all labels. */
    private static final String ACME_NAME = "Acme";

    /** First label used by the seeded links. */
    private static final String PREMIUM = "premium";

    /** Second label used by the seeded links. */
    private static final String ENTERPRISE = "enterprise";

    /** Third label used by the seeded links. */
    private static final String FREE = "free";

    /** JSON path expression for the page-content array length. */
    private static final String CONTENT_LENGTH_PATH = "$.content.length()";

    /** Number of labels linked to the seeded acme company. */
    private static final int LINKED_LABEL_COUNT = 3;

    /** Status code for HTTP 200 responses. */
    private static final int HTTP_OK = 200;

    /** Expected exact prepared-statement count for a single linked read (one EXISTS-subquery SELECT). */
    private static final long EXPECTED_QUERY_COUNT = 1L;

    /** Native delete of the many-to-many join rows, which the FK forces to go before the owners. */
    private static final String DELETE_JOIN_ROWS = "delete from company_label";

    /** JPQL delete of the seeded companies. */
    private static final String DELETE_COMPANIES = "delete from CompanyEntity";

    /** JPQL delete of the seeded labels. */
    private static final String DELETE_LABELS = "delete from LabelEntity";

    /** HTTP path template for the find-linked-labels sub-resource. */
    private static final String COMPANY_LABELS_PATH = "/api/companies/{id}/labels";

    /** HTTP path template for the count-linked-labels sub-resource. */
    private static final String COMPANY_LABELS_COUNT_PATH = "/api/companies/{id}/labels/count";

    /** REST test client wired to the running application. */
    @Autowired
    private RestTestClient client;

    /** Entity manager factory used to seed and clean test data. */
    @Autowired
    private EntityManagerFactory emf;

    /** Identifier of the seeded acme company linked to all three labels. */
    private UUID acmeId;

    @BeforeEach
    void setUp() {

        try (EntityManager em = emf.createEntityManager()) {

            em.getTransaction().begin();
            clear(em);

            final LabelEntity premium = persistLabel(em, PREMIUM);
            final LabelEntity enterprise = persistLabel(em, ENTERPRISE);
            final LabelEntity free = persistLabel(em, FREE);

            final CompanyEntity acme = CompanyEntity.builder().name(ACME_NAME).status(CompanyStatus.ACTIVE).build();
            em.persist(acme);
            em.persist(new CompanyLabelEntity(acme, premium));
            em.persist(new CompanyLabelEntity(acme, enterprise));
            em.persist(new CompanyLabelEntity(acme, free));
            acmeId = acme.getId();
            em.getTransaction().commit();
        }
    }

    /**
     * The join rows this test seeds reference {@code company}, so leaving them behind makes any
     * later test that clears {@code CompanyEntity} fail on the foreign key. The suite shares one
     * database, so the seeding test owns the cleanup.
     */
    @AfterEach
    void tearDown() {

        try (EntityManager em = emf.createEntityManager()) {

            em.getTransaction().begin();
            clear(em);
            em.getTransaction().commit();
        }
    }

    private static void clear(final EntityManager em) {

        em.createNativeQuery(DELETE_JOIN_ROWS).executeUpdate();
        em.createQuery(DELETE_COMPANIES).executeUpdate();
        em.createQuery(DELETE_LABELS).executeUpdate();
    }

    @Test
    void shouldExecuteSinglePreparedStatementWhenFindLinkedRuns() {

        HibernateStatisticsTestConfig.assertQueryCount(emf, EXPECTED_QUERY_COUNT,
            () -> client.get()
                .uri(COMPANY_LABELS_PATH, acmeId)
                .exchange()
                .expectStatus()
                .isEqualTo(HTTP_OK)
                .expectBody()
                .jsonPath(CONTENT_LENGTH_PATH)
                .isEqualTo(LINKED_LABEL_COUNT));
    }

    @Test
    void shouldExecuteSinglePreparedStatementWhenCountLinkedRuns() {

        HibernateStatisticsTestConfig.assertQueryCount(emf, EXPECTED_QUERY_COUNT,
            () -> client.get()
                .uri(COMPANY_LABELS_COUNT_PATH, acmeId)
                .exchange()
                .expectStatus()
                .isEqualTo(HTTP_OK)
                .expectBody(Long.class)
                .isEqualTo((long) LINKED_LABEL_COUNT));
    }

    private static LabelEntity persistLabel(final EntityManager em, final String label) {

        final LabelEntity entity = LabelEntity.builder().label(label).build();
        em.persist(entity);
        return entity;
    }
}

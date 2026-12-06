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

import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.application.contract.link.LinkAttempt;
import dev.daymor.ultimanexus.jvm.application.contract.link.LinkGuard;
import dev.daymor.ultimanexus.jvm.application.contract.writable.WriteAttempt;
import dev.daymor.ultimanexus.jvm.application.contract.writable.WriteGuard;
import dev.daymor.ultimanexus.jvm.application.exception.DomainInvariantException;
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.AuthenticatedFtTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves {@link WriteGuard} and {@link LinkGuard} beans veto generated blocking writes with rules no
 * declarative constraint can state: a company name is unique regardless of case, and a retired label cannot
 * be linked to any company.
 *
 * <p>
 * Each rule reads other rows through JPA inside the write's transaction and refuses with {@code 422}. Each
 * test asserts both halves — the refused write left nothing, the allowed one went through — so a guard that
 * refused everything would fail too.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import({
    PostgresContainerTestConfig.class, AuthenticatedFtTestConfig.class, WriteGuardFT.GuardConfig.class
})
@ActiveProfiles("test")
class WriteGuardFT {

    /** The name prefix every company this test creates carries, so the cleanup removes only its own. */
    private static final String PREFIX = "Guarded-";

    /** The LIKE pattern matching every name this test creates. */
    private static final String PREFIX_PATTERN = PREFIX + "%";

    /** The named parameter carrying that pattern. */
    private static final String PREFIX_PARAM = "prefix";

    /** A company's name, as the request body and the queries name it. */
    private static final String NAME = "name";

    /** Counts the companies named as given, ignoring case. */
    private static final String COUNT_NAMED_IGNORING_CASE
        = "select count(c) from CompanyEntity c where lower(c.name) = lower(:name)";

    /** The label the link guard refuses. */
    private static final String RETIRED = "retired";

    /** The company collection. */
    private static final String COMPANIES = "/api/companies";

    /** The link endpoint. */
    private static final String LINK = COMPANIES + "/{id}/labels/{targetId}";

    /** REST test client wired to the running application. */
    @Autowired
    private RestTestClient client;

    /** Entity manager factory used to seed, inspect and clean. */
    @Autowired
    private EntityManagerFactory emf;

    @AfterEach
    void tearDown() {

        try (EntityManager em = emf.createEntityManager()) {

            em.getTransaction().begin();
            em.createNativeQuery(
                "delete from company_label where company_id in (select id from company where name like :prefix)")
                .setParameter(PREFIX_PARAM, PREFIX_PATTERN)
                .executeUpdate();
            em.createQuery("delete from CompanyEntity c where c.name like :prefix")
                .setParameter(PREFIX_PARAM, PREFIX_PATTERN)
                .executeUpdate();
            em.createQuery("delete from LabelEntity l where l.label like :prefix")
                .setParameter(PREFIX_PARAM, PREFIX_PATTERN)
                .executeUpdate();
            em.getTransaction().commit();
        }
    }

    @Test
    void shouldRefuseCreateWhenNameDiffersOnlyInCase() {

        final String name = PREFIX + UUID.randomUUID();

        create(name).expectStatus().isEqualTo(HttpStatus.CREATED);
        create(name.toUpperCase(Locale.ROOT)).expectStatus()
            .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
            .expectBody()
            .jsonPath("$.detail")
            .isEqualTo(GuardConfig.DUPLICATE_NAME);

        assertThat(countNamedIgnoringCase(name)).isEqualTo(1L);
    }

    @Test
    void shouldRefuseLinkingRetiredLabelAndLinkActiveOne() {

        final UUID company = persistCompany(PREFIX + UUID.randomUUID());
        final UUID retired = persistLabel(PREFIX + RETIRED);
        final UUID active = persistLabel(PREFIX + "active");

        client.put().uri(LINK, company, retired).exchange().expectStatus().isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        client.put().uri(LINK, company, active).exchange().expectStatus().is2xxSuccessful();

        assertThat(linkCount(company)).isEqualTo(1L);
    }

    private RestTestClient.ResponseSpec create(final String name) {

        return client.post().uri(COMPANIES).body(Map.of(NAME, name, "status", "ACTIVE")).exchange();
    }

    private long countNamedIgnoringCase(final String name) {

        try (EntityManager em = emf.createEntityManager()) {

            return em.createQuery(COUNT_NAMED_IGNORING_CASE, Long.class).setParameter(NAME, name).getSingleResult();
        }
    }

    private long linkCount(final UUID company) {

        try (EntityManager em = emf.createEntityManager()) {

            return ((Number) em.createNativeQuery("select count(*) from company_label where company_id = :company")
                .setParameter("company", company)
                .getSingleResult()).longValue();
        }
    }

    private UUID persistCompany(final String name) {

        try (EntityManager em = emf.createEntityManager()) {

            em.getTransaction().begin();
            final CompanyEntity company = CompanyEntity.builder().name(name).status(CompanyStatus.ACTIVE).build();
            em.persist(company);
            em.getTransaction().commit();
            return company.getId();
        }
    }

    private UUID persistLabel(final String label) {

        try (EntityManager em = emf.createEntityManager()) {

            em.getTransaction().begin();
            final LabelEntity entity = LabelEntity.builder().label(label).build();
            em.persist(entity);
            em.getTransaction().commit();
            return entity.getId();
        }
    }

    /**
     * Declares the guards the way an application would: beans typed with what they guard.
     */
    @TestConfiguration(proxyBeanMethods = false)
    static class GuardConfig {

        /** The refusal a case-insensitive duplicate name gets. */
        static final String DUPLICATE_NAME = "Another company already uses this name";

        /** The refusal linking a retired label gets. */
        static final String RETIRED_LABEL = "A retired label cannot be given to a company";

        @Bean
        WriteGuard<UUID, CompanyEntity> companyNameGuard(final EntityManager entityManager) {

            return attempt -> {

                if (attempt instanceof WriteAttempt.Create(CompanyEntity company)
                    && entityManager.createQuery(COUNT_NAMED_IGNORING_CASE, Long.class)
                        .setParameter(NAME, company.getName())
                        .getSingleResult()
                        > 0) {

                    throw new DomainInvariantException(DUPLICATE_NAME);
                }
            };
        }

        @Bean
        LinkGuard<CompanyLabelId> retiredLabelGuard(final EntityManager entityManager) {

            return attempt -> {

                if (attempt instanceof LinkAttempt.Link(CompanyLabelId key)
                    && entityManager.find(LabelEntity.class, key.getLabelId()).getLabel().endsWith(RETIRED)) {

                    throw new DomainInvariantException(RETIRED_LABEL);
                }
            };
        }
    }
}

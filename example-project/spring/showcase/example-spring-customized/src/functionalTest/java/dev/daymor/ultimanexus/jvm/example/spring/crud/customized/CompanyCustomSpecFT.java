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
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.AuthenticatedFtTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

/**
 * End-to-end functional test verifying the custom-specification
 * escape hatch: a user-defined {@code @Bean Specification<E>}
 * named {@code {entity}CustomSpec} is composed via
 * {@code Specification.and(...)} on top of every typed-record
 * filter request, letting callers layer tenant scoping, soft-delete
 * filters, or contextual access checks without expressing them
 * as {@code FilterCriterion} values.
 *
 * <p>
 * Here the custom spec excludes the {@code Globex} company. The
 * unfiltered endpoint should therefore return only the three
 * acme companies; a filter for {@code Globex} alone should return
 * an empty page (the custom spec wins via {@code AND}).
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import({
    PostgresContainerTestConfig.class, CompanyCustomSpecFT.CustomSpecConfig.class, AuthenticatedFtTestConfig.class
})
@ActiveProfiles("test")
class CompanyCustomSpecFT {

    /** Common prefix used by the seeded acme companies. */
    private static final String ACME_PREFIX = "Acme";

    /** Name of the company excluded by the custom spec. */
    private static final String GLOBEX_NAME = "Globex";

    /** The HTTP base path for the generated controller. */
    private static final String COMPANIES_PATH = "/api/companies";

    /** JSON path expression for the page-content array length. */
    private static final String CONTENT_LENGTH_PATH = "$.content.length()";

    /** Status code for HTTP 200 responses. */
    private static final int HTTP_OK = 200;

    /** Expected count of acme companies in the seeded data. */
    private static final int ACME_COMPANY_COUNT = 3;

    /** REST test client wired to the running application. */
    @Autowired
    private RestTestClient client;

    /** Entity manager factory used to seed and clean test data. */
    @Autowired
    private EntityManagerFactory emf;

    @BeforeEach
    void setUp() {

        try (EntityManager em = emf.createEntityManager()) {

            em.getTransaction().begin();
            em.createQuery("delete from CompanyEntity").executeUpdate();
            em.persist(CompanyEntity.builder().name(ACME_PREFIX + " Industries").status(CompanyStatus.ACTIVE).build());
            em.persist(CompanyEntity.builder().name(ACME_PREFIX + " Holdings").status(CompanyStatus.ACTIVE).build());
            em.persist(CompanyEntity.builder().name(ACME_PREFIX + " Logistics").status(CompanyStatus.INACTIVE).build());
            em.persist(CompanyEntity.builder().name(GLOBEX_NAME).status(CompanyStatus.ACTIVE).build());
            em.getTransaction().commit();
        }
    }

    @Test
    void shouldExcludeGlobexFromUnfilteredPageWhenCustomSpecIsRegistered() {

        client.get()
            .uri(COMPANIES_PATH)
            .exchange()
            .expectStatus()
            .isEqualTo(HTTP_OK)
            .expectBody()
            .jsonPath(CONTENT_LENGTH_PATH)
            .isEqualTo(ACME_COMPANY_COUNT);
    }

    @Test
    void shouldExcludeGlobexEvenWhenTypedFilterMatchesItDirectly() {

        client.get()
            .uri(COMPANIES_PATH + "?nameEq=" + GLOBEX_NAME)
            .exchange()
            .expectStatus()
            .isEqualTo(HTTP_OK)
            .expectBody()
            .jsonPath(CONTENT_LENGTH_PATH)
            .isEqualTo(0);
    }

    /**
     * Test configuration registering the custom specification.
     * Spring discovers the bean via the qualifier
     * {@code companyCustomSpec} declared on the generated
     * {@code CompanyCustomSpecResolver}.
     */
    @TestConfiguration
    static class CustomSpecConfig {

        /**
         * Provides a custom specification that excludes Globex from all queries.
         *
         * @return the custom specification.
         */
        @Bean
        Specification<CompanyEntity> companyCustomSpec() {

            return (root, query, builder) -> builder.notEqual(root.get("name"), GLOBEX_NAME);
        }
    }
}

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

import dev.daymor.ultimanexus.jvm.application.contract.filter.path.FilterPredicates;
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.AuthenticatedFtTestConfig;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter.Specifications;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

/**
 * End-to-end functional test verifying the type-safe path DSL
 * routed through the {@code customSpec} escape hatch: a user
 * composes a {@code FilterPredicate} from generated
 * {@code {Entity}Paths} constants and feeds it to
 * {@link Specifications#from} to obtain a Spring Data
 * {@code Specification<E>}, then registers that spec via the
 * {@code companyCustomSpec} bean qualifier exactly as a
 * hand-rolled lambda would.
 *
 * <p>
 * Demonstrates the same exclude-{@code Globex} semantics as
 * {@link CompanyCustomSpecFT}, but expressed through the path-DSL
 * — no hand-written {@code (root, query, builder)} lambdas, no
 * stringly-typed property paths, and no risk of typo'd field
 * names compiling.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import({
    PostgresContainerTestConfig.class, CompanyPathsCustomSpecFT.PathsCustomSpecConfig.class,
    AuthenticatedFtTestConfig.class
})
@ActiveProfiles("test")
class CompanyPathsCustomSpecFT {

    /** Common prefix used by the seeded acme companies. */
    private static final String ACME_PREFIX = "Acme";

    /** Name of the company excluded by the path-DSL custom spec. */
    private static final String GLOBEX_NAME = "Globex";

    /** The HTTP base path for the generated controller. */
    private static final String COMPANIES_PATH = "/api/companies";

    /** Springfield city name reused across address fixtures. */
    private static final String SPRINGFIELD = "Springfield";

    /** JSON path expression for the page-content array length. */
    private static final String CONTENT_LENGTH_PATH = "$.content.length()";

    /** Status code for HTTP 200 responses. */
    private static final int HTTP_OK = 200;

    /** Expected count of acme companies in the seeded data. */
    private static final int ACME_COMPANY_COUNT = 3;

    /** Expected count of acme companies whose address city is Springfield. */
    private static final int SPRINGFIELD_ACME_COUNT = 2;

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
            em.persist(CompanyEntity.builder()
                .name(ACME_PREFIX + " Industries")
                .status(CompanyStatus.ACTIVE)
                .address(new Address("Main Street", SPRINGFIELD, "00001"))
                .build());
            em.persist(CompanyEntity.builder()
                .name(ACME_PREFIX + " Holdings")
                .status(CompanyStatus.ACTIVE)
                .address(new Address("Second Avenue", SPRINGFIELD, "00002"))
                .build());
            em.persist(CompanyEntity.builder()
                .name(ACME_PREFIX + " Logistics")
                .status(CompanyStatus.INACTIVE)
                .address(new Address("Third Boulevard", "Shelbyville", "00003"))
                .build());
            em.persist(CompanyEntity.builder()
                .name(GLOBEX_NAME)
                .status(CompanyStatus.ACTIVE)
                .address(new Address("Fourth Lane", "Capital City", "00004"))
                .build());
            em.getTransaction().commit();
        }
    }

    @Test
    void shouldExcludeGlobexFromUnfilteredPageWhenPathDslCustomSpecIsRegistered() {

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
    void shouldComposePathDslCustomSpecWithTypedFilterRequest() {

        client.get()
            .uri(COMPANIES_PATH + "?addressCityEq=" + SPRINGFIELD)
            .exchange()
            .expectStatus()
            .isEqualTo(HTTP_OK)
            .expectBody()
            .jsonPath(CONTENT_LENGTH_PATH)
            .isEqualTo(SPRINGFIELD_ACME_COUNT);
    }

    /**
     * Test configuration registering a path-DSL custom spec.
     *
     * <p>
     * The bean composes a multi-leaf predicate with
     * {@link FilterPredicates#and} over generated
     * {@link CompanyPaths} constants and converts it to a Spring
     * Data {@code Specification<CompanyEntity>} via
     * {@link Specifications#from}. The resolver discovers the bean
     * by qualifier {@code companyCustomSpec}.
     * </p>
     */
    @TestConfiguration
    static class PathsCustomSpecConfig {

        /**
         * Provides a path-DSL custom specification that excludes Globex
         * and restricts results to names starting with the Acme prefix.
         *
         * @return the custom specification.
         */
        @Bean
        Specification<CompanyEntity> companyCustomSpec() {

            return Specifications.from(FilterPredicates.and(FilterPredicates.not(CompanyPaths.NAME.eq(GLOBEX_NAME)),
                CompanyPaths.NAME.startsWith(ACME_PREFIX)));
        }
    }
}

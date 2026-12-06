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

import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.AuthenticatedFtTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test for the hand-written
 * {@link CompanySearchController} that complements the generated
 * CRUD stack with a custom name-search endpoint flowing through a
 * hand-written {@link CompanySearchService} and
 * {@link CompanySearchRepository}.
 *
 * <p>
 * Verifies that a custom controller / service / repository chain
 * coexists with the generated stack without clashes — same
 * {@code /companies} base path, different sub-route
 * ({@code /companies/search?name=...}).
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import({
    PostgresContainerTestConfig.class, AuthenticatedFtTestConfig.class
})
@ActiveProfiles("test")
class CompanySearchFT {

    /** The hand-written search endpoint. */
    private static final String SEARCH_PATH = "/api/companies/search";

    /** The seeded acme name. */
    private static final String ACME = "Acme";

    /** The seeded contoso name. */
    private static final String CONTOSO = "Contoso";

    /** HTTP status code for OK responses. */
    private static final int HTTP_OK = 200;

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
            em.persist(CompanyEntity.builder().name(ACME).status(CompanyStatus.ACTIVE).build());
            em.persist(CompanyEntity.builder().name(CONTOSO).status(CompanyStatus.ACTIVE).build());
            em.getTransaction().commit();
        }
    }

    @Test
    void shouldReturnMatchingCompaniesWhenNameMatchesSeededRow() {

        final List<CompanyEntity> response = client.get()
            .uri(SEARCH_PATH + "?name=" + ACME)
            .exchange()
            .expectStatus()
            .isEqualTo(HTTP_OK)
            .expectBody(new ParameterizedTypeReference<List<CompanyEntity>>() {})
            .returnResult()
            .getResponseBody();

        assertThat(response).isNotNull().hasSize(1);
        assertThat(response.get(0).getName()).isEqualTo(ACME);
    }

    @Test
    void shouldReturnEmptyListWhenNameDoesNotMatchAnySeededRow() {

        final List<CompanyEntity> response = client.get()
            .uri(SEARCH_PATH + "?name=DoesNotExist")
            .exchange()
            .expectStatus()
            .isEqualTo(HTTP_OK)
            .expectBody(new ParameterizedTypeReference<List<CompanyEntity>>() {})
            .returnResult()
            .getResponseBody();

        assertThat(response).isNotNull().isEmpty();
    }
}

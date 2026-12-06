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

package dev.daymor.ultimanexus.jvm.example.spring.crud.application;

import java.util.Map;

import jakarta.persistence.EntityManagerFactory;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.client.HttpTestClient;
import dev.daymor.ultimanexus.jvm.test.functional.spring.client.HttpTestClients;
import dev.daymor.ultimanexus.jvm.test.functional.spring.exception.FTExceptionHandlerTest;
import dev.daymor.ultimanexus.jvm.test.functional.spring.jpa.FTJpaTestBase;
import dev.daymor.ultimanexus.jvm.test.functional.spring.readable.FTExistsByIdTest;
import dev.daymor.ultimanexus.jvm.test.functional.spring.readable.FTFindByIdTest;
import dev.daymor.ultimanexus.jvm.test.functional.spring.writable.FTDeleteByIdNotFoundTest;
import dev.daymor.ultimanexus.jvm.test.functional.spring.writable.FTSaveTest;
import dev.daymor.ultimanexus.jvm.test.functional.spring.writable.FTUpdateByIdNotFoundTest;

/**
 * End-to-end functional test for the company CRUD REST API and
 * exception handling, exercising find-by-ID, exists-by-ID, save,
 * update-by-ID, delete-by-ID, and error responses against a real
 * PostgreSQL database via Testcontainers and the full Spring Boot
 * application stack.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(PostgresContainerTestConfig.class)
// The framework's filter chain is on by default and ends in anyRequest().authenticated().
// Nothing in this application is secured, so there is no rule for it to enforce and leaving it
// on would serve every endpoint behind a credential this test has none of.
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
@ActiveProfiles("test")
class CompanyFT
    implements FTJpaTestBase, FTFindByIdTest, FTExistsByIdTest, FTSaveTest, FTUpdateByIdNotFoundTest,
    FTDeleteByIdNotFoundTest, FTExceptionHandlerTest {

    /** Non-existent UUID for 404 tests. */
    private static final String NON_EXISTENT_ID = "00000000-0000-0000-0000-000000000000";

    /** JSON prefix for building input with an ID field. */
    private static final String JSON_ID_PREFIX = "{\"id\":\"";

    /** The REST test client. */
    @Autowired
    private RestTestClient client;

    /** The entity manager factory. */
    @Autowired
    private EntityManagerFactory emf;

    /** The company repository. */
    @Autowired
    private CompanyRepository companyRepository;

    @BeforeEach
    void setUp() {

        cleanDatabase();
    }

    @Override
    public HttpTestClient getClient() {

        return HttpTestClients.of(client);
    }

    @Override
    public EntityManagerFactory getEntityManagerFactory() {

        return emf;
    }

    @Override
    public String getBasePath() {

        return "/api/companies";
    }

    @Override
    public String getValidInputJson() {

        return "{\"name\":\"Acme\",\"status\":\"ACTIVE\"}";
    }

    @Override
    public String createAndPersistEntityReturningIdPath() {

        final CompanyEntity entity = CompanyEntity.builder().name("Test Company").status(CompanyStatus.ACTIVE).build();
        final CompanyEntity saved = companyRepository.save(entity);
        return saved.getId().toString();
    }

    @Override
    public String getNonExistentIdPath() {

        return NON_EXISTENT_ID;
    }

    @Override
    public String getNotFoundRequestPath() {

        return getBasePath() + "/" + NON_EXISTENT_ID;
    }

    @Override
    public String getValidUpdateInputJson(final String idPath) {

        return JSON_ID_PREFIX + idPath + "\",\"name\":\"Updated\",\"status\":\"ACTIVE\",\"version\":0}";
    }

    @Test
    void shouldRejectSaveWithBlankNameWith400() {

        client.post()
            .uri(getBasePath())
            .contentType(MediaType.APPLICATION_JSON)
            .body(Map.<String, Object>of("name", "", "status", "ACTIVE"))
            .exchange()
            .expectStatus()
            .isBadRequest();
    }
}

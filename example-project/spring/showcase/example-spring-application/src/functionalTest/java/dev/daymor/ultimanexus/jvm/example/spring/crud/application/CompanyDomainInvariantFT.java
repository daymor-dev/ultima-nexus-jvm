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

/**
 * End-to-end functional test for the domain-invariant 422 path in
 * NONE-mode (no DTO mapper).
 *
 * <p>
 * In NONE mode the request body is deserialised straight into the
 * application-layer domain type by Jackson. The framework's
 * {@code ControllerExceptionHandler} maps the
 * {@code HttpMessageNotReadableException} that Jackson raises into
 * HTTP 422 — but only when the root cause is
 * {@link IllegalArgumentException}. Other deserialisation failures
 * (malformed JSON, unknown property, type mismatch) keep their
 * default HTTP 400.
 * </p>
 *
 * <p>
 * The fixture exercises the {@link Address} record, embedded in
 * {@link CompanyEntity}. Its canonical constructor rejects a non-
 * null {@code zipCode} that is not five digits — a contrived but
 * representative shape invariant that survives bean-validation
 * (the field has no JSR 303 constraint).
 * </p>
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
class CompanyDomainInvariantFT {

    /** The HTTP base path for the company controller. */
    private static final String COMPANIES_PATH = "/api/companies";

    /** JSON path for the response status. */
    private static final String STATUS_PATH = "$.status";

    /** JSON path for the response title. */
    private static final String TITLE_PATH = "$.title";

    /** HTTP 422 UNPROCESSABLE ENTITY. */
    private static final int HTTP_UNPROCESSABLE_ENTITY = 422;

    /** HTTP 400 BAD REQUEST. */
    private static final int HTTP_BAD_REQUEST = 400;

    /**
     * Stable error code emitted by the framework's NONE-mode 422
     * handler — surfaced as the RFC 9457 {@code title} member.
     */
    private static final String DOMAIN_INVARIANT_CODE = "domain_invariant";

    /** Request-body key for the company name. */
    private static final String NAME_KEY = "name";

    /** Request-body key for the company status enum. */
    private static final String STATUS_KEY = "status";

    /** Company name reused across the two fixture requests. */
    private static final String COMPANY_NAME = "Acme";

    /** The RestTestClient autowired into every test. */
    @Autowired
    private RestTestClient client;

    @Test
    void shouldReject422WhenJacksonDeserialisationTripsAddressInvariant() {

        client.post()
            .uri(COMPANIES_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .body(Map.<String, Object>of(NAME_KEY, COMPANY_NAME, STATUS_KEY, "ACTIVE", "address",
                Map.of("street", "1 Main", "city", "Springfield", "zipCode", "abc")))
            .exchange()
            .expectStatus()
            .isEqualTo(HTTP_UNPROCESSABLE_ENTITY)
            .expectBody()
            .jsonPath(STATUS_PATH)
            .isEqualTo(HTTP_UNPROCESSABLE_ENTITY)
            .jsonPath(TITLE_PATH)
            .isEqualTo(DOMAIN_INVARIANT_CODE);
    }

    @Test
    void shouldReject400WhenJacksonDeserialisationFailsForMalformedJson() {

        client.post()
            .uri(COMPANIES_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .body(Map.<String, Object>of(NAME_KEY, COMPANY_NAME, STATUS_KEY, "NOT_A_REAL_STATUS"))
            .exchange()
            .expectStatus()
            .isEqualTo(HTTP_BAD_REQUEST);
    }
}

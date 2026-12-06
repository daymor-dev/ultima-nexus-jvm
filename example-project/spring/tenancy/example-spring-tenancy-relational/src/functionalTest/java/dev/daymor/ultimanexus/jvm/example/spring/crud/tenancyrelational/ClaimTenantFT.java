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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancyrelational;

import java.util.Map;
import java.util.Objects;

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The tenant read from the caller's signed token ({@code ultima-nexus.tenancy.resolver = CLAIM}), end to end on
 * the servlet stack: a row belongs to its token's tenant and is missing to another tenant's token, a token naming
 * no tenant is refused even when a header names one, and a header disagreeing with the token is refused.
 *
 * <p>
 * The tenant is bound after Spring Security authenticated the token; were it read before, no request would carry
 * a tenant and the store would refuse every one with {@code 400 tenant_required}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
@TestPropertySource(properties = {
    "ultima-nexus.security.filter-chain.enabled=true", "ultima-nexus.tenancy.resolver=CLAIM"
})
@ActiveProfiles("test")
class ClaimTenantFT {

    /** The branches collection. */
    private static final String BRANCHES = "/api/branches";

    /** The branch table. */
    private static final String BRANCH_TABLE = "branch";

    /** The claim the tenant is read from, the runtime's default. */
    private static final String TENANT_CLAIM = "tenant_id";

    /** The role every caller holds. */
    private static final String USER = "USER";

    /** The bearer scheme prefix. */
    private static final String BEARER = "Bearer ";

    /** The JSON path of a problem's code. */
    private static final String CODE = "$.code";

    /** The JSON object a created row answers. */
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT
        = new ParameterizedTypeReference<>() {};

    /** The test client. */
    @Autowired
    private RestTestClient client;

    /** The data source the stored rows are read from. */
    @Autowired
    private DataSource dataSource;

    /** Mints the signed tokens. */
    @Autowired
    private JwtTestFactory tokens;

    /** Reads the stored rows. */
    private TenantRequests requests;

    @BeforeEach
    void setUp() {

        final JdbcTemplate jdbc = new JdbcTemplate(dataSource);

        requests = new TenantRequests(client, jdbc);
        jdbc.update("DELETE FROM shipment");
        jdbc.update("DELETE FROM branch");
    }

    @Test
    void shouldStoreRowUnderTokenTenantAndAnswerItMissingToAnotherTenant() {

        final String acme = create(tenantToken(TenantRequests.ACME), "HQ");

        assertThat(requests.storedTenant(BRANCH_TABLE, acme)).isEqualTo(TenantRequests.ACME);
        client.get()
            .uri(BRANCHES + '/' + acme)
            .header(HttpHeaders.AUTHORIZATION, tenantToken(TenantRequests.ACME))
            .exchange()
            .expectStatus()
            .isOk();
        client.get()
            .uri(BRANCHES + '/' + acme)
            .header(HttpHeaders.AUTHORIZATION, tenantToken(TenantRequests.GLOBEX))
            .exchange()
            .expectStatus()
            .isNotFound();
        client.delete()
            .uri(BRANCHES + '/' + acme)
            .header(HttpHeaders.AUTHORIZATION, tenantToken(TenantRequests.GLOBEX))
            .exchange()
            .expectStatus()
            .isNotFound();
        assertThat(requests.storedRows(BRANCH_TABLE, acme)).as("another tenant's token deletes nothing").isOne();
    }

    @Test
    void shouldRefuseTokenNamingNoTenantEvenWhenHeaderNamesOne() {

        client.get()
            .uri(BRANCHES)
            .header(HttpHeaders.AUTHORIZATION, BEARER + tokens.mintForRole(USER))
            .header(TenantRequests.TENANT_HEADER, TenantRequests.ACME)
            .exchange()
            .expectStatus()
            .isForbidden()
            .expectBody()
            .jsonPath(CODE)
            .isEqualTo("tenant_claim_required");
    }

    @Test
    void shouldRefuseHeaderNamingAnotherTenantThanToken() {

        final String acme = create(tenantToken(TenantRequests.ACME), "DEPOT");

        client.get()
            .uri(BRANCHES + '/' + acme)
            .header(HttpHeaders.AUTHORIZATION, tenantToken(TenantRequests.GLOBEX))
            .header(TenantRequests.TENANT_HEADER, TenantRequests.ACME)
            .exchange()
            .expectStatus()
            .isForbidden()
            .expectBody()
            .jsonPath(CODE)
            .isEqualTo("tenant_mismatch");
    }

    @Test
    void shouldServeHeaderThatAgreesWithToken() {

        final String acme = create(tenantToken(TenantRequests.ACME), "YARD");

        client.get()
            .uri(BRANCHES + '/' + acme)
            .header(HttpHeaders.AUTHORIZATION, tenantToken(TenantRequests.ACME))
            .header(TenantRequests.TENANT_HEADER, TenantRequests.ACME)
            .exchange()
            .expectStatus()
            .isOk();
    }

    @Test
    void shouldAnswerUnauthenticatedWhenNoTokenIsSent() {

        client.get()
            .uri(BRANCHES)
            .header(TenantRequests.TENANT_HEADER, TenantRequests.ACME)
            .exchange()
            .expectStatus()
            .isUnauthorized();
    }

    private String tenantToken(final String tenant) {

        return BEARER + tokens.mintWithClaims(Map.of(TENANT_CLAIM, tenant), USER);
    }

    private String create(final String authorization, final String code) {

        final Map<String,
            Object> created = client.post()
                .uri(BRANCHES)
                .header(HttpHeaders.AUTHORIZATION, authorization)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"code\":\"%s\",\"headcount\":3}".formatted(code))
                .exchange()
                .expectStatus()
                .is2xxSuccessful()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        return String.valueOf(Objects.requireNonNull(created, "a created row answers its representation").get("id"));
    }
}

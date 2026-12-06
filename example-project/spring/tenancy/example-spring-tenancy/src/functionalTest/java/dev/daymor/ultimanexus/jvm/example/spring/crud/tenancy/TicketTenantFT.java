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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancy;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves a class-based {@code @TenantScoped} entity round-trips through its generated mapper and stays inside its
 * tenant.
 *
 * <p>
 * A ticket written under one tenant is read back under that tenant and is absent under the other, so the mapper that
 * leaves the tenant column to the tenant layer neither drops nor leaks it. The ticket is {@code @Cached}: a ticket
 * read twice under its tenant (so every cache it may sit in is warm) is still absent under the other tenant, and
 * every read reply is marked for a private cache that varies on the tenant header.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(PostgresContainerTestConfig.class)
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
@ActiveProfiles("test")
class TicketTenantFT {

    /** The generated ticket collection endpoint. */
    private static final String TICKETS = "/api/tickets";

    /** The subject of the ticket the first tenant files. */
    private static final String SUBJECT = "Printer is on fire";

    /**
     * The policy a read of the ticket answers: {@code @Cached} keeps the default {@code 10m} TTL, scoped
     * {@code private} because the rows differ by tenant.
     */
    private static final String PRIVATE_POLICY = "max-age=600, private";

    /** The JSON object a created ticket answers. */
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT
        = new ParameterizedTypeReference<>() {};

    /** Drives the running application over HTTP. */
    @Autowired
    private RestTestClient client;

    @Test
    void shouldRoundTripTicketWithinItsTenantOnly() {

        createFor(BookingRows.ACME);

        assertThat(listFor(BookingRows.ACME)).contains(SUBJECT);
        assertThat(listFor(BookingRows.GLOBEX)).doesNotContain(SUBJECT);
    }

    // With a cache keyed by the id alone, the warm reads under the first tenant would hand its ticket to the second
    // tenant asking for the same id; the second tenant must get 404, and every reply must stay out of shared caches
    // and vary on the tenant header so a client switching tenants is never served the other tenant's reply.
    @Test
    void shouldKeepWarmReadsInsideTheirTenant() {

        final String id = createFor(BookingRows.ACME);

        for (int read = 0; read < 2; read++) {

            client.get()
                .uri(TICKETS + '/' + id)
                .header(BookingRows.TENANT_HEADER, BookingRows.ACME)
                .exchange()
                .expectStatus()
                .isOk()
                .expectHeader()
                .valueEquals(HttpHeaders.CACHE_CONTROL, PRIVATE_POLICY)
                .expectHeader()
                .values(HttpHeaders.VARY, vary -> assertThat(vary).contains(BookingRows.TENANT_HEADER))
                .expectBody()
                .jsonPath("$.subject")
                .isEqualTo(SUBJECT);
        }

        client.get()
            .uri(TICKETS + '/' + id)
            .header(BookingRows.TENANT_HEADER, BookingRows.GLOBEX)
            .exchange()
            .expectStatus()
            .isNotFound();
    }

    private String createFor(final String tenant) {

        final Map<String,
            Object> created = client.post()
                .uri(TICKETS)
                .header(BookingRows.TENANT_HEADER, tenant)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("subject", SUBJECT))
                .exchange()
                .expectStatus()
                .is2xxSuccessful()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(created).as("a created ticket answers its own representation").isNotNull();

        return String.valueOf(created.get("id"));
    }

    private String listFor(final String tenant) {

        final String body = client.get()
            .uri(TICKETS)
            .header(BookingRows.TENANT_HEADER, tenant)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();

        assertThat(body).as("a list answers a document").isNotNull();

        return body;
    }
}

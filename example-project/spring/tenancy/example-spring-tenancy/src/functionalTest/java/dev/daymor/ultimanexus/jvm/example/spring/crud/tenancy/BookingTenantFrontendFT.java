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
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves the generated htmx views of a {@code @TenantScoped} entity list only
 * the signed-in tenant's rows, over HTTP against the running application.
 *
 * <p>
 * The generated suite runs under one tenant and asserts what it wrote comes
 * back, which a view that ignored the tenant would satisfy. Only two tenants
 * can tell a scoped page from an unscoped one, so each booking is written
 * through the REST API under one tenant and the page is then rendered under
 * both.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(PostgresContainerTestConfig.class)
// Nothing in this application is secured, so the framework's filter chain has no rule to enforce.
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
@ActiveProfiles("test")
class BookingTenantFrontendFT {

    /** The generated JSON collection endpoint. */
    private static final String API = "/api/bookings";

    /** The generated htmx list. */
    private static final String UI = "/ui/bookings";

    /** The tenant header the runtime resolves the active tenant from. */
    private static final String TENANT_HEADER = "X-Tenant-Id";

    /** The first tenant. */
    private static final String ACME = "acme";

    /** The second tenant. */
    private static final String GLOBEX = "globex";

    /** The guest booked under the first tenant. */
    private static final String ACME_GUEST = "Acme-Guest-Ada";

    /** The guest booked under the second tenant. */
    private static final String GLOBEX_GUEST = "Globex-Guest-Grace";

    /** Drives the running application over HTTP. */
    @Autowired
    private RestTestClient client;

    @Test
    void shouldRenderOnlyTheSignedInTenantsBookings() {

        book(ACME, ACME_GUEST);
        book(GLOBEX, GLOBEX_GUEST);

        assertThat(page(ACME)).contains(ACME_GUEST).doesNotContain(GLOBEX_GUEST);
        assertThat(page(GLOBEX)).contains(GLOBEX_GUEST).doesNotContain(ACME_GUEST);
    }

    private void book(final String tenant, final String guest) {

        client.post()
            .uri(API)
            .header(TENANT_HEADER, tenant)
            .contentType(MediaType.APPLICATION_JSON)
            .body(Map.of("guest", guest))
            .exchange()
            .expectStatus()
            .isCreated();
    }

    private String page(final String tenant) {

        final String body = client.get()
            .uri(UI)
            .header(TENANT_HEADER, tenant)
            .accept(MediaType.TEXT_HTML)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();

        assertThat(body).as("a rendered page answers HTML").isNotNull();

        return body;
    }
}

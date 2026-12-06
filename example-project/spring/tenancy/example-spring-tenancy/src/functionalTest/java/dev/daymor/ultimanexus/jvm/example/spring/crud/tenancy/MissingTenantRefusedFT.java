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

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.graphql.test.tester.HttpGraphQlTester;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves a request naming no tenant is refused on every route family over JPA, instead of running under a shared
 * fallback tenant.
 *
 * <p>
 * Hibernate asks for the tenant when the request's session opens; with none bound the session is refused with
 * {@code 400 tenant_required} on REST, {@code BAD_REQUEST} on GraphQL and a bad-request page on htmx, and nothing is
 * written. Each refusal is paired with the same call naming a tenant, which works, so the test cannot pass on a route
 * that fails for another reason.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(PostgresContainerTestConfig.class)
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
@ActiveProfiles("test")
class MissingTenantRefusedFT {

    /** The generated JSON collection endpoint. */
    private static final String API = "/api/bookings";

    /** The generated htmx list. */
    private static final String UI = "/ui/bookings";

    /** The JSON path of a problem detail's title. */
    private static final String TITLE = "$.title";

    /** The GraphQL error type a missing tenant answers with. */
    private static final String BAD_REQUEST = "BAD_REQUEST";

    /** The error code a missing tenant answers with. */
    private static final String TENANT_REQUIRED = "tenant_required";

    /** The guest a request naming no tenant tries to book. */
    private static final String NOBODY_GUEST = "Nobody Guest";

    /** The paged booking query. */
    private static final String LIST = "{ bookings(first: 100) { edges { node { guest } } } }";

    /** The mutation filing a booking for the guest of a request naming no tenant. */
    private static final String CREATE = "mutation { createBooking(input: {guest: \"Nobody Guest\"}) { id } }";

    /** Drives the running application over HTTP. */
    @Autowired
    private RestTestClient client;

    /** The store the bookings are seeded in. */
    @Autowired
    private DataSource dataSource;

    /** The port the application bound to. */
    @LocalServerPort
    private int port;

    @BeforeEach
    void seedOneBooking() {

        BookingRows.clear(dataSource);
        BookingRows.seed(dataSource, BookingRows.ACME, BookingRows.ACME_GUEST);
    }

    @Test
    void shouldRefuseRestReadNamingNoTenant() {

        client.get()
            .uri(API)
            .exchange()
            .expectStatus()
            .isBadRequest()
            .expectBody()
            .jsonPath(TITLE)
            .isEqualTo(TENANT_REQUIRED);
        client.get().uri(API).header(BookingRows.TENANT_HEADER, BookingRows.ACME).exchange().expectStatus().isOk();
    }

    @Test
    void shouldRefuseRestWriteNamingNoTenantAndStoreNothing() {

        client.post()
            .uri(API)
            .contentType(MediaType.APPLICATION_JSON)
            .body(Map.of("guest", NOBODY_GUEST))
            .exchange()
            .expectStatus()
            .isBadRequest()
            .expectBody()
            .jsonPath(TITLE)
            .isEqualTo(TENANT_REQUIRED);

        assertThat(storedGuests()).isEqualTo(1L);
    }

    @Test
    void shouldRefuseGraphQlNamingNoTenantAndStoreNothing() {

        final HttpGraphQlTester anonymous = graphQl().build();

        anonymous.document(LIST)
            .execute()
            .errors()
            .expect(error -> BAD_REQUEST.equals(String.valueOf(error.getErrorType())))
            .verify();
        anonymous.document(CREATE)
            .execute()
            .errors()
            .expect(error -> BAD_REQUEST.equals(String.valueOf(error.getErrorType())))
            .verify();
        graphQl().header(BookingRows.TENANT_HEADER, BookingRows.ACME)
            .build()
            .document(LIST)
            .execute()
            .path("bookings.edges[*].node.guest")
            .entityList(String.class)
            .containsExactly(BookingRows.ACME_GUEST);

        assertThat(storedGuests()).isEqualTo(1L);
    }

    @Test
    void shouldRefuseHtmxPageNamingNoTenant() {

        client.get().uri(UI).accept(MediaType.TEXT_HTML).exchange().expectStatus().isBadRequest();
        client.get()
            .uri(UI)
            .header(BookingRows.TENANT_HEADER, BookingRows.ACME)
            .accept(MediaType.TEXT_HTML)
            .exchange()
            .expectStatus()
            .isOk();
    }

    private HttpGraphQlTester.Builder<?> graphQl() {

        return HttpGraphQlTester
            .create(WebTestClient.bindToServer().baseUrl("http://localhost:" + port + "/graphql").build())
            .mutate();
    }

    private long storedGuests() {

        return BookingRows.countAll(dataSource);
    }
}

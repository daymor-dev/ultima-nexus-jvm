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

import java.util.List;

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.graphql.test.tester.HttpGraphQlTester;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves {@code @TenantScoped} narrows every GraphQL field to the active tenant, which the {@code /graphql} endpoint
 * resolves from the same header as a REST call.
 *
 * <p>
 * Each case pairs the active tenant's own row, which the query reaches, with the other tenant's row, which it does
 * not: a refusal alone would also pass if the query could reach nothing.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerTestConfig.class)
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
@ActiveProfiles("test")
class BookingGraphQlTenantFT {

    /** The paged booking query. */
    private static final String LIST = "{ bookings(first: 100) { edges { node { guest } } } }";

    /** The mutation filing a booking. */
    private static final String CREATE = "mutation { createBooking(input: {guest: \"Globex Guest\"}) { id } }";

    /** The port the application bound to. */
    @LocalServerPort
    private int port;

    /** The store the bookings are seeded in. */
    @Autowired
    private DataSource dataSource;

    @BeforeEach
    void clearBookings() {

        BookingRows.clear(dataSource);
    }

    @Test
    void shouldQueryOnlyTheActiveTenantsBookings() {

        BookingRows.seed(dataSource, BookingRows.ACME, BookingRows.ACME_GUEST);
        BookingRows.seed(dataSource, BookingRows.GLOBEX, BookingRows.GLOBEX_GUEST);

        final List<String> seen = as(BookingRows.ACME).document(LIST)
            .execute()
            .path("bookings.edges[*].node.guest")
            .entityList(String.class)
            .get();

        assertThat(seen).containsExactly(BookingRows.ACME_GUEST);
    }

    @Test
    void shouldFileBookingUnderTheActiveTenant() {

        as(BookingRows.GLOBEX).document(CREATE).execute().path("createBooking.id").hasValue();

        assertThat(BookingRows.guestsOf(dataSource, BookingRows.GLOBEX)).containsExactly(BookingRows.GLOBEX_GUEST);
        assertThat(BookingRows.guestsOf(dataSource, BookingRows.ACME)).isEmpty();
    }

    private HttpGraphQlTester as(final String tenant) {

        final WebTestClient client = WebTestClient.bindToServer()
            .baseUrl("http://localhost:" + port + "/graphql")
            .defaultHeader(BookingRows.TENANT_HEADER, tenant)
            .build();

        return HttpGraphQlTester.create(client);
    }
}

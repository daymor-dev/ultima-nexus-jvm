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

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves {@code @TenantScoped} narrows the CSV download to the active tenant.
 *
 * <p>
 * Each case reads the file's content, never only its status: a download that ignored the tenant would answer
 * {@code 200} to both tenants and only the body tells a narrowed file from a leaking one. Each tenant's own rows are
 * asserted alongside the other tenant's absence, because a file empty for everyone would pass the negative case on its
 * own.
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
class BookingExportTenantFT {

    /** The generated CSV download endpoint. */
    private static final String EXPORT = "/api/bookings/export.csv";

    /** Drives the running application over HTTP. */
    @Autowired
    private RestTestClient client;

    /** The store the bookings are seeded in. */
    @Autowired
    private DataSource dataSource;

    @BeforeEach
    void seedOneBookingPerTenant() {

        BookingRows.clear(dataSource);
        BookingRows.seed(dataSource, BookingRows.ACME, BookingRows.ACME_GUEST);
        BookingRows.seed(dataSource, BookingRows.GLOBEX, BookingRows.GLOBEX_GUEST);
    }

    @Test
    void shouldDownloadOnlyTheActiveTenantsBookings() {

        assertThat(exportFor(BookingRows.ACME)).contains(BookingRows.ACME_GUEST)
            .doesNotContain(BookingRows.GLOBEX_GUEST);
        assertThat(exportFor(BookingRows.GLOBEX)).contains(BookingRows.GLOBEX_GUEST)
            .doesNotContain(BookingRows.ACME_GUEST);
    }

    private String exportFor(final String tenant) {

        final String body = client.get()
            .uri(EXPORT)
            .header(BookingRows.TENANT_HEADER, tenant)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();

        assertThat(body).as("an export answers a document").isNotNull();

        return body;
    }
}

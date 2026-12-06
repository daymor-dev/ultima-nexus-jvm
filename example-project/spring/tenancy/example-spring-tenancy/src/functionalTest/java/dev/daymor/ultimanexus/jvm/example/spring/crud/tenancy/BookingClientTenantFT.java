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
import java.util.UUID;

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import dev.daymor.ultimanexus.jvm.application.contract.client.ClientCodec;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientException;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientTransport;
import dev.daymor.ultimanexus.jvm.example.spring.crud.tenancy.client.BookingClient;
import dev.daymor.ultimanexus.jvm.infrastructure.client.rest.RestClientTransport;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.client.LocalServerRestClients;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

/**
 * Proves the generated typed client carries the tenant: a client sending one tenant's header reads only that tenant's
 * bookings.
 *
 * <p>
 * Each case pairs the client reaching its own tenant's row with the other tenant's row being out of reach, because a
 * refusal alone would also pass if the client could reach nothing.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerTestConfig.class)
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
@ActiveProfiles("test")
class BookingClientTenantFT {

    /** The logical service name the generated client targets. */
    private static final String SERVICE = "booking";

    /** The status of a row that belongs to another tenant. */
    private static final int NOT_FOUND = 404;

    /** The port the application bound to. */
    @LocalServerPort
    private int port;

    /** The application's client codec. */
    @Autowired
    private ClientCodec codec;

    /** The store the bookings are seeded in. */
    @Autowired
    private DataSource dataSource;

    @BeforeEach
    void clearBookings() {

        BookingRows.clear(dataSource);
    }

    @Test
    void shouldReadOnlyTheSendingTenantsBookingById() {

        final UUID acmes = BookingRows.seed(dataSource, BookingRows.ACME, BookingRows.ACME_GUEST);

        assertThat(client(BookingRows.ACME).findById(acmes).getGuest()).isEqualTo(BookingRows.ACME_GUEST);
        assertThat(
            catchThrowableOfType(ClientException.class, () -> client(BookingRows.GLOBEX).findById(acmes)).status())
            .isEqualTo(NOT_FOUND);
    }

    @Test
    void shouldListOnlyTheSendingTenantsBookings() {

        BookingRows.seed(dataSource, BookingRows.ACME, BookingRows.ACME_GUEST);
        BookingRows.seed(dataSource, BookingRows.GLOBEX, BookingRows.GLOBEX_GUEST);

        assertThat(client(BookingRows.ACME).findAll(new BookingFilterRequest(null), null, null, null).content())
            .extracting(BookingEntity::getGuest)
            .containsExactly(BookingRows.ACME_GUEST);
    }

    @Test
    void shouldFileBookingUnderTheSendingTenant() {

        client(BookingRows.GLOBEX).save(BookingEntity.builder().guest(BookingRows.GLOBEX_GUEST).build());

        assertThat(BookingRows.guestsOf(dataSource, BookingRows.GLOBEX)).containsExactly(BookingRows.GLOBEX_GUEST);
        assertThat(BookingRows.guestsOf(dataSource, BookingRows.ACME)).isEmpty();
    }

    private BookingClient client(final String tenant) {

        final ClientTransport transport
            = new RestClientTransport(LocalServerRestClients.builder().defaultHeader(BookingRows.TENANT_HEADER, tenant),
                codec, Map.of(SERVICE, "http://localhost:" + port + "/api"));

        return new BookingClient(transport);
    }
}

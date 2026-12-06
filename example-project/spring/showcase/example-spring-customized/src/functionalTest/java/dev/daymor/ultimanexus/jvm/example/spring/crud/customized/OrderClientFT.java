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

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import dev.daymor.ultimanexus.jvm.application.contract.client.ClientCodec;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientTransport;
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.dto.OrderDto;
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.persistence.client.OrderClient;
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.AuthenticatedFtTestConfig;
import dev.daymor.ultimanexus.jvm.infrastructure.client.rest.RestClientTransport;
import dev.daymor.ultimanexus.jvm.test.functional.spring.IsolatedPostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.client.LocalServerRestClients;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test proving the framework-generated typed client drives
 * a lifecycle entity's state machine and business actions.
 *
 * <p>
 * The application boots with its full generated stack for {@code Order}. The
 * test wires the generated {@code OrderClient} against a live server and drives
 * the whole lifecycle surface through the typed client — never hand-writing an
 * HTTP call: it creates a paid draft order, calls the method-level transition
 * actions {@code submit()} then {@code ship()}, probes
 * {@code availableTransitions(id)} between them, and fires the type-level
 * {@code cancel} transition on a fresh draft. A successful run proves the
 * generated client's action and transition methods target the right verbs and
 * paths and decode the generated response type over the vendor-neutral
 * {@code ClientTransport}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    IsolatedPostgresContainerTestConfig.class, AuthenticatedFtTestConfig.class
})
@ActiveProfiles("test")
class OrderClientFT {

    /** The logical service name the generated client targets. */
    private static final String SERVICE = "order";

    /** Header the framework's chain reads the bearer token from. */
    private static final String AUTHORIZATION = "Authorization";

    /** Roles the token carries: the application's chain authenticates every request. */
    private static final String[] TEST_ROLES = {
        "USER", "ADMIN", "PAYROLL", "FINANCE", "MANAGER"
    };

    /** The ship-transition event legal from the submitted state. */
    private static final String SHIP_EVENT = "ship";

    /** The cancel-transition event legal from the draft state. */
    private static final String CANCEL_EVENT = "cancel";

    /** The live server port the application bound to. */
    @LocalServerPort
    private int port;

    /** The application's Jackson-backed client codec. */
    @Autowired
    private ClientCodec codec;

    /** Mints the bearer token the framework's chain validates. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    @Test
    void shouldDriveMethodLevelTransitionsThroughGeneratedClient() {

        final OrderClient client = new OrderClient(transport());
        final UUID id = client.save(new OrderDto(null, "ORD-CLIENT-1", OrderStatus.DRAFT, true)).getId();

        final OrderDto submitted = client.submit(id);

        assertThat(submitted.status()).as("submit moves the order to SUBMITTED").isEqualTo(OrderStatus.SUBMITTED);
        assertThat(client.availableTransitions(id)).as("ship is legal from SUBMITTED").contains(SHIP_EVENT);

        final OrderDto shipped = client.ship(id);

        assertThat(shipped.status()).as("ship moves the order to SHIPPED").isEqualTo(OrderStatus.SHIPPED);
    }

    @Test
    void shouldFireTypeLevelTransitionThroughGeneratedClient() {

        final OrderClient client = new OrderClient(transport());
        final UUID id = client.save(new OrderDto(null, "ORD-CLIENT-2", OrderStatus.DRAFT, false)).getId();

        assertThat(client.availableTransitions(id)).as("cancel is legal from DRAFT").contains(CANCEL_EVENT);

        final OrderDto cancelled = client.cancel(id);

        assertThat(cancelled.status()).as("cancel moves the order to CANCELLED").isEqualTo(OrderStatus.CANCELLED);
    }

    private ClientTransport transport() {

        return new RestClientTransport(
            LocalServerRestClients.builder()
                .defaultHeader(AUTHORIZATION, "Bearer " + jwtTestFactory.mintForRoles(TEST_ROLES)),
            codec, Map.of(SERVICE, "http://localhost:" + port + "/api"));
    }
}

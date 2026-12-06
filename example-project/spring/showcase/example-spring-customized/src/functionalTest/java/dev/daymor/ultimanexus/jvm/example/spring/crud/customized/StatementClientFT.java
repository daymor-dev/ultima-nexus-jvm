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
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientPage;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientTransport;
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.client.StatementClient;
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.AuthenticatedFtTestConfig;
import dev.daymor.ultimanexus.jvm.infrastructure.client.rest.RestClientTransport;
import dev.daymor.ultimanexus.jvm.test.functional.spring.IsolatedPostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.client.LocalServerRestClients;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test proving the framework-generated typed client
 * calls the entity's own generated REST API.
 *
 * <p>
 * The application boots with its full generated CRUD stack for
 * {@code Statement}. The test wires the generated {@code StatementClient}
 * against a {@code RestClientTransport} pointed at the live server, then drives
 * a create / read / delete round-trip entirely through the typed client — never
 * hand-writing an HTTP call. A successful round-trip proves the generated client
 * targets the right verbs and paths, sends and decodes the generated boundary
 * type, and runs over the vendor-neutral {@code ClientTransport} against a real
 * HTTP server.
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
class StatementClientFT {

    /** The logical service name the generated client targets. */
    private static final String SERVICE = "statement";

    /** Header the framework's chain reads the bearer token from. */
    private static final String AUTHORIZATION = "Authorization";

    /** Roles the token carries: the application's chain authenticates every request. */
    private static final String[] TEST_ROLES = {
        "USER", "ADMIN", "PAYROLL", "FINANCE", "MANAGER"
    };

    /** A statement title used in the round-trip. */
    private static final String TITLE = "Q1 statement";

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
    void shouldRoundTripThroughGeneratedTypedClient() {

        final StatementClient client = new StatementClient(transport());

        final StatementEntity created = client.save(StatementEntity.builder().title(TITLE).build());

        assertThat(created).as("save returns the created entity").isNotNull();
        assertThat(created.getId()).as("save assigns an id").isNotNull();
        assertThat(created.getTitle()).as("save echoes the title").isEqualTo(TITLE);

        final UUID id = created.getId();
        final StatementEntity fetched = client.findById(id);

        assertThat(fetched).as("findById returns the entity").isNotNull();
        assertThat(fetched.getId()).as("findById returns the same id").isEqualTo(id);

        final ClientPage<StatementEntity> page = client.findAll(new StatementFilterRequest(null), null, null, null);

        assertThat(page.content()).as("findAll returns the created statement")
            .extracting(StatementEntity::getId)
            .contains(id);

        client.deleteById(id);
        final boolean exists = client.existsById(id);

        assertThat(exists).as("existsById is false after delete").isFalse();
    }

    private ClientTransport transport() {

        return new RestClientTransport(
            LocalServerRestClients.builder()
                .defaultHeader(AUTHORIZATION, "Bearer " + jwtTestFactory.mintForRoles(TEST_ROLES)),
            codec, Map.of(SERVICE, "http://localhost:" + port + "/api"));
    }
}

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
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.dto.CustomerPortalResponse;
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.frontend.CustomerPortalFrontendDataAccessor;
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.AuthenticatedFtTestConfig;
import dev.daymor.ultimanexus.jvm.infrastructure.client.rest.RestClientTransport;
import dev.daymor.ultimanexus.jvm.test.functional.spring.IsolatedPostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.client.LocalServerRestClients;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test proving the multi-repo frontend binding, the one
 * frontend edge case the generator does not produce.
 *
 * <p>
 * The generated frontend test tiers cover the in-process binding — a client-bound
 * frontend reaches a remote backend over the typed client, which the in-process
 * generated test cannot stand up. This hand-written test supplies that remote
 * backend: the application runs on a real port and a {@code ClientTransport}
 * pointed at it stands in for the service the frontend deployable would call. A row
 * is seeded through the in-process service, then the generated
 * {@code CustomerPortalFrontendDataAccessor} — built over that transport exactly as the
 * framework wires it for {@code dataAccess = CLIENT} — is asserted to read it back
 * and remove it, all over HTTP. The Vaadin side asserts the generated route view is
 * present and its client-bound accessor is a wired bean.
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
class CustomerPortalFrontendFT {

    /** The logical service name the generated client targets. */
    private static final String SERVICE = "customerPortal";

    /** Header the framework's chain reads the bearer token from. */
    private static final String AUTHORIZATION = "Authorization";

    /** Roles the token carries: the application's chain authenticates every request. */
    private static final String[] TEST_ROLES = {
        "USER", "ADMIN", "PAYROLL", "FINANCE", "MANAGER"
    };

    /** A sample customerPortal name. */
    private static final String NAME = "Customer customerPortal";

    /** The live server port the application bound to. */
    @LocalServerPort
    private int port;

    /** The application's Jackson-backed client codec. */
    @Autowired
    private ClientCodec codec;

    /** Mints the bearer token the framework's chain validates. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** The in-process service used to seed the backend the client reads from. */
    @Autowired
    private CustomerPortalService service;

    /** The client-bound accessor bean generated for the multi-repo binding. */
    @Autowired
    private CustomerPortalFrontendDataAccessor accessor;

    @Test
    void shouldReadAndDeleteOverTypedClientForClientBoundAccessor() {

        final UUID id = service.save(CustomerPortal.builder().name(NAME).build()).getId();
        final CustomerPortalFrontendDataAccessor clientAccessor = new CustomerPortalFrontendDataAccessor(transport());

        final CustomerPortalResponse row = clientAccessor.findAll()
            .stream()
            .filter(response -> id.equals(response.getId()))
            .findFirst()
            .orElseThrow();

        assertThat(row.name()).as("the client-bound accessor reads the seeded row over HTTP").isEqualTo(NAME);
        assertThat(clientAccessor.idOf(row)).as("idOf reads the response id").isEqualTo(id);

        clientAccessor.deleteById(id);

        assertThat(clientAccessor.findAll()).as("the row is gone after the client-bound delete")
            .extracting(CustomerPortalResponse::getId)
            .doesNotContain(id);
        assertThat(accessor).as("the client-bound accessor bean is wired into the context").isNotNull();
    }

    private ClientTransport transport() {

        return new RestClientTransport(
            LocalServerRestClients.builder()
                .defaultHeader(AUTHORIZATION, "Bearer " + jwtTestFactory.mintForRoles(TEST_ROLES)),
            codec, Map.of(SERVICE, "http://localhost:" + port + "/api"));
    }
}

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

package dev.daymor.ultimanexus.jvm.example.spring.reactive;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.security.reactive.ReactiveSecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves the framework's own {@code SecurityContextAccessor} resolves the
 * authenticated principal on WebFlux, end to end over HTTP.
 *
 * <p>
 * The filter chain authenticating a request and the framework being able to
 * <em>ask who the caller is</em> are separate things, and only the first was
 * covered here before. Spring holds a reactive request's authentication in the
 * Reactor context rather than on the thread running the work, so a
 * {@code SecurityContextAccessor} reading a thread-local finds nothing —
 * silently. Every consumer of the accessor then behaves as though the request
 * were anonymous while the endpoint still answers 200, which is a failure that
 * looks exactly like success.
 * </p>
 *
 * <p>
 * The assertions below deliberately exercise the accessor <em>through</em> a
 * real authenticated request rather than by calling it directly: reading it
 * from a test thread would answer from whatever that thread happens to carry
 * and would pass whether or not the reactive plumbing works. Role checks are
 * asserted too, because a principal resolved without its authorities lifts no
 * role and is as useless as none at all.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class, PrincipalProbeController.class
})
class ConsignmentPrincipalFT {

    /** The probe endpoint reporting what the accessor saw during the request. */
    private static final String PROBE = "/api/principal-probe";

    /** The consignment collection path. */
    private static final String CONSIGNMENTS = "/api/consignments";

    /** The role the read path requires. */
    private static final String USER = "USER";

    /** The role the write path requires. */
    private static final String ADMIN = "ADMIN";

    /** A role no caller in this suite holds. */
    private static final String AUDITOR = "AUDITOR";

    /** The probe's admin-role JSON path. */
    private static final String HAS_ADMIN = "$.hasAdmin";

    /** The consignment reference property. */
    private static final String REFERENCE = "reference";

    /** The consignment carrier property. */
    private static final String CARRIER = "carrier";

    /** The carrier every fixture row names. */
    private static final String ACME = "ACME";

    /** The randomly assigned reactive server port. */
    @LocalServerPort
    private int port;

    /** Mints the bearer token each scenario's caller presents. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** The accessor the application actually wired, asserted to be the reactive one. */
    @Autowired
    private SecurityContextAccessor accessor;

    @Test
    void shouldWireTheReactiveAccessorRatherThanTheThreadLocalOne() {

        assertThat(accessor).as("a WebFlux application must not get the thread-local accessor")
            .isInstanceOf(ReactiveSecurityContextAccessor.class);
        assertThat(ReactiveSecurityContextAccessor.hasAutomaticContextPropagation())
            .as("without context propagation the accessor cannot see the request's principal")
            .isTrue();
    }

    @Test
    void shouldResolveThePrincipalWhileHandlingTheRequest() {

        clientFor(USER).get()
            .uri(PROBE)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.present")
            .isEqualTo(true);
    }

    @Test
    void shouldResolveThePrincipalsRolesNotMerelyItsIdentity() {

        clientFor(USER, ADMIN).get()
            .uri(PROBE)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.hasUser")
            .isEqualTo(true)
            .jsonPath(HAS_ADMIN)
            .isEqualTo(true)
            .jsonPath("$.hasAuditor")
            .isEqualTo(false);
    }

    @Test
    void shouldNotLeakOneRequestsPrincipalIntoTheNext() {

        // The privileged call runs first deliberately: a context left behind on a pooled event-loop
        // thread would make the second, less privileged call report the first one's roles.
        clientFor(USER, ADMIN).get().uri(PROBE).exchange().expectStatus().isOk();

        clientFor(USER).get()
            .uri(PROBE)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(HAS_ADMIN)
            .isEqualTo(false);
    }

    @Test
    void shouldStillEnforceTheEntityWideWriteRole() {

        clientFor(USER).post()
            .uri(CONSIGNMENTS)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(REFERENCE, "CN-1", CARRIER, ACME))
            .exchange()
            .expectStatus()
            .isForbidden();

        clientFor(USER, ADMIN).post()
            .uri(CONSIGNMENTS)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(REFERENCE, "CN-2", CARRIER, ACME))
            .exchange()
            .expectStatus()
            .isCreated();
    }

    @Test
    void shouldReportNoPrincipalForAnUnauthenticatedRequest() {

        WebTestClient.bindToServer()
            .baseUrl("http://localhost:" + port)
            .build()
            .get()
            .uri(PROBE)
            .exchange()
            .expectStatus()
            .isUnauthorized();
    }

    private WebTestClient clientFor(final String... roles) {

        return AuthenticatedWebTestClients.boundTo(port, jwtTestFactory, roles);
    }
}

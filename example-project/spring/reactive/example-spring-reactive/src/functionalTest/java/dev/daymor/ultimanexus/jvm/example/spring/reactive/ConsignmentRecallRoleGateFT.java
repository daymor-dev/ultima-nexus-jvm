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

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves, end to end on the reactive stack, that the role declared for the hand-written recall route is enforced by the
 * framework's filter chain: {@code 401} and {@code 403} problem bodies before the controller runs, the administrator
 * admitted, nothing else closed, and no spelling of the path slipping past.
 *
 * <p>
 * Each refusal is paired with an assertion that nothing was recalled, because a route that answered {@code 403} after
 * doing the work would pass a status-only check. The administrator is admitted, so a gate that refused everyone fails
 * here too.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
class ConsignmentRecallRoleGateFT {

    /** The consignment collection route, whose rule comes from the generated controller. */
    private static final String CONSIGNMENTS = "/api/consignments";

    /** The consignment collection spelled in capitals. */
    private static final String UPPER_CASE = "/API/CONSIGNMENTS/";

    /** The code of a problem body. */
    private static final String CODE = "$.code";

    /** The role the route requires. */
    private static final String ADMIN = "ADMIN";

    /** The role of an ordinary signed-in caller. */
    private static final String USER = "USER";

    /** The randomly assigned reactive server port. */
    @LocalServerPort
    private int port;

    /** Mints the bearer token every request needs. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** What the controller recalled. */
    @Autowired
    private ConsignmentRecalls recalls;

    @Test
    void shouldAnswerUnauthorizedWithTypedBodyWhenNobodyIsSignedIn() {

        final UUID consignment = UUID.randomUUID();

        WebTestClient.bindToServer()
            .baseUrl("http://localhost:" + port)
            .build()
            .post()
            .uri(recall(consignment))
            .exchange()
            .expectStatus()
            .isUnauthorized()
            .expectHeader()
            .contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
            .expectBody()
            .jsonPath(CODE)
            .isEqualTo("authentication_required");
        assertThat(recalls.isRecalled(consignment)).isFalse();
    }

    @Test
    void shouldAnswerForbiddenWithTypedBodyAndRecallNothingWhenCallerIsNotAdministrator() {

        final UUID consignment = UUID.randomUUID();

        as(USER).post()
            .uri(recall(consignment))
            .exchange()
            .expectStatus()
            .isForbidden()
            .expectHeader()
            .contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
            .expectBody()
            .jsonPath(CODE)
            .isEqualTo("access_denied");
        assertThat(recalls.isRecalled(consignment)).isFalse();
    }

    @Test
    void shouldRecallWhenCallerIsAdministrator() {

        final UUID consignment = UUID.randomUUID();

        as(ADMIN).post()
            .uri(recall(consignment))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.recalled")
            .isEqualTo(true);
        assertThat(recalls.isRecalled(consignment)).isTrue();
    }

    // A requirement only adds: the sibling route of the same controller and the generated routes stay as they were.
    @Test
    void shouldLeaveEveryOtherRouteToItsOwnRule() {

        as(USER).get().uri(recall(UUID.randomUUID())).exchange().expectStatus().isOk();
        as(USER).get().uri(CONSIGNMENTS).exchange().expectStatus().isOk();
    }

    // The gate matches ignoring case and the trailing slash, so neither spelling reaches the controller for a caller
    // without the role, whatever the dispatcher would make of it.
    @Test
    void shouldGateTheTrailingSlashAndCaseSpellingsOfTheRoute() {

        final UUID consignment = UUID.randomUUID();

        as(USER).post().uri(recall(consignment) + "/").exchange().expectStatus().isForbidden();
        as(USER).post().uri(UPPER_CASE + consignment + "/RECALL").exchange().expectStatus().isForbidden();
        assertThat(recalls.isRecalled(consignment)).isFalse();
    }

    // A matrix parameter never turns the route into one the gate does not know: either the firewall refuses it or the
    // gate still applies, and a caller without the role is refused either way.
    @Test
    void shouldRefuseMatrixParameterOnTheRoute() {

        final UUID consignment = UUID.randomUUID();

        as(USER).post().uri(recall(consignment) + ";a=b").exchange().expectStatus().is4xxClientError();
        assertThat(recalls.isRecalled(consignment)).isFalse();
    }

    private static String recall(final UUID consignment) {

        return CONSIGNMENTS + "/" + consignment + "/recall";
    }

    private WebTestClient as(final String role) {

        return AuthenticatedWebTestClients.boundTo(port, jwtTestFactory, role);
    }
}

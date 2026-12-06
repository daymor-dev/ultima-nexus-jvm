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

package dev.daymor.ultimanexus.jvm.example.spring.crud.security;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves, end to end on the servlet stack and without method security, that the role declared for the hand-written
 * approval route is enforced by the framework's filter chain: {@code 401} and {@code 403} problem bodies before the
 * controller runs, the administrator admitted, nothing else closed, and no spelling of the path slipping past.
 *
 * <p>
 * Each refusal is paired with an assertion that nothing was approved, because a route that answered {@code 403} after
 * doing the work would pass a status-only check. The administrator is admitted, so a gate that refused everyone fails
 * here too.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
@AutoConfigureRestTestClient
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=true")
@ActiveProfiles("test")
class InvoiceApprovalRoleGateFT {

    /** The invoice collection route, whose rule comes from the generated controller. */
    private static final String INVOICES = "/api/invoices";

    /** The invoice collection spelled in capitals. */
    private static final String UPPER_CASE = "/API/INVOICES/";

    /** The code of a problem body. */
    private static final String CODE = "$.code";

    /** The role the route requires. */
    private static final String ADMIN = "ADMIN";

    /** The role of an ordinary signed-in caller. */
    private static final String USER = "USER";

    /** The HTTP {@code Authorization} header name. */
    private static final String AUTHORIZATION = "Authorization";

    /** The bearer-token scheme prefix. */
    private static final String BEARER = "Bearer ";

    /** The HTTP test client bound to the running server. */
    @Autowired
    private RestTestClient client;

    /** Mints a bearer token for any subject and roles. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** What the controller approved. */
    @Autowired
    private Approvals approvals;

    @Test
    void shouldAnswerUnauthorizedWithTypedBodyWhenNobodyIsSignedIn() {

        final UUID invoice = UUID.randomUUID();

        client.post()
            .uri(approve(invoice))
            .exchange()
            .expectStatus()
            .isUnauthorized()
            .expectHeader()
            .contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
            .expectBody()
            .jsonPath(CODE)
            .isEqualTo("authentication_required");
        assertThat(approvals.isApproved(invoice)).isFalse();
    }

    @Test
    void shouldAnswerForbiddenWithTypedBodyAndApproveNothingWhenCallerIsNotAdministrator() {

        final UUID invoice = UUID.randomUUID();

        as(USER).post()
            .uri(approve(invoice))
            .exchange()
            .expectStatus()
            .isForbidden()
            .expectHeader()
            .contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
            .expectBody()
            .jsonPath(CODE)
            .isEqualTo("access_denied");
        assertThat(approvals.isApproved(invoice)).isFalse();
    }

    @Test
    void shouldApproveWhenCallerIsAdministrator() {

        final UUID invoice = UUID.randomUUID();

        as(ADMIN).post()
            .uri(approve(invoice))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.approved")
            .isEqualTo(true);
        assertThat(approvals.isApproved(invoice)).isTrue();
    }

    // A requirement only adds: the sibling route of the same controller and the generated routes stay as they were.
    @Test
    void shouldLeaveEveryOtherRouteToItsOwnRule() {

        as(USER).get().uri(INVOICES + "/" + UUID.randomUUID() + "/approval").exchange().expectStatus().isOk();
        as(USER).get().uri(INVOICES).exchange().expectStatus().isOk();
        client.get().uri(INVOICES).exchange().expectStatus().isUnauthorized();
    }

    // The gate matches ignoring case and the trailing slash, so neither spelling reaches the controller for a caller
    // without the role, whatever the dispatcher would make of it.
    @Test
    void shouldGateTheTrailingSlashAndCaseSpellingsOfTheRoute() {

        final UUID invoice = UUID.randomUUID();

        as(USER).post().uri(approve(invoice) + "/").exchange().expectStatus().isForbidden();
        as(USER).post().uri(UPPER_CASE + invoice + "/APPROVE").exchange().expectStatus().isForbidden();
        assertThat(approvals.isApproved(invoice)).isFalse();
    }

    // A matrix parameter is refused by the firewall before any rule runs, even for the administrator, so it cannot
    // be used to present the route under a spelling the matcher does not know.
    @Test
    void shouldRefuseMatrixParameterOnTheRoute() {

        final UUID invoice = UUID.randomUUID();

        as(ADMIN).post().uri(approve(invoice) + ";a=b").exchange().expectStatus().isBadRequest();
        assertThat(approvals.isApproved(invoice)).isFalse();
    }

    private static String approve(final UUID invoice) {

        return INVOICES + "/" + invoice + "/approve";
    }

    private RestTestClient as(final String role) {

        return client.mutate().defaultHeader(AUTHORIZATION, BEARER + jwtTestFactory.mintForRoles(role)).build();
    }
}

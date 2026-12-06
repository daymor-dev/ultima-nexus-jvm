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

package dev.daymor.ultimanexus.jvm.example.spring.frontend.owned;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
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
 * Proves the generated htmx form enforces a required field only some roles
 * may write, on the page and on the server.
 *
 * <p>
 * An administrator sees the amount input, marked required, and stores a
 * budget through the form. A user without the role is told they cannot create
 * a budget, with the amount named, and offered no save; a form submission they
 * craft with the amount anyway is refused and nothing is stored.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=true")
@ActiveProfiles("test")
class BudgetRestrictedFormFT {

    /** The generated htmx list. */
    private static final String UI = "/ui/budgets";

    /** The generated htmx form path. */
    private static final String FORM = UI + "/form";

    /** The role every caller holds. */
    private static final String USER = "USER";

    /** The role that may set the amount. */
    private static final String ADMIN = "ADMIN";

    /** The administrator's subject. */
    private static final String DANA = "admin-dana";

    /** The user's subject. */
    private static final String ALICE = "listener-alice";

    /** The markup of the amount input. */
    private static final String AMOUNT_INPUT = "name=\"amount\"";

    /** The HTTP {@code Authorization} header name. */
    private static final String AUTHORIZATION = "Authorization";

    /** The bearer-token scheme prefix. */
    private static final String BEARER = "Bearer ";

    /** Drives the running application over HTTP. */
    @Autowired
    private RestTestClient client;

    /** Mints a bearer token for any subject and roles. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    @Test
    void shouldOfferTheAdministratorTheRequiredAmount() {

        final String form = html(clientFor(DANA, ADMIN, USER), FORM);

        assertThat(form).contains(AMOUNT_INPUT).contains("required=\"required\"").doesNotContain("You cannot create");
    }

    @Test
    void shouldExplainToUserWithoutRoleInsteadOfOfferingSave() {

        final String form = html(clientFor(ALICE, USER), FORM);

        assertThat(form).doesNotContain(AMOUNT_INPUT)
            .contains("You cannot create this record.")
            .doesNotContain("type=\"submit\"");
    }

    @Test
    void shouldRefuseCraftedSubmissionFromUserWithoutRole() {

        final RestTestClient alice = clientFor(ALICE, USER);

        alice.post()
            .uri(UI)
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .body("title=Smuggled&amount=999")
            .exchange()
            .expectStatus()
            .is4xxClientError();

        assertThat(html(clientFor(DANA, ADMIN, USER), UI)).doesNotContain("Smuggled");
    }

    @Test
    void shouldStoreTheAdministratorsBudgetFromTheForm() {

        final RestTestClient dana = clientFor(DANA, ADMIN, USER);

        dana.post()
            .uri(UI)
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .body("title=Travel&amount=1200")
            .exchange()
            .expectStatus()
            .is3xxRedirection();

        assertThat(html(dana, UI)).contains("Travel");
    }

    private static String html(final RestTestClient caller, final String path) {

        final String body = caller.get()
            .uri(path)
            .accept(MediaType.TEXT_HTML)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();

        assertThat(body).as("a rendered page answers HTML").isNotNull();

        return body;
    }

    private RestTestClient clientFor(final String subject, final String... roles) {

        return client.mutate()
            .defaultHeader(AUTHORIZATION, BEARER + jwtTestFactory.mintForSubject(subject, roles))
            .build();
    }
}

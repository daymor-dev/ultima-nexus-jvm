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

import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
 * Proves the generated htmx form never writes back the masked billing account a user is shown.
 *
 * <p>
 * An administrator files a budget with its account in full. A user without the role reads the account masked, so the
 * edit form does not offer it and saving another field keeps the stored account; a submission crafted with the mask is
 * refused and changes nothing.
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
class BudgetMaskedAccountFormFT {

    /** The generated htmx list. */
    private static final String UI = "/ui/budgets";

    /** The generated htmx form path. */
    private static final String FORM = UI + "/form/";

    /** The role every caller holds. */
    private static final String USER = "USER";

    /** The role that reads the account in full. */
    private static final String ADMIN = "ADMIN";

    /** The administrator's subject. */
    private static final String DANA = "masked-admin-dana";

    /** The user's subject. */
    private static final String ALICE = "masked-user-alice";

    /** The account the budget is filed with. */
    private static final String ACCOUNT = "1234567890";

    /** What a user without the role reads of the account. */
    private static final String MASKED = "***7890";

    /** The markup of the account input. */
    private static final String ACCOUNT_INPUT = "name=\"accountNumber\"";

    /** The edit link of a budget row, which carries its identifier. */
    private static final Pattern ROW_LINK = Pattern.compile("/ui/budgets/form/([0-9a-f-]{36})");

    /** The opening of an input value attribute. */
    private static final String VALUE = "value=\"";

    /** The HTTP {@code Authorization} header name. */
    private static final String AUTHORIZATION = "Authorization";

    /** Drives the running application over HTTP. */
    @Autowired
    private RestTestClient client;

    /** Mints a bearer token for any subject and roles. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    @Test
    void shouldNotOfferTheMaskedAccountOnTheEditFormOfUserWithoutTheRole() {

        final String id = fileAsAdministrator();

        assertThat(html(clientFor(ALICE, USER), FORM + id)).doesNotContain(ACCOUNT_INPUT).contains("name=\"title\"");
        assertThat(html(clientFor(DANA, ADMIN, USER), FORM + id)).contains(ACCOUNT_INPUT);
    }

    @Test
    void shouldKeepTheStoredAccountWhenUserWithoutTheRoleSavesAnotherField() {

        final String id = fileAsAdministrator();

        clientFor(ALICE, USER).post()
            .uri(UI + "/" + id)
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .body("title=Renamed")
            .exchange()
            .expectStatus()
            .is3xxRedirection();

        assertThat(stored(id)).contains(VALUE + "Renamed\"").contains(VALUE + ACCOUNT + "\"");
    }

    @Test
    void shouldRefuseCraftedSubmissionCarryingTheMaskAndChangeNothing() {

        final String id = fileAsAdministrator();

        clientFor(ALICE, USER).post()
            .uri(UI + "/" + id)
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .body("title=Smuggled&accountNumber=" + MASKED)
            .exchange()
            .expectStatus()
            .isBadRequest();

        assertThat(stored(id)).contains(VALUE + "Travel\"").contains(VALUE + ACCOUNT + "\"");
    }

    private String fileAsAdministrator() {

        final RestTestClient dana = clientFor(DANA, ADMIN, USER);
        final Set<String> before = rowIds(html(dana, UI));

        dana.post()
            .uri(UI)
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .body("title=Travel&amount=1200&accountNumber=" + ACCOUNT)
            .exchange()
            .expectStatus()
            .is3xxRedirection();

        final Set<String> created = rowIds(html(dana, UI));
        created.removeAll(before);

        assertThat(created).as("the form stored one new budget").hasSize(1);

        return created.iterator().next();
    }

    private static Set<String> rowIds(final String page) {

        final Set<String> ids = new HashSet<>();
        final Matcher row = ROW_LINK.matcher(page);

        while (row.find()) {

            ids.add(row.group(1));
        }
        return ids;
    }

    private String stored(final String id) {

        return html(clientFor(DANA, ADMIN, USER), FORM + id);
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
            .defaultHeader(AUTHORIZATION, "Bearer " + jwtTestFactory.mintForSubject(subject, roles))
            .build();
    }
}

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

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves the generated htmx views follow {@code @OwnedBy}, over HTTP against the
 * running application.
 *
 * <p>
 * The generated suite authenticates as one subject and asserts what it wrote comes
 * back, which a view offering Edit on every row satisfies perfectly. Only two
 * callers who differ by role — a listener and the administrator who curates the
 * shared memos — can tell a gated row from an ungated one, so each case here pairs
 * what the viewer is offered with what they are not.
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
class MemoOwnedFrontendFT {

    /** The generated JSON collection endpoint. */
    private static final String API = "/api/memos";

    /** The generated htmx list. */
    private static final String UI = "/ui/memos";

    /** The generated htmx form path. */
    private static final String FORM = UI + "/form";

    /** The role every caller holds. */
    private static final String USER = "USER";

    /** The role that may write a shared memo. */
    private static final String ADMIN = "ADMIN";

    /** The listener's subject. */
    private static final String ALICE = "listener-alice";

    /** The administrator's subject. */
    private static final String DANA = "admin-dana";

    /** The HTTP {@code Authorization} header name. */
    private static final String AUTHORIZATION = "Authorization";

    /** The bearer-token scheme prefix. */
    private static final String BEARER = "Bearer ";

    /** The htmx form's sharing-choice input. */
    private static final String SHARING_INPUT = "name=\"sharing\"";

    /** The markup of an owner input, which no form may render. */
    private static final String OWNER_INPUT = "name=\"owner\"";

    /** The separator between a collection path and a row's identifier. */
    private static final String ROW_SEPARATOR = "/";

    /** The key a stored memo's text is answered under. */
    private static final String TEXT = "text";

    /** The administrator's own draft, naming her as its owner. */
    private static final String OWN_DRAFT = "{\"text\":\"Draft\",\"owner\":\"" + DANA + "\"}";

    /** The key a stored memo's owner is answered under. */
    private static final String OWNER = "owner";

    /** Types a JSON object body. */
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT
        = new ParameterizedTypeReference<>() {

        };

    /** Drives the running application over HTTP. */
    @Autowired
    private RestTestClient client;

    /** Mints a bearer token for any subject and roles. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    // Alice reads the shared memo but may not change it: the server would answer either action with
    // "not found". Her own memo, on the same page, keeps both -- so the gate is per row, not per page.
    @Test
    void shouldOfferWriteActionsOnlyOnRowsTheViewerMayWrite() {

        final String shared = createAs(clientFor(DANA, ADMIN, USER), "{\"text\":\"Curated\"}");
        final String own = createAs(clientFor(ALICE, USER), "{\"text\":\"Mine\"}");

        final String page = html(clientFor(ALICE, USER), UI);

        assertThat(page).contains("Curated").contains("Mine");
        assertThat(page).doesNotContain(editLink(shared)).doesNotContain(deleteControl(shared));
        assertThat(page).contains(editLink(own)).contains(deleteControl(own));
    }

    @Test
    void shouldOfferTheAdministratorWriteActionsOnSharedRows() {

        final String shared = createAs(clientFor(DANA, ADMIN, USER), "{\"text\":\"Curated for all\"}");

        assertThat(html(clientFor(DANA, ADMIN, USER), UI)).contains(editLink(shared));
    }

    // The server decides the owner, so a form asking for one would ask for a value it overrules.
    @Test
    void shouldNeverAskListenerForOwner() {

        final String form = html(clientFor(ALICE, USER), FORM);

        assertThat(form).contains("name=\"text\"").doesNotContain(OWNER_INPUT).doesNotContain(SHARING_INPUT);
    }

    @Test
    void shouldOfferTheAdministratorJustMeOrEveryoneStartingOnJustMe() {

        final String form = html(clientFor(DANA, ADMIN, USER), FORM);

        assertThat(form).doesNotContain(OWNER_INPUT)
            .contains(SHARING_INPUT)
            .contains("Just me")
            .contains("Everyone")
            .contains("value=\"PRIVATE\" checked");
    }

    // An update carries the whole row, and to the administrator an absent owner means "shared". A form
    // that merely dropped the owner field would publish her own memo the moment she saved it.
    @Test
    void shouldKeepTheAdministratorsOwnMemoHersWhenSheSavesIt() {

        final RestTestClient dana = clientFor(DANA, ADMIN, USER);
        final String own = createAs(dana, OWN_DRAFT);

        submit(dana, rowPath(own), "text=Final");

        assertThat(read(dana, own)).containsEntry(TEXT, "Final").containsEntry(OWNER, DANA);
    }

    @Test
    void shouldShareTheAdministratorsMemoOnlyWhenSheChoosesEveryone() {

        final RestTestClient dana = clientFor(DANA, ADMIN, USER);
        final String own = createAs(dana, OWN_DRAFT);

        submit(dana, rowPath(own), "text=For everyone&sharing=EVERYONE");

        assertThat(read(dana, own)).containsEntry(TEXT, "For everyone").containsEntry(OWNER, null);
    }

    @Test
    void shouldStoreListenersNewMemoAsTheirOwn() {

        final RestTestClient alice = clientFor(ALICE, USER);

        submit(alice, UI, "text=Created from the form&sharing=EVERYONE");

        assertThat(html(alice, UI)).contains("Created from the form").contains(ALICE);
    }

    private static String rowPath(final String id) {

        return UI + ROW_SEPARATOR + id;
    }

    private static String editLink(final String id) {

        return FORM + ROW_SEPARATOR + id;
    }

    private static String deleteControl(final String id) {

        return "hx-delete=\"" + rowPath(id) + '"';
    }

    private static void submit(final RestTestClient caller, final String path, final String form) {

        caller.post()
            .uri(path)
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .body(form)
            .exchange()
            .expectStatus()
            .is3xxRedirection();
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

    private static Map<String, Object> read(final RestTestClient caller, final String id) {

        final Map<String,
            Object> body = caller.get()
                .uri(API + ROW_SEPARATOR + id)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(body).as("a stored memo answers its representation").isNotNull();

        return body;
    }

    private static String createAs(final RestTestClient caller, final String body) {

        final Map<String,
            Object> created = caller.post()
                .uri(API)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .exchange()
                .expectStatus()
                .is2xxSuccessful()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(created).as("a created memo answers its own representation").isNotNull();

        return String.valueOf(created.get("id"));
    }

    private RestTestClient clientFor(final String subject, final String... roles) {

        return client.mutate()
            .defaultHeader(AUTHORIZATION, BEARER + jwtTestFactory.mintForSubject(subject, roles))
            .build();
    }
}

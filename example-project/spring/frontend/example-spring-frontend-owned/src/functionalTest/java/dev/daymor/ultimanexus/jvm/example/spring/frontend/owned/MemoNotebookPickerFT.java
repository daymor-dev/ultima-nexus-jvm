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

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves the generated htmx form picks a to-one relationship, over HTTP against the running application, and that
 * it picks only among the rows the viewer may read.
 *
 * <p>
 * A memo is filed in a notebook, and notebooks are owned. Each case therefore pairs a viewer with a notebook of
 * their own and one someone else owns: the form offers the first and never the second, a submission naming the
 * second is refused and stores nothing, and a submission naming the first is stored and shown again as the form's
 * starting choice.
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
class MemoNotebookPickerFT {

    /** The generated JSON collection endpoint of the memos. */
    private static final String MEMOS_API = "/api/memos";

    /** The generated JSON collection endpoint of the notebooks. */
    private static final String NOTEBOOKS_API = "/api/notebooks";

    /** The generated htmx list. */
    private static final String UI = "/ui/memos";

    /** The generated htmx form path. */
    private static final String FORM = UI + "/form";

    /** The role every caller holds. */
    private static final String USER = "USER";

    /** The first viewer's subject. */
    private static final String ALICE = "listener-alice";

    /** The second viewer's subject. */
    private static final String BOB = "listener-bob";

    /** The HTTP {@code Authorization} header name. */
    private static final String AUTHORIZATION = "Authorization";

    /** The bearer-token scheme prefix. */
    private static final String BEARER = "Bearer ";

    /** The key an answered row carries its identifier under. */
    private static final String ID = "id";

    /** The separator between a collection path and a row's identifier. */
    private static final String ROW_SEPARATOR = "/";

    /** The form field naming the notebook. */
    private static final String NOTEBOOK_FIELD = "notebook=";

    /** Opens a choice's value in the rendered form. */
    private static final String OPTION_VALUE = "value=\"";

    /** How much of a random identifier makes a title unique to one case. */
    private static final int SUFFIX_LENGTH = 8;

    /** The select the form renders for the notebook. */
    private static final String PICKER = "<select";

    /** Types a JSON object body. */
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT
        = new ParameterizedTypeReference<>() {

        };

    /** The property keeping a persistence session open for the whole request. */
    private static final String OPEN_IN_VIEW = "spring.jpa.open-in-view";

    /** Reads the application's configuration. */
    @Autowired
    private Environment environment;

    /** Drives the running application over HTTP. */
    @Autowired
    private RestTestClient client;

    /** Mints a bearer token for any subject and roles. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    @Test
    void shouldOfferTheViewerOnlyTheNotebooksTheyMayRead() {

        final RestTestClient alice = clientFor(ALICE);
        final String mine = createNotebook(alice, unique("Alice errands"));
        final String theirs = createNotebook(clientFor(BOB), unique("Bob secrets"));

        final String form = html(alice, FORM);

        assertThat(form).contains(PICKER).contains(OPTION_VALUE + mine + "\"").doesNotContain(theirs);
    }

    @Test
    void shouldShowEachNotebookByItsTitleAndOfferNoneAsTheFirstChoice() {

        final RestTestClient alice = clientFor(ALICE);
        final String title = unique("Garden");
        final String notebook = createNotebook(alice, title);

        assertThat(html(alice, FORM)).contains("<option value=\"\"></option>")
            .contains(OPTION_VALUE + notebook + "\">" + title + "</option>");
    }

    @Test
    void shouldFileTheMemoInTheChosenNotebook() {

        final RestTestClient alice = clientFor(ALICE);
        final String notebook = createNotebook(alice, unique("Work"));
        final String text = unique("Plan the sprint");

        submit(alice, UI, memoForm(text) + NOTEBOOK_FIELD + notebook).expectStatus().is3xxRedirection();

        assertThat(editForm(alice, text)).contains(selected(notebook));
    }

    @Test
    void shouldStartTheEditFormOnTheNotebookTheMemoIsFiledIn() {

        final RestTestClient alice = clientFor(ALICE);
        final String notebook = createNotebook(alice, unique("Home"));
        final String text = unique("Fix the tap");
        submit(alice, UI, memoForm(text) + NOTEBOOK_FIELD + notebook).expectStatus().is3xxRedirection();

        assertThat(editForm(alice, text)).contains(selected(notebook));
    }

    @Test
    void shouldStoreTheMemoWithNoNotebookWhenNoneIsChosen() {

        final RestTestClient alice = clientFor(ALICE);
        final String text = unique("Loose note");

        submit(alice, UI, memoForm(text) + NOTEBOOK_FIELD).expectStatus().is3xxRedirection();

        assertThat(editForm(alice, text)).doesNotContain("selected=\"selected\"");
    }

    // A notebook the viewer cannot read is not one they were offered: naming its identifier by hand must neither
    // file the memo under it nor store the memo at all.
    @Test
    void shouldRefuseNotebookTheViewerMayNotReadAndStoreNothing() {

        final String theirs = createNotebook(clientFor(BOB), unique("Bob private"));
        final RestTestClient alice = clientFor(ALICE);
        final String text = unique("Smuggled memo");

        submit(alice, UI, memoForm(text) + NOTEBOOK_FIELD + theirs).expectStatus().is4xxClientError();

        assertThat(html(alice, UI)).doesNotContain(text);
    }

    // The edit form reads one row with findById and renders it after the service answered, outside any transaction.
    // With the session closed again as the response leaves the service, a related row left lazy fails the page.
    @Test
    void shouldRenderTheEditFormOfMemoFiledInNotebookWithTheSessionClosedAfterTheRead() {

        final RestTestClient alice = clientFor(ALICE);
        final String notebook = createNotebook(alice, unique("Lazy"));
        final String text = unique("Filed memo");
        submit(alice, UI, memoForm(text) + NOTEBOOK_FIELD + notebook).expectStatus().is3xxRedirection();

        assertThat(environment.getProperty(OPEN_IN_VIEW, Boolean.class)).as("no session is open in view").isFalse();
        assertThat(editForm(alice, text)).contains(selected(notebook));
    }

    private static
        RestTestClient.ResponseSpec submit(final RestTestClient caller, final String path, final String form) {

        return caller.post().uri(path).contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).exchange();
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

        return body.replaceAll("\\s+", " ");
    }

    private static String createNotebook(final RestTestClient caller, final String title) {

        final Map<String,
            Object> created = caller.post()
                .uri(NOTEBOOKS_API)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("title", title))
                .exchange()
                .expectStatus()
                .is2xxSuccessful()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(created).as("a created notebook answers its own representation").isNotNull();

        return String.valueOf(created.get(ID));
    }

    // The memo the form stored is found through the list the viewer sees, which carries the text unique to the case.
    private static String memoNamed(final RestTestClient caller, final String text) {

        final Map<String,
            Object> page = caller.get()
                .uri(MEMOS_API + "?size=200")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(page).isNotNull();
        final Object content = page.get("content");
        assertThat(content).isInstanceOf(List.class);

        return ((List<?>) content).stream()
            .map(row -> (Map<?, ?>) row)
            .filter(row -> text.equals(row.get("text")))
            .map(row -> String.valueOf(row.get(ID)))
            .findFirst()
            .orElseThrow(() -> new AssertionError("no stored memo says " + text));
    }

    private static String memoForm(final String text) {

        return "text=" + text + '&';
    }

    private static String selected(final String notebook) {

        return OPTION_VALUE + notebook + "\" selected=\"selected\"";
    }

    // What the form starts on is what the memo was stored with, read back the way a person would see it.
    private static String editForm(final RestTestClient caller, final String text) {

        return html(caller, FORM + ROW_SEPARATOR + memoNamed(caller, text));
    }

    // The memos and notebooks share one database across the suite, so every title is made unique to its case.
    private static String unique(final String title) {

        return title + ' ' + UUID.randomUUID().toString().substring(0, SUFFIX_LENGTH);
    }

    private RestTestClient clientFor(final String subject) {

        return client.mutate()
            .defaultHeader(AUTHORIZATION, BEARER + jwtTestFactory.mintForSubject(subject, USER))
            .build();
    }
}

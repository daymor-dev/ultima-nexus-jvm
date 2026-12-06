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
import java.util.regex.Pattern;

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
 * Proves the generated htmx form searches the notebooks a memo is filed in by what is typed, over HTTP against the
 * running application, instead of listing every notebook: one bounded page opens the form, the search finds a
 * notebook past it, the notebook already chosen stays chosen, and only the notebooks the viewer may read are ever
 * found or accepted.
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
class MemoNotebookSearchFT {

    /** The generated JSON collection endpoint of the notebooks. */
    private static final String NOTEBOOKS_API = "/api/notebooks";

    /** The generated htmx list. */
    private static final String UI = "/ui/memos";

    /** The generated htmx form path. */
    private static final String FORM = UI + "/form";

    /** The path the form's search box asks for the notebooks matching what was typed. */
    private static final String SEARCH = FORM + "/picker/notebook";

    /** The role every caller holds. */
    private static final String USER = "USER";

    /** The first viewer's subject. */
    private static final String ALICE = "search-alice";

    /** The second viewer's subject. */
    private static final String BOB = "search-bob";

    /** The HTTP {@code Authorization} header name. */
    private static final String AUTHORIZATION = "Authorization";

    /** The bearer-token scheme prefix. */
    private static final String BEARER = "Bearer ";

    /** The key an answered row carries its identifier under. */
    private static final String ID = "id";

    /** How much of a random identifier makes a title unique to one case. */
    private static final int SUFFIX_LENGTH = 8;

    /** More notebooks than one page holds, so a notebook can be past the first page. */
    private static final int MORE_THAN_A_PAGE = 25;

    /** The most choices a form opens with: the framework's page cap. */
    private static final int PAGE = 20;

    /** A choice offered by a drop-down, other than the empty one. */
    private static final Pattern CHOICE = Pattern.compile("<option value=\"[^\"]+\"");

    /** The request parameter carrying what was typed. */
    private static final String TYPED = "un-q=";

    /** The start of the title of the notebook the cases look for. */
    private static final String NEEDLE = "Needle-";

    /** What is typed to find it, in another case. */
    private static final String NEEDLE_TYPED = "needle-";

    /** Opens a choice's value in the rendered form. */
    private static final String VALUE = "value=\"";

    /** Closes a choice. */
    private static final String OPTION_END = "</option>";

    /** The start of the titles of the notebooks that fill the first page. */
    private static final String FILLER = "Filler-";

    /** Ends the title of the notebook the second viewer owns. */
    private static final String BOB_SUFFIX = "-bob";

    /** Opens the chosen notebook as the form renders it. */
    private static final String SELECTED_NEEDLE = "\" selected=\"selected\">Needle-";

    /** The form field naming the memo's text. */
    private static final String TEXT_FIELD = "text=";

    /** The form field naming the notebook. */
    private static final String NOTEBOOK_FIELD = "&notebook=";

    /** The key a page of rows carries them under. */
    private static final String CONTENT = "content";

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

    @Test
    void shouldOpenTheFormWithOneBoundedPageOfNotebooksAndSearchBox() {

        final RestTestClient alice = clientFor(ALICE);
        final String token = token();
        fill(alice, token);

        final String form = html(alice, FORM);

        assertThat(form).contains("hx-get=\"" + SEARCH + "\"").contains("name=\"un-q\"");
        assertThat(CHOICE.matcher(form).results().count()).isLessThanOrEqualTo(PAGE);
    }

    @Test
    void shouldFindNotebookPastTheFirstPageByWhatIsTypedWhateverItsCase() {

        final RestTestClient alice = clientFor(ALICE);
        final String token = token();
        fill(alice, token);
        final String needle = createNotebook(alice, NEEDLE + token);

        final String found = html(alice, SEARCH + '?' + TYPED + NEEDLE_TYPED + token);

        assertThat(found).contains(VALUE + needle + "\">Needle-" + token + OPTION_END).doesNotContain(FILLER + token);
    }

    @Test
    void shouldNeverFindNotebookTheViewerMayNotRead() {

        final String token = token();
        final String theirs = createNotebook(clientFor(BOB), NEEDLE + token + BOB_SUFFIX);
        final RestTestClient alice = clientFor(ALICE);
        createNotebook(alice, NEEDLE + token + "-mine");

        final String found = html(alice, SEARCH + '?' + TYPED + NEEDLE_TYPED + token);

        assertThat(found).contains("-mine</option>").doesNotContain(theirs).doesNotContain(BOB_SUFFIX);
    }

    @Test
    void shouldKeepTheChosenNotebookAmongTheRowsOfAnUnrelatedSearch() {

        final RestTestClient alice = clientFor(ALICE);
        final String token = token();
        fill(alice, token);
        final String needle = createNotebook(alice, NEEDLE + token);

        final String found = html(alice, SEARCH + '?' + TYPED + "filler-" + token + "-00&notebook=" + needle);

        assertThat(found).contains(VALUE + needle + SELECTED_NEEDLE + token + OPTION_END)
            .contains(FILLER + token + "-00");
    }

    @Test
    void shouldFileTheMemoInNotebookChosenFromTheSearchAndShowItsTitleWhenEdited() {

        final RestTestClient alice = clientFor(ALICE);
        final String token = token();
        fill(alice, token);
        final String needle = createNotebook(alice, NEEDLE + token);
        final String text = "Filed-" + token;

        submit(alice, TEXT_FIELD + text + NOTEBOOK_FIELD + needle).expectStatus().is3xxRedirection();

        assertThat(html(alice, FORM + '/' + memoNamed(alice, text)))
            .contains(VALUE + needle + SELECTED_NEEDLE + token + OPTION_END);
    }

    @Test
    void shouldRefuseNotebookTheViewerMayNotReadAndStoreNothing() {

        final String token = token();
        final String theirs = createNotebook(clientFor(BOB), "Secret-" + token);
        final RestTestClient alice = clientFor(ALICE);
        final String text = "Smuggled-" + token;

        submit(alice, TEXT_FIELD + text + NOTEBOOK_FIELD + theirs).expectStatus().is4xxClientError();

        assertThat(html(alice, UI)).doesNotContain(text);
    }

    @Test
    void shouldRefuseAnIdentifierThatNamesNoNotebookAndOneThatIsNoIdentifier() {

        final RestTestClient alice = clientFor(ALICE);
        final String text = "Nowhere-" + token();

        submit(alice, TEXT_FIELD + text + NOTEBOOK_FIELD + UUID.randomUUID()).expectStatus().is4xxClientError();
        submit(alice, TEXT_FIELD + text + "&notebook=nonsense").expectStatus().is4xxClientError();

        assertThat(html(alice, UI)).doesNotContain(text);
    }

    private static RestTestClient.ResponseSpec submit(final RestTestClient caller, final String form) {

        return caller.post().uri(UI).contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).exchange();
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

    private static void fill(final RestTestClient caller, final String token) {

        for (int index = 0; index < MORE_THAN_A_PAGE; index++) {

            createNotebook(caller, FILLER + token + '-' + "%02d".formatted(index));
        }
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
                .uri("/api/memos?size=200")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(page).isNotNull();
        assertThat(page.get(CONTENT)).isInstanceOf(List.class);

        return ((List<?>) page.get(CONTENT)).stream()
            .map(row -> (Map<?, ?>) row)
            .filter(row -> text.equals(row.get("text")))
            .map(row -> String.valueOf(row.get(ID)))
            .findFirst()
            .orElseThrow(() -> new AssertionError("no stored memo says " + text));
    }

    // The notebooks are shared across the suite, so every title is made unique to its case.
    private static String token() {

        return UUID.randomUUID().toString().substring(0, SUFFIX_LENGTH);
    }

    private RestTestClient clientFor(final String subject) {

        return client.mutate()
            .defaultHeader(AUTHORIZATION, BEARER + jwtTestFactory.mintForSubject(subject, USER))
            .build();
    }
}

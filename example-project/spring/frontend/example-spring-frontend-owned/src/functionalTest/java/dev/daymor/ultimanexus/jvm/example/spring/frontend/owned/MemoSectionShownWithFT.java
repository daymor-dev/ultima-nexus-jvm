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

import org.jspecify.annotations.Nullable;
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
 * Proves the generated htmx form shows a memo's section only once a notebook is chosen, over HTTP against the
 * running application: the form leaves the section out until then, choosing a notebook fetches it from the server
 * without script, and a section submitted for a memo filed in no notebook is not stored.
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
class MemoSectionShownWithFT {

    /** The generated JSON collection endpoint of the notebooks. */
    private static final String NOTEBOOKS_API = "/api/notebooks";

    /** The generated JSON collection endpoint of the memos. */
    private static final String MEMOS_API = "/api/memos";

    /** The generated htmx list. */
    private static final String UI = "/ui/memos";

    /** The generated htmx form path. */
    private static final String FORM = UI + "/form";

    /** The path the form asks for the fields shown with the notebook. */
    private static final String SHOWN_WITH = FORM + "/shown-with/notebook";

    /** The role every caller holds. */
    private static final String USER = "USER";

    /** The viewer's subject. */
    private static final String VIEWER = "section-alice";

    /** The HTTP {@code Authorization} header name. */
    private static final String AUTHORIZATION = "Authorization";

    /** The bearer-token scheme prefix. */
    private static final String BEARER = "Bearer ";

    /** The key an answered row carries its identifier under. */
    private static final String ID = "id";

    /** How much of a random identifier makes a text unique to one case. */
    private static final int SUFFIX_LENGTH = 8;

    /** The input the section is edited with. */
    private static final String SECTION_INPUT = "name=\"section\"";

    /** The wrapper the section is rendered in. */
    private static final String SECTION_WRAPPER = "id=\"un-field-section\"";

    /** Marks a fragment as a replacement of an element already on the page. */
    private static final String REPLACEMENT = "hx-swap-oob=\"true\"";

    /** The form field naming the memo's text. */
    private static final String TEXT_FIELD = "text=";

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
    void shouldLeaveTheSectionOutOfTheFormUntilNotebookIsChosen() {

        final String form = html(FORM);

        assertThat(form).contains(SECTION_WRAPPER).doesNotContain(SECTION_INPUT);
    }

    @Test
    void shouldAskTheServerForTheSectionWhenTheNotebookChangesWithoutScript() {

        final String form = html(FORM);

        assertThat(form).containsPattern("<select[^>]*hx-get=\"" + SHOWN_WITH + "\"")
            .containsPattern("<select[^>]*hx-swap=\"none\"")
            .doesNotContain("onchange");
    }

    @Test
    void shouldAnswerTheSectionAsReplacementOfItselfOnceNotebookIsChosen() {

        final String notebook = createNotebook("Shown " + suffix());

        final String fetched = html(SHOWN_WITH + "?notebook=" + notebook + "&section=Intro");

        assertThat(fetched).contains(SECTION_WRAPPER)
            .contains(REPLACEMENT)
            .contains(SECTION_INPUT)
            .contains("value=\"Intro\"");
    }

    @Test
    void shouldAnswerTheSectionAsGoneOnceTheNotebookIsCleared() {

        final String fetched = html(SHOWN_WITH + "?notebook=&section=Intro");

        assertThat(fetched).contains(SECTION_WRAPPER)
            .contains(REPLACEMENT)
            .doesNotContain(SECTION_INPUT)
            .doesNotContain("Intro");
    }

    @Test
    void shouldStoreTheSectionOfMemoFiledInNotebookAndShowItWhenEdited() {

        final String notebook = createNotebook("Kept " + suffix());
        final String text = "Sectioned " + suffix();

        submit(TEXT_FIELD + text + "&notebook=" + notebook + "&section=Chapter1").expectStatus().is3xxRedirection();

        final String id = memoNamed(text);
        assertThat(html(FORM + '/' + id)).contains(SECTION_INPUT).contains("value=\"Chapter1\"");
    }

    @Test
    void shouldStoreNoSectionForMemoFiledInNoNotebook() {

        final String text = "Loose " + suffix();

        submit(TEXT_FIELD + text + "&notebook=&section=Stray").expectStatus().is3xxRedirection();

        assertThat(storedSection(text)).isNull();
    }

    @Test
    void shouldStoreNoSectionWhenTheBrowserSendsNoneAtAll() {

        final String text = "Plain " + suffix();

        submit(TEXT_FIELD + text).expectStatus().is3xxRedirection();

        assertThat(storedSection(text)).isNull();
    }

    private RestTestClient.ResponseSpec submit(final String form) {

        return alice().post().uri(UI).contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).exchange();
    }

    private String html(final String path) {

        final String body = alice().get()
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

    private String createNotebook(final String title) {

        final Map<String,
            Object> created = alice().post()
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

    private String memoNamed(final String text) {

        return String.valueOf(storedMemo(text).get(ID));
    }

    private @Nullable String storedSection(final String text) {

        final Object section = storedMemo(text).get("section");

        if (section == null) {

            return null;
        }
        return section.toString();
    }

    // The memo the form stored is found through the list the viewer sees, which carries the text unique to the case.
    private Map<?, ?> storedMemo(final String text) {

        final Map<String,
            Object> page = alice().get()
                .uri(MEMOS_API + "?size=200")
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
            .findFirst()
            .orElseThrow(() -> new AssertionError("no stored memo says " + text));
    }

    private static String suffix() {

        return UUID.randomUUID().toString().substring(0, SUFFIX_LENGTH);
    }

    private RestTestClient alice() {

        return client.mutate()
            .defaultHeader(AUTHORIZATION, BEARER + jwtTestFactory.mintForSubject(VIEWER, USER))
            .build();
    }
}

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

package dev.daymor.ultimanexus.jvm.example.spring.frontend.children;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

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
 * Proves the ordered-children editors of a notebook apply the rules of the pages they store, not only the notebook's,
 * over HTTP against the running application and its real database: on the REST endpoints a Compose app or a typed
 * client calls and on the htmx page.
 *
 * <p>
 * The notebook admits every {@code USER}, its pages only an {@code EDITOR}, and the pages' save expression refuses a
 * suspended caller (decided once, before anything is written) and a page whose text starts with {@code Sealed}
 * (decided for each page). Each refusal is a {@code 403} and stores nothing, not even the valid pages that came first
 * in the same list.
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
class NotebookChildrenEditorAuthorizationFT {

    /** The generated JSON collection endpoint of the notebooks. */
    private static final String API = "/api/notebooks";

    /** The generated htmx base of the notebooks. */
    private static final String UI = "/ui/notebooks";

    /** The role every caller of the notebooks holds. */
    private static final String USER = "USER";

    /** The role that may write pages. */
    private static final String EDITOR = "EDITOR";

    /** The role that the pages' save expression refuses. */
    private static final String SUSPENDED = "SUSPENDED";

    /** A role the notebooks do not admit. */
    private static final String STRANGER = "STRANGER";

    /** The HTTP {@code Authorization} header name. */
    private static final String AUTHORIZATION = "Authorization";

    /** The bearer-token scheme prefix. */
    private static final String BEARER = "Bearer ";

    /** The key an answered row carries its inputs' text under. */
    private static final String VALUES = "values";

    /** The key of the one input of a page. */
    private static final String TEXT = "text";

    /** The text of the page the editor stores. */
    private static final String ARRIVED = "Arrived";

    /** The list storing one valid page. */
    private static final String ONE_PAGE = "[{\"values\":{\"text\":\"Arrived\"}}]";

    /** The list a refused caller sends. */
    private static final String SMUGGLED = "[{\"values\":{\"text\":\"Smuggled\"}}]";

    /** A valid page followed by a sealed one. */
    private static final String VALID_THEN_SEALED
        = "[{\"values\":{\"text\":\"Arrived\"}},{\"values\":{\"text\":\"Sealed letter\"}}]";

    /** The form the htmx editor posts to store a page. */
    private static final String SAVE_SMUGGLED = "row[0].id=&row[0].text=Smuggled&un-action=save";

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
    void shouldStorePagesForCallerHoldingThePagesWriteRole() {

        final RestTestClient editor = clientFor("nb-editor", USER, EDITOR);
        final UUID notebook = notebook(editor, "Field notes");

        replace(editor, notebook, ONE_PAGE).expectStatus().isOk();

        assertThat(pages(editor, notebook)).containsExactly(ARRIVED);
    }

    @Test
    void shouldLetCallerWithoutThePagesWriteRoleReadThemButRefuseToReplaceThemAndStoreNothing() {

        final RestTestClient editor = clientFor("nb-editor-a", USER, EDITOR);
        final UUID notebook = notebook(editor, "Read only pages");
        replace(editor, notebook, ONE_PAGE).expectStatus().isOk();
        final RestTestClient reader = clientFor("nb-reader", USER);

        assertThat(pages(reader, notebook)).containsExactly(ARRIVED);
        replace(reader, notebook, SMUGGLED).expectStatus().isForbidden();

        assertThat(pages(editor, notebook)).containsExactly(ARRIVED);
    }

    @Test
    void shouldRefuseCallerHoldingNoRoleOfTheNotebooksOnTheReadAndTheReplace() {

        final RestTestClient editor = clientFor("nb-editor-b", USER, EDITOR);
        final UUID notebook = notebook(editor, "Walled notes");
        final RestTestClient stranger = clientFor("nb-stranger", STRANGER);

        stranger.get().uri(editorPath(notebook)).exchange().expectStatus().isForbidden();
        replace(stranger, notebook, SMUGGLED).expectStatus().isForbidden();

        assertThat(pages(editor, notebook)).isEmpty();
    }

    @Test
    void shouldRefuseSuspendedCallerOnceBeforeAnythingIsWritten() {

        final RestTestClient editor = clientFor("nb-editor-c", USER, EDITOR);
        final UUID notebook = notebook(editor, "Suspended notes");
        replace(editor, notebook, ONE_PAGE).expectStatus().isOk();

        replace(clientFor("nb-suspended", USER, EDITOR, SUSPENDED), notebook, SMUGGLED).expectStatus().isForbidden();

        assertThat(pages(editor, notebook)).containsExactly(ARRIVED);
    }

    @Test
    void shouldRefuseTheWholeListWhenOnePageIsSealedAndStoreNoneOfIt() {

        final RestTestClient editor = clientFor("nb-editor-d", USER, EDITOR);
        final UUID notebook = notebook(editor, "Sealed notes");

        replace(editor, notebook, VALID_THEN_SEALED).expectStatus().isForbidden();

        assertThat(pages(editor, notebook)).isEmpty();
    }

    @Test
    void shouldRefuseToRemovePagesForCallerFailingTheSaveExpression() {

        final RestTestClient editor = clientFor("nb-editor-e", USER, EDITOR);
        final UUID notebook = notebook(editor, "Kept notes");
        replace(editor, notebook, ONE_PAGE).expectStatus().isOk();

        replace(clientFor("nb-suspended-b", USER, EDITOR, SUSPENDED), notebook, "[]").expectStatus().isForbidden();

        assertThat(pages(editor, notebook)).containsExactly(ARRIVED);
    }

    @Test
    void shouldApplyThePagesRulesOnTheHtmxPageAsWell() {

        final RestTestClient editor = clientFor("nb-editor-f", USER, EDITOR);
        final UUID notebook = notebook(editor, "Page notes");
        final RestTestClient reader = clientFor("nb-reader-b", USER);

        reader.get().uri(htmxPath(notebook)).accept(MediaType.TEXT_HTML).exchange().expectStatus().isOk();
        post(reader, notebook, SAVE_SMUGGLED).expectStatus().isForbidden();
        post(editor, notebook, SAVE_SMUGGLED).expectStatus().isOk();

        assertThat(pages(editor, notebook)).containsExactly("Smuggled");
    }

    private RestTestClient.ResponseSpec replace(final RestTestClient caller, final UUID notebook, final String rows) {

        return caller.put().uri(editorPath(notebook)).contentType(MediaType.APPLICATION_JSON).body(rows).exchange();
    }

    private RestTestClient.ResponseSpec post(final RestTestClient caller, final UUID notebook, final String form) {

        return caller.post()
            .uri(htmxPath(notebook))
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .body(form)
            .exchange();
    }

    private static String editorPath(final UUID notebook) {

        return API + '/' + notebook + "/pages-editor";
    }

    private static String htmxPath(final UUID notebook) {

        return UI + '/' + notebook + "/children/pages";
    }

    private static UUID notebook(final RestTestClient caller, final String title) {

        final Map<String,
            Object> created = caller.post()
                .uri(API)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"title\":\"" + title + "\"}")
                .exchange()
                .expectStatus()
                .is2xxSuccessful()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(created).as("a created notebook answers its own representation").isNotNull();

        return UUID.fromString(String.valueOf(created.get("id")));
    }

    // The texts of the notebook's pages as the editor reads them for a caller who may.
    @SuppressWarnings("unchecked")
    private List<String> pages(final RestTestClient reader, final UUID notebook) {

        final Map<String,
            Object> editor = reader.get()
                .uri(editorPath(notebook))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(editor).isNotNull();
        final List<String> texts = new ArrayList<>();

        for (final Map<String, Object> row: (List<Map<String, Object>>) editor.get("rows")) {

            texts.add(String.valueOf(((Map<String, Object>) row.get(VALUES)).get(TEXT)));
        }
        return texts;
    }

    private RestTestClient clientFor(final String subject, final String... roles) {

        return client.mutate()
            .defaultHeader(AUTHORIZATION, BEARER + jwtTestFactory.mintForSubject(subject, roles))
            .build();
    }
}

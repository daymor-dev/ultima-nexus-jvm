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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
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
 * Proves the generated htmx edit page edits the ordered items of a checklist in place, over HTTP against the running
 * application and its real database.
 *
 * <p>
 * The page holds no state: the edit page loads the editor as a partial, and every button posts the whole working list
 * with the action pressed. Each case plays the browser - it posts what the form would post, reads the partial it gets
 * back - and checks what is stored through the checklist's own REST listing, which is what shows the order: the items
 * are listed by their position, and the editor is what sets it.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
@AutoConfigureRestTestClient
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=true")
@ActiveProfiles("test")
// One method per case of the editor (load, add, move, edit, remove, refuse) plus the browser's helpers: the count is
// the size of the proof, not a decomposition smell.
@SuppressWarnings("PMD.TooManyMethods")
class ChecklistChildrenEditorFT {

    /** The generated REST collection of the checklists. */
    private static final String CHECKLISTS_API = "/api/checklists";

    /** The generated htmx base of the checklists. */
    private static final String UI = "/ui/checklists";

    /** The action every button posts under. */
    private static final String ACTION = "un-action=";

    /** The action storing the list. */
    private static final String SAVE = ACTION + "save";

    /** The notice of a stored list. */
    private static final String STATUS = "role=\"status\"";

    /** The first item as an input shows it. */
    private static final String VALUE_SOCKS = "value=\"Socks\"";

    /** The second item as an input shows it. */
    private static final String VALUE_PASSPORT = "value=\"Passport\"";

    /** The key a listed item carries its place under. */
    private static final String POSITION = "position";

    /** The key a listed item carries its quantity under. */
    private static final String QUANTITY = "quantity";

    /** Runs of white space in a rendered page. */
    private static final String WHITESPACE = "\\s+";

    /** The quantity of the first item. */
    private static final int THREE = 3;

    /** The quantity of the first item once edited. */
    private static final int FOUR = 4;

    /** The first item. */
    private static final String SOCKS = "Socks";

    /** The second item. */
    private static final String PASSPORT = "Passport";

    /** Opens the first row of a posted list. */
    private static final String FIRST_ID = "row[0].id=";

    /** The key an answered row carries its identifier under. */
    private static final String ID = "id";

    /** The key a listed item carries its text under. */
    private static final String TEXT = "text";

    /** How much of a random identifier makes a title unique to one case. */
    private static final int SUFFIX_LENGTH = 8;

    /** Types a JSON object body. */
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT
        = new ParameterizedTypeReference<>() {

        };

    /** A hidden identifier input of the editor: {@code name="row[0].id" value="..."}. */
    private static final Pattern ROW_ID = Pattern.compile("name=\"row\\[(\\d+)]\\.id\" value=\"([^\"]*)\"");

    /** The HTTP test client bound to the running server, signed in as a user once the case starts. */
    @Autowired
    private RestTestClient client;

    /** Mints a bearer token for any subject and roles. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    // The application also holds secured entities, so its filter chain is on: the checklist is not secured itself, and
    // the person editing it is just signed in.
    @BeforeEach
    void signIn() {

        client = client.mutate()
            .defaultHeader("Authorization", "Bearer " + jwtTestFactory.mintForSubject("checklist-writer", "USER"))
            .build();
    }

    @Test
    void shouldLoadTheEditorOnTheEditPageOfStoredChecklist() {

        final UUID checklist = checklist();

        final String page = html(UI + "/form/" + checklist);

        assertThat(page).contains("hx-get=\"" + editor(checklist) + "\"").contains("hx-trigger=\"load\"");
    }

    @Test
    void shouldOfferNoEditorOnTheFormThatCreatesChecklist() {

        assertThat(html(UI + "/form")).doesNotContain("hx-get=\"/ui/checklists/");
    }

    @Test
    void shouldStoreTheAddedItemsInTheOrderTheyWereListed() {

        final UUID checklist = checklist();

        final String saved = post(checklist,
            "row[0].id=&row[0].text=Socks&row[0].quantity=3&"
                + "row[1].id=&row[1].text=Passport&row[1].quantity=&"
                + SAVE);

        assertThat(saved).contains(STATUS, ">Saved<", VALUE_SOCKS, VALUE_PASSPORT);
        assertThat(stored(checklist)).extracting(item -> item.get(TEXT)).containsExactly(SOCKS, PASSPORT);
        assertThat(stored(checklist)).extracting(item -> item.get(POSITION)).containsExactly(0, 1);
        assertThat(stored(checklist).getFirst().get(QUANTITY)).isEqualTo(THREE);
        assertThat(ids(saved)).as("every stored item now carries its identifier").hasSize(2).doesNotContain("");
    }

    @Test
    void shouldAddAnEmptyRowAndStoreNothingUntilSaved() {

        final UUID checklist = checklist();

        final String added = post(checklist, ACTION + "add");

        assertThat(added).contains("name=\"row[0].text\"").doesNotContain(STATUS);
        assertThat(stored(checklist)).isEmpty();
    }

    @Test
    void shouldMoveRowOnTheEditorWithoutStoringUntilSaved() {

        final UUID checklist = checklist();
        final List<String> ids = ids(post(checklist, two() + SAVE));

        final String moved = post(checklist, rows(ids, SOCKS, PASSPORT) + ACTION + "up:1");

        assertThat(moved.indexOf(VALUE_PASSPORT)).isLessThan(moved.indexOf(VALUE_SOCKS));
        assertThat(stored(checklist)).extracting(item -> item.get(TEXT))
            .as("moving alone stores nothing")
            .containsExactly(SOCKS, PASSPORT);

        post(checklist, rows(ids, PASSPORT, SOCKS) + SAVE);

        assertThat(stored(checklist)).extracting(item -> item.get(TEXT)).containsExactly(PASSPORT, SOCKS);
        assertThat(stored(checklist)).extracting(item -> item.get(POSITION)).containsExactly(0, 1);
    }

    @Test
    void shouldEditAnItemInPlaceKeepingItsIdentifier() {

        final UUID checklist = checklist();
        final List<String> ids = ids(post(checklist, two() + SAVE));

        post(checklist,
            FIRST_ID
                + ids.get(0)
                + "&row[0].text=Warm socks&row[0].quantity=4&row[1].id="
                + ids.get(1)
                + "&row[1].text=Passport&row[1].quantity=&"
                + SAVE);

        assertThat(stored(checklist)).extracting(item -> String.valueOf(item.get(ID))).containsExactlyElementsOf(ids);
        assertThat(stored(checklist)).extracting(item -> item.get(TEXT)).containsExactly("Warm socks", PASSPORT);
        assertThat(stored(checklist).getFirst().get(QUANTITY)).isEqualTo(FOUR);
    }

    @Test
    void shouldRemoveAnItemTheListNoLongerHolds() {

        final UUID checklist = checklist();
        final List<String> ids = ids(post(checklist, two() + SAVE));

        final String removed = post(checklist, rows(ids, SOCKS, PASSPORT) + ACTION + "remove:0");
        post(checklist, FIRST_ID + ids.get(1) + "&row[0].text=Passport&row[0].quantity=&" + SAVE);

        assertThat(removed).doesNotContain(VALUE_SOCKS);
        assertThat(stored(checklist)).extracting(item -> item.get(TEXT)).containsExactly(PASSPORT);
        assertThat(stored(checklist).getFirst().get(POSITION)).isEqualTo(0);
    }

    // The whole list is one transaction: a row refused for its content takes back the removal made beside it.
    @Test
    void shouldStoreNothingWhenOneRowIsRefused() {

        final UUID checklist = checklist();
        final List<String> ids = ids(post(checklist, two() + SAVE));

        submit(checklist, FIRST_ID + ids.get(0) + "&row[0].text=Socks&row[0].quantity=lots&" + SAVE).expectStatus()
            .is4xxClientError();

        assertThat(stored(checklist)).extracting(item -> item.get(TEXT)).containsExactly(SOCKS, PASSPORT);
    }

    @Test
    void shouldRefuseAnItemOfAnotherChecklistAndStoreNothing() {

        final UUID mine = checklist();
        final UUID theirs = checklist();
        final String foreign = ids(post(theirs, "row[0].id=&row[0].text=Theirs&row[0].quantity=&" + SAVE)).getFirst();

        submit(mine, FIRST_ID + foreign + "&row[0].text=Smuggled&row[0].quantity=&" + SAVE).expectStatus()
            .is4xxClientError();

        assertThat(stored(theirs)).extracting(item -> item.get(TEXT)).containsExactly("Theirs");
        assertThat(stored(mine)).isEmpty();
    }

    @Test
    void shouldRefuseAnActionItDoesNotKnow() {

        submit(checklist(), ACTION + "explode:0").expectStatus().is4xxClientError();
    }

    private static String two() {

        return "row[0].id=&row[0].text=Socks&row[0].quantity=3&row[1].id=&row[1].text=Passport&row[1].quantity=&";
    }

    private static String rows(final List<String> ids, final String first, final String second) {

        String firstId = ids.get(0);
        String secondId = ids.get(1);

        if (!SOCKS.equals(first)) {

            firstId = ids.get(1);
            secondId = ids.get(0);
        }
        return FIRST_ID
            + firstId
            + "&row[0].text="
            + first
            + "&row[0].quantity=&row[1].id="
            + secondId
            + "&row[1].text="
            + second
            + "&row[1].quantity=&";
    }

    private static String editor(final UUID checklist) {

        return UI + '/' + checklist + "/children/items";
    }

    private String post(final UUID checklist, final String form) {

        final String body
            = submit(checklist, form).expectStatus().isOk().expectBody(String.class).returnResult().getResponseBody();

        assertThat(body).as("the editor answers its partial").isNotNull();

        return body.replaceAll(WHITESPACE, " ");
    }

    private RestTestClient.ResponseSpec submit(final UUID checklist, final String form) {

        return client.post()
            .uri(editor(checklist))
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .body(form)
            .exchange();
    }

    private String html(final String path) {

        final String body = client.get()
            .uri(path)
            .accept(MediaType.TEXT_HTML)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();

        assertThat(body).as("a rendered page answers HTML").isNotNull();

        return body.replaceAll(WHITESPACE, " ");
    }

    private static List<String> ids(final String partial) {

        final List<String> ids = new ArrayList<>();
        final Matcher matcher = ROW_ID.matcher(partial);

        while (matcher.find()) {

            ids.add(matcher.group(2));
        }
        return ids;
    }

    private UUID checklist() {

        final Map<String,
            Object> created = client.post()
                .uri(CHECKLISTS_API)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("title", unique("Packing")))
                .exchange()
                .expectStatus()
                .is2xxSuccessful()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(created).as("a created checklist answers its own representation").isNotNull();

        return UUID.fromString(String.valueOf(created.get(ID)));
    }

    // The checklist's items as the REST listing reads them, which lists them by their position.
    private List<Map<String, Object>> stored(final UUID checklist) {

        final Map<String,
            Object> page = client.get()
                .uri(CHECKLISTS_API + '/' + checklist + "/checklist-items?size=100")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(page).isNotNull();
        final Object content = page.get("content");
        assertThat(content).isInstanceOf(List.class);

        final List<Map<String, Object>> items = new ArrayList<>();

        for (final Object row: (List<?>) content) {

            items.add(asObject(row));
        }
        return items;
    }

    private static String unique(final String title) {

        return title + ' ' + UUID.randomUUID().toString().substring(0, SUFFIX_LENGTH);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asObject(final Object row) {

        return (Map<String, Object>) row;
    }
}

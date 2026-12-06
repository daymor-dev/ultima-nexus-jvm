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
 * Proves the generated htmx children editor applies the access rules of the parent it edits the children of, over HTTP
 * against the running application and its real database.
 *
 * <p>
 * The editor is served under the parent's identifier, so the identifier alone must not be a key to the children: a
 * caller who may not read the journal gets the answer it gets for a journal that does not exist, on the page and on the
 * save, and a caller who may read a shared journal but not change it can see its entries and store none. Each case
 * checks, as the owner, that nothing was stored.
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
class JournalChildrenEditorAccessFT {

    /** The generated JSON collection endpoint of the journals. */
    private static final String API = "/api/journals";

    /** The generated htmx base of the journals. */
    private static final String UI = "/ui/journals";

    /** The role every caller holds. */
    private static final String USER = "USER";

    /** The role that may write a shared journal. */
    private static final String ADMIN = "ADMIN";

    /** The owner's subject. */
    private static final String ALICE = "writer-alice";

    /** Another subject holding the same role. */
    private static final String BOB = "writer-bob";

    /** The administrator's subject. */
    private static final String DANA = "admin-dana";

    /** The HTTP {@code Authorization} header name. */
    private static final String AUTHORIZATION = "Authorization";

    /** The bearer-token scheme prefix. */
    private static final String BEARER = "Bearer ";

    /** The key an answered row carries its identifier under. */
    private static final String ID = "id";

    /** The key a listed entry carries its text under. */
    private static final String TEXT = "text";

    /** The text of the entry the owner stored. */
    private static final String ARRIVED = "Arrived";

    /** The save the owner posts. */
    private static final String STORE_ARRIVED = "row[0].id=&row[0].text=" + ARRIVED + "&un-action=save";

    /** The save a caller posts to replace the list. */
    private static final String REPLACE_WITH_SMUGGLED = "row[0].id=&row[0].text=Smuggled&un-action=save";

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
    void shouldLetTheOwnerReadAndStoreTheEntriesOfTheirJournal() {

        final RestTestClient alice = clientFor(ALICE, USER);
        final UUID journal = journal(alice, "{\"title\":\"Diary\"}");

        post(alice, journal, STORE_ARRIVED).expectStatus().isOk();

        assertThat(get(alice, journal).expectStatus().isOk().expectBody(String.class).returnResult().getResponseBody())
            .contains(ARRIVED);
        assertThat(entries(alice, journal)).containsExactly(ARRIVED);
    }

    @Test
    void shouldAnswerNotFoundToSubjectReadingEntriesOfJournalTheyMayNotRead() {

        final RestTestClient alice = clientFor(ALICE, USER);
        final UUID journal = journal(alice, "{\"title\":\"Private diary\"}");
        post(alice, journal, STORE_ARRIVED).expectStatus().isOk();

        final String body = get(clientFor(BOB, USER), journal).expectStatus()
            .isNotFound()
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();

        assertThat(body).doesNotContain(ARRIVED);
    }

    @Test
    void shouldAnswerNotFoundToSubjectReplacingEntriesAndStoreNothing() {

        final RestTestClient alice = clientFor(ALICE, USER);
        final UUID journal = journal(alice, "{\"title\":\"Guarded diary\"}");
        post(alice, journal, STORE_ARRIVED).expectStatus().isOk();

        post(clientFor(BOB, USER), journal, REPLACE_WITH_SMUGGLED).expectStatus().isNotFound();

        assertThat(entries(alice, journal)).containsExactly(ARRIVED);
    }

    // Reading a shared journal is allowed to every subject, but changing it is reserved to the administrator: the
    // entries are part of the journal, so the editor refuses what the journal's own update refuses.
    @Test
    void shouldLetSubjectSeeEntriesOfSharedJournalButNotReplaceThem() {

        final RestTestClient dana = clientFor(DANA, ADMIN, USER);
        final UUID journal = journal(dana, "{\"title\":\"Curated diary\"}");
        post(dana, journal, STORE_ARRIVED).expectStatus().isOk();
        final RestTestClient bob = clientFor(BOB, USER);

        assertThat(get(bob, journal).expectStatus().isOk().expectBody(String.class).returnResult().getResponseBody())
            .contains(ARRIVED);
        post(bob, journal, REPLACE_WITH_SMUGGLED).expectStatus().is4xxClientError();

        assertThat(entries(dana, journal)).containsExactly(ARRIVED);
    }

    private RestTestClient.ResponseSpec get(final RestTestClient caller, final UUID journal) {

        return caller.get().uri(editor(journal)).accept(MediaType.TEXT_HTML).exchange();
    }

    private RestTestClient.ResponseSpec post(final RestTestClient caller, final UUID journal, final String form) {

        return caller.post()
            .uri(editor(journal))
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .body(form)
            .exchange();
    }

    private static String editor(final UUID journal) {

        return UI + '/' + journal + "/children/entries";
    }

    private static UUID journal(final RestTestClient caller, final String body) {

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

        assertThat(created).as("a created journal answers its own representation").isNotNull();

        return UUID.fromString(String.valueOf(created.get(ID)));
    }

    // The texts of the journal's entries as its owner reads them through the REST listing, in their order.
    private static List<String> entries(final RestTestClient reader, final UUID journal) {

        final Map<String,
            Object> page = reader.get()
                .uri(API + '/' + journal + "/journal-entries?size=100")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(page).isNotNull();
        final Object content = page.get("content");
        assertThat(content).isInstanceOf(List.class);

        final List<String> texts = new ArrayList<>();

        for (final Object row: (List<?>) content) {

            texts.add(String.valueOf(asObject(row).get(TEXT)));
        }
        return texts;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asObject(final Object row) {

        return (Map<String, Object>) row;
    }

    private RestTestClient clientFor(final String subject, final String... roles) {

        return client.mutate()
            .defaultHeader(AUTHORIZATION, BEARER + jwtTestFactory.mintForSubject(subject, roles))
            .build();
    }
}

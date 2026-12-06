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
 * Proves the REST endpoints a Compose app edits a journal's ordered entries through: they load and replace the entries
 * in one transaction, and they ask the journal's own read and write rules, over HTTP against the running application
 * and its real database.
 *
 * <p>
 * The endpoints are addressed by the journal's identifier, so the identifier alone must not be a key to the entries: a
 * caller who may not read the journal gets the answer it gets for a journal that does not exist, on the read and on the
 * replace; a caller who may read a shared journal but not change it sees its entries and stores none; and a list
 * naming an entry of another journal is refused before anything is written. Each case checks, as the owner, what was
 * stored.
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
class JournalChildrenEditorRestFT {

    /** The generated JSON collection endpoint of the journals. */
    private static final String API = "/api/journals";

    /** The role every caller holds. */
    private static final String USER = "USER";

    /** The role that may write a shared journal. */
    private static final String ADMIN = "ADMIN";

    /** A role the journals do not admit. */
    private static final String STRANGER = "STRANGER";

    /** The owner's subject. */
    private static final String ALICE = "rest-alice";

    /** Another subject holding the same role. */
    private static final String BOB = "rest-bob";

    /** The administrator's subject. */
    private static final String DANA = "rest-dana";

    /** The HTTP {@code Authorization} header name. */
    private static final String AUTHORIZATION = "Authorization";

    /** The bearer-token scheme prefix. */
    private static final String BEARER = "Bearer ";

    /** The key an answered row carries its identifier under. */
    private static final String ID = "id";

    /** The key an answered row carries its inputs' text under. */
    private static final String VALUES = "values";

    /** The text the first entry is reworked to. */
    private static final String LEFT_EARLY = "Left early";

    /** The text of the entry added while reworking. */
    private static final String RETURNED = "Returned";

    /** The start of a row carrying an identifier. */
    private static final String ID_PREFIX = "[{\"id\":\"";

    /** The key of the one input of an entry. */
    private static final String TEXT = "text";

    /** The key of the rows of the editor. */
    private static final String ROWS_KEY = "rows";

    /** The first entry's text. */
    private static final String ARRIVED = "Arrived";

    /** The second entry's text. */
    private static final String SETTLED = "Settled";

    /** The third entry's text. */
    private static final String LEFT = "Left";

    /** The list a caller sends to replace the entries with three new ones. */
    private static final String THREE_NEW = "[{\"values\":{\"text\":\"Arrived\"}},{\"values\":{\"text\":\"Settled\"}},"
        + "{\"values\":{\"text\":\"Left\"}}]";

    /** The list a caller sends to smuggle an entry in. */
    private static final String SMUGGLED = "[{\"values\":{\"text\":\"Smuggled\"}}]";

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
    void shouldDescribeTheEditorOfAnEmptyJournal() {

        final RestTestClient alice = clientFor(ALICE, USER);
        final UUID journal = journal(alice, "Empty diary");

        final Map<String, Object> editor = read(alice, journal);

        assertThat(editor).containsEntry("name", "entries").containsEntry("label", "Entries");
        assertThat(rows(editor)).isEmpty();
        assertThat(String.valueOf(editor.get("fields"))).contains(TEXT).contains("required=true");
    }

    @Test
    void shouldStoreTheListInOrderAndAnswerWhatWasKept() {

        final RestTestClient alice = clientFor(ALICE, USER);
        final UUID journal = journal(alice, "Ordered diary");

        final Map<String,
            Object> kept = replace(alice, journal, THREE_NEW).expectStatus()
                .isOk()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(texts(kept)).containsExactly(ARRIVED, SETTLED, LEFT);
        assertThat(rows(kept)).allSatisfy(row -> assertThat(row.get(ID)).isNotNull());
        assertThat(texts(read(alice, journal))).containsExactly(ARRIVED, SETTLED, LEFT);
    }

    @Test
    void shouldReorderEditAndRemoveInOneReplace() {

        final RestTestClient alice = clientFor(ALICE, USER);
        final UUID journal = journal(alice, "Reworked diary");
        final List<Map<String, Object>> stored = rows(replace(alice, journal, THREE_NEW).expectStatus()
            .isOk()
            .expectBody(JSON_OBJECT)
            .returnResult()
            .getResponseBody());
        final String arrived = String.valueOf(stored.get(0).get(ID));
        final String left = String.valueOf(stored.get(2).get(ID));

        final String reworked = ID_PREFIX
            + left
            + "\",\"values\":{\"text\":\""
            + LEFT_EARLY
            + "\"}},{\"id\":\""
            + arrived
            + "\",\"values\":{\"text\":\"Arrived\"}},{\"values\":{\"text\":\""
            + RETURNED
            + "\"}}]";
        final Map<String,
            Object> kept = replace(alice, journal, reworked).expectStatus()
                .isOk()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(texts(kept)).containsExactly(LEFT_EARLY, ARRIVED, RETURNED);
        assertThat(rows(kept).get(0).get(ID)).isEqualTo(left);
        assertThat(rows(kept).get(1).get(ID)).isEqualTo(arrived);
        assertThat(entries(alice, journal)).containsExactly(LEFT_EARLY, ARRIVED, RETURNED);
    }

    @Test
    void shouldRefuseRowLeftWithoutItsRequiredTextAndStoreNothing() {

        final RestTestClient alice = clientFor(ALICE, USER);
        final UUID journal = journal(alice, "Strict diary");
        replace(alice, journal, THREE_NEW).expectStatus().isOk();

        replace(alice, journal,
            "[{\"values\":{\"text\":\"Arrived\"}},{\"id\":\""
                + firstId(alice, journal)
                + "\",\"values\":{\"text\":\"\"}}]")
            .expectStatus()
            .isBadRequest();

        assertThat(entries(alice, journal)).containsExactly(ARRIVED, SETTLED, LEFT);
    }

    @Test
    void shouldRefuseRowNamingEntryOfAnotherJournalAndStoreNothing() {

        final RestTestClient alice = clientFor(ALICE, USER);
        final UUID mine = journal(alice, "Mine");
        final UUID other = journal(alice, "Other");
        replace(alice, other, "[{\"values\":{\"text\":\"Private\"}}]").expectStatus().isOk();
        replace(alice, mine, "[{\"values\":{\"text\":\"Own\"}}]").expectStatus().isOk();

        replace(alice, mine, ID_PREFIX + firstId(alice, other) + "\",\"values\":{\"text\":\"Taken\"}}]").expectStatus()
            .isBadRequest();

        assertThat(entries(alice, mine)).containsExactly("Own");
        assertThat(entries(alice, other)).containsExactly("Private");
    }

    @Test
    void shouldAnswerNotFoundToSubjectReadingTheEntriesOfJournalTheyMayNotRead() {

        final RestTestClient alice = clientFor(ALICE, USER);
        final UUID journal = journal(alice, "Private diary");
        replace(alice, journal, THREE_NEW).expectStatus().isOk();

        final String body = clientFor(BOB, USER).get()
            .uri(editor(journal))
            .exchange()
            .expectStatus()
            .isNotFound()
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();

        assertThat(body).doesNotContain(ARRIVED);
    }

    @Test
    void shouldAnswerNotFoundToSubjectReplacingTheEntriesOfJournalTheyMayNotReadAndStoreNothing() {

        final RestTestClient alice = clientFor(ALICE, USER);
        final UUID journal = journal(alice, "Guarded diary");
        replace(alice, journal, THREE_NEW).expectStatus().isOk();

        replace(clientFor(BOB, USER), journal, SMUGGLED).expectStatus().isNotFound();

        assertThat(entries(alice, journal)).containsExactly(ARRIVED, SETTLED, LEFT);
    }

    // Reading a shared journal is allowed to every subject, but changing it is reserved to the administrator: the
    // entries are part of the journal, so the endpoint refuses what the journal's own update refuses.
    @Test
    void shouldLetSubjectReadTheEntriesOfSharedJournalButNotReplaceThem() {

        final RestTestClient dana = clientFor(DANA, ADMIN, USER);
        final UUID journal = journal(dana, "Curated diary");
        replace(dana, journal, THREE_NEW).expectStatus().isOk();
        final RestTestClient bob = clientFor(BOB, USER);

        assertThat(texts(read(bob, journal))).containsExactly(ARRIVED, SETTLED, LEFT);
        replace(bob, journal, SMUGGLED).expectStatus().is4xxClientError();

        assertThat(entries(dana, journal)).containsExactly(ARRIVED, SETTLED, LEFT);
    }

    @Test
    void shouldRefuseCallerHoldingNoRoleOfTheJournalsOnTheReadAndTheReplace() {

        final RestTestClient alice = clientFor(ALICE, USER);
        final UUID journal = journal(alice, "Walled diary");
        final RestTestClient stranger = clientFor("rest-stranger", STRANGER);

        stranger.get().uri(editor(journal)).exchange().expectStatus().isForbidden();
        replace(stranger, journal, SMUGGLED).expectStatus().isForbidden();

        assertThat(entries(alice, journal)).isEmpty();
    }

    private Map<String, Object> read(final RestTestClient caller, final UUID journal) {

        return caller.get()
            .uri(editor(journal))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(JSON_OBJECT)
            .returnResult()
            .getResponseBody();
    }

    private RestTestClient.ResponseSpec replace(final RestTestClient caller, final UUID journal, final String rows) {

        return caller.put().uri(editor(journal)).contentType(MediaType.APPLICATION_JSON).body(rows).exchange();
    }

    private static String editor(final UUID journal) {

        return API + '/' + journal + "/entries-editor";
    }

    private static UUID journal(final RestTestClient caller, final String title) {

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

        assertThat(created).as("a created journal answers its own representation").isNotNull();

        return UUID.fromString(String.valueOf(created.get(ID)));
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> rows(final Map<String, Object> editor) {

        assertThat(editor).isNotNull();
        assertThat(editor.get(ROWS_KEY)).isInstanceOf(List.class);

        return (List<Map<String, Object>>) editor.get(ROWS_KEY);
    }

    @SuppressWarnings("unchecked")
    private static List<String> texts(final Map<String, Object> editor) {

        final List<String> texts = new ArrayList<>();

        for (final Map<String, Object> row: rows(editor)) {

            texts.add(String.valueOf(((Map<String, Object>) row.get(VALUES)).get(TEXT)));
        }
        return texts;
    }

    private String firstId(final RestTestClient caller, final UUID journal) {

        return String.valueOf(rows(read(caller, journal)).get(0).get(ID));
    }

    // The texts of the journal's entries as the REST listing reads them, ordered by the position the editor stored.
    private static List<String> entries(final RestTestClient reader, final UUID journal) {

        final Map<String,
            Object> page = reader.get()
                .uri(API + '/' + journal + "/journal-entries?size=100&sort=position,asc")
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

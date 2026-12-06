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

package dev.daymor.ultimanexus.jvm.example.spring.crud.ownedby;

import java.util.ArrayList;
import java.util.List;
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
 * Proves that the named projection {@code NoteSummary} of an owned entity reads only the caller's rows.
 *
 * <p>
 * The projection queries the table directly instead of going through the service and the persistence adapter that
 * narrow every other read, so it is the read an owner predicate is most easily missing from. Two callers holding the
 * same role differ only in subject, each writes rows of their own, and each assertion pairs what the caller must see
 * with what they must not, so a projection that returned nothing, or everything, fails. The page, its total, the
 * cursor pages and the lookup by id are each proven, because each is a separate query.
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
class NoteNamedProjectionOwnershipFT {

    /** The generated collection endpoint for the owned entity. */
    private static final String NOTES = "/api/notes";

    /** The named projection's collection endpoint. */
    private static final String SUMMARIES = NOTES + "/summaries";

    /** The named projection's lookup-by-id segment. */
    private static final String SUMMARY_SEGMENT = "/summary";

    /** The stem of the first caller's subject. */
    private static final String ALICE = "named-alice";

    /** The stem of the second caller's subject. */
    private static final String BOB = "named-bob";

    /** The stem of the text the first caller writes. */
    private static final String ALICE_NOTE = "alice-note";

    /** The stem of the text the second caller writes. */
    private static final String BOB_NOTE = "bob-note";

    /** The role both callers hold, so only ownership can separate them. */
    private static final String USER = "USER";

    /** The HTTP {@code Authorization} header name. */
    private static final String AUTHORIZATION = "Authorization";

    /** The bearer-token scheme prefix. */
    private static final String BEARER = "Bearer ";

    /** The key of the rows a page carries. */
    private static final String CONTENT = "content";

    /** The key of the text a row carries. */
    private static final String TEXT = "text";

    /** The key of the cursors a cursor page carries. */
    private static final String CURSORS = "cursors";

    /** The key of the opaque token a cursor carries. */
    private static final String TOKEN = "token";

    /** The rows each caller writes for the cursor walk, more than a page holds. */
    private static final int ROWS_PER_CALLER = 3;

    /** The rows each cursor page holds. */
    private static final int CURSOR_PAGE_SIZE = 2;

    /** The most cursor pages the walk reads, so a cursor that never ends fails instead of hanging. */
    private static final int MAX_CURSOR_PAGES = 6;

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
    void shouldListOnlyTheCallersOwnRowsAsPage() {

        final String alice = OwnershipFtHttp.unique(ALICE);
        final String bob = OwnershipFtHttp.unique(BOB);
        final String aliceText = OwnershipFtHttp.unique(ALICE_NOTE);
        final String bobText = OwnershipFtHttp.unique(BOB_NOTE);
        createAs(clientFor(alice), aliceText);
        createAs(clientFor(bob), bobText);

        final List<String> seenByAlice = OwnershipFtHttp.textsOf(clientFor(alice).get().uri(SUMMARIES));
        final List<String> seenByBob = OwnershipFtHttp.textsOf(clientFor(bob).get().uri(SUMMARIES));

        assertThat(seenByAlice).contains(aliceText).doesNotContain(bobText);
        assertThat(seenByBob).contains(bobText).doesNotContain(aliceText);
    }

    // The total is a query of its own: a total counting every owner's rows would leak how many rows others hold.
    @Test
    void shouldCountOnlyTheCallersOwnRows() {

        final RestTestClient alice = clientFor(OwnershipFtHttp.unique(ALICE));
        final RestTestClient bob = clientFor(OwnershipFtHttp.unique(BOB));
        createAs(alice, OwnershipFtHttp.unique(ALICE_NOTE));
        createAs(alice, OwnershipFtHttp.unique(ALICE_NOTE));
        createAs(bob, OwnershipFtHttp.unique(BOB_NOTE));

        alice.get()
            .uri(SUMMARIES + "?total=true")
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.totalElementsOrNull")
            .isEqualTo(2);
    }

    @Test
    void shouldWalkOnlyTheCallersOwnRowsWhenScrollingByCursor() {

        final RestTestClient alice = clientFor(OwnershipFtHttp.unique(ALICE));
        final RestTestClient bob = clientFor(OwnershipFtHttp.unique(BOB));
        final List<String> aliceTexts = new ArrayList<>();
        final List<String> bobTexts = new ArrayList<>();

        for (int row = 0; row < ROWS_PER_CALLER; row++) {

            aliceTexts.add(OwnershipFtHttp.unique(ALICE_NOTE));
            createAs(alice, aliceTexts.get(row));
            bobTexts.add(OwnershipFtHttp.unique(BOB_NOTE));
            createAs(bob, bobTexts.get(row));
        }
        final List<String> walkedByAlice = walkByCursor(alice);

        assertThat(walkedByAlice).containsExactlyInAnyOrderElementsOf(aliceTexts);
    }

    @Test
    void shouldReadTheCallersOwnRowById() {

        final String alice = OwnershipFtHttp.unique(ALICE);
        final String text = OwnershipFtHttp.unique(ALICE_NOTE);
        final String id = createAs(clientFor(alice), text);

        clientFor(alice).get()
            .uri(NOTES + "/" + id + SUMMARY_SEGMENT)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.text")
            .isEqualTo(text);
    }

    // A refused row must read exactly as an absent one does, or the answer would confirm that the id exists.
    @Test
    void shouldAnswerNotFoundWhenReadingAnotherCallersRowById() {

        final String id = createAs(clientFor(OwnershipFtHttp.unique(ALICE)), OwnershipFtHttp.unique("note"));
        final String absent = "00000000-0000-0000-0000-000000000000";
        final RestTestClient bob = clientFor(OwnershipFtHttp.unique(BOB));

        bob.get().uri(NOTES + "/" + id + SUMMARY_SEGMENT).exchange().expectStatus().isNotFound();
        bob.get().uri(NOTES + "/" + absent + SUMMARY_SEGMENT).exchange().expectStatus().isNotFound();
    }

    @SuppressWarnings("unchecked")
    private static List<String> walkByCursor(final RestTestClient caller) {

        final List<String> texts = new ArrayList<>();
        String after = "";

        for (int page = 0; page < MAX_CURSOR_PAGES; page++) {

            final Map<String,
                Object> body = caller.get()
                    .uri(SUMMARIES + "?cursor=true&size=" + CURSOR_PAGE_SIZE + "&sort=text,asc" + after)
                    .exchange()
                    .expectStatus()
                    .isOk()
                    .expectBody(JSON_OBJECT)
                    .returnResult()
                    .getResponseBody();

            assertThat(body).as("a cursor page answers its own representation").isNotNull();
            final List<Map<String, Object>> rows = (List<Map<String, Object>>) body.get(CONTENT);
            rows.forEach(row -> texts.add(String.valueOf(row.get(TEXT))));

            if (rows.size() < CURSOR_PAGE_SIZE) {

                return texts;
            }
            final List<Map<String, Object>> cursors = (List<Map<String, Object>>) body.get(CURSORS);
            after = "&after=" + cursors.get(cursors.size() - 1).get(TOKEN);
        }
        throw new AssertionError("the cursor walk did not end within " + MAX_CURSOR_PAGES + " pages");
    }

    private static String createAs(final RestTestClient caller, final String text) {

        final Map<String,
            Object> created = caller.post()
                .uri(NOTES)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"text\":\"" + text + "\"}")
                .exchange()
                .expectStatus()
                .is2xxSuccessful()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(created).as("a created row answers its own representation").isNotNull();

        return String.valueOf(created.get("id"));
    }

    private RestTestClient clientFor(final String subject) {

        return client.mutate()
            .defaultHeader(AUTHORIZATION, BEARER + jwtTestFactory.mintForSubject(subject, USER))
            .build();
    }
}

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
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The two-subject ownership contract every relational store must honour,
 * written once and run against each store's generated endpoint.
 *
 * <p>
 * The generated suite authenticates as one subject, so it cannot tell a
 * narrowed store from one that serves every row to everybody. Here two callers
 * hold the same role and differ only in subject, which is the one arrangement
 * that can. Every case asserts both halves in the same test — the other caller
 * is refused <em>and</em> the owner still reaches the row — because a refusal
 * alone is also what a store that denies everybody would answer.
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
abstract class AbstractStoreOwnership {

    /** The text {@code Taken over}, which several cases share. */
    private static final String TAKEN_OVER = "Taken over";

    /** The role both callers hold, so only ownership can separate them. */
    private static final String USER = "USER";

    /** The first caller's subject. */
    private static final String ALICE = "owner-alice";

    /** The second caller's subject. */
    private static final String BOB = "owner-bob";

    /** The title suffix of the first caller's listed row. */
    private static final String ALICES = "-alice";

    /** The title suffix of the second caller's listed row. */
    private static final String BOBS = "-bob";

    /** The HTTP {@code Authorization} header name. */
    private static final String AUTHORIZATION = "Authorization";

    /** The bearer-token scheme prefix. */
    private static final String BEARER = "Bearer ";

    /** The JSON path of a fetched row's title. */
    private static final String TITLE_PATH = "$.title";

    /** The JSON path of a stored row's owner. */
    private static final String OWNER_PATH = "$.owner";

    /** The identifier property of a created row. */
    private static final String ID = "id";

    /**
     * The policy a read of the entity answers: {@code @Cached} keeps the default {@code 10m} TTL, scoped
     * {@code private} because the rows differ by caller.
     */
    private static final String PRIVATE_POLICY = "max-age=600, private";

    /** How many characters of a random UUID make a title unique to one test run. */
    private static final int UNIQUE_LENGTH = 8;

    /** Types a JSON object body. */
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT
        = new ParameterizedTypeReference<>() {

        };

    /** Types a JSON array of strings. */
    private static final ParameterizedTypeReference<List<String>> STRINGS = new ParameterizedTypeReference<>() {

    };

    /** Drives the running application over HTTP. */
    @Autowired
    private RestTestClient client;

    /** Mints a bearer token for any subject and roles. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /**
     * Returns the generated collection endpoint of the entity under test.
     *
     * @return the collection path, such as {@code /api/bookmarks}.
     */
    abstract String collection();

    @Test
    void shouldServeTheOwnerTheirRowAndAnswerNotFoundToAnotherSubject() {

        final String title = unique("Mine");
        final String alices = createAs(ALICE, titled(title));

        clientFor(ALICE).get()
            .uri(row(alices))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(TITLE_PATH)
            .isEqualTo(title);
        clientFor(BOB).get().uri(row(alices)).exchange().expectStatus().isNotFound();
    }

    // The entity is @Cached with the service tier on: the owner's reads warm the payload cache, and the other subject
    // asking for the same id must still be answered by the owner scope (404), never by the warm entry. Every reply is
    // marked for a private cache, never a shared one.
    @Test
    void shouldKeepWarmReadsToTheirOwnerAndOutOfSharedCaches() {

        final String title = unique("Warm");
        final String alices = createAs(ALICE, titled(title));

        for (int read = 0; read < 2; read++) {

            clientFor(ALICE).get()
                .uri(row(alices))
                .exchange()
                .expectStatus()
                .isOk()
                .expectHeader()
                .valueEquals(HttpHeaders.CACHE_CONTROL, PRIVATE_POLICY)
                .expectBody()
                .jsonPath(TITLE_PATH)
                .isEqualTo(title);
        }

        clientFor(BOB).get().uri(row(alices)).exchange().expectStatus().isNotFound();
        assertThat(titlesListedFor(BOB, title)).doesNotContain(title);
    }

    @Test
    void shouldListOnlyTheCallersOwnRows() {

        final String prefix = unique("List");
        createAs(ALICE, titled(prefix + ALICES));
        createAs(BOB, titled(prefix + BOBS));

        assertThat(titlesListedFor(ALICE, prefix)).contains(prefix + ALICES).doesNotContain(prefix + BOBS);
        assertThat(titlesListedFor(BOB, prefix)).contains(prefix + BOBS).doesNotContain(prefix + ALICES);
    }

    @Test
    void shouldRefuseReplacingAnotherSubjectsRowWhileItsOwnerMay() {

        final String title = unique("Kept");
        final String alices = createAs(ALICE, titled(title));

        clientFor(BOB).put()
            .uri(row(alices))
            .contentType(MediaType.APPLICATION_JSON)
            .body(replacing(alices, TAKEN_OVER))
            .exchange()
            .expectStatus()
            .isNotFound();
        clientFor(ALICE).get().uri(row(alices)).exchange().expectBody().jsonPath(TITLE_PATH).isEqualTo(title);

        final String renamed = unique("Renamed");
        clientFor(ALICE).put()
            .uri(row(alices))
            .contentType(MediaType.APPLICATION_JSON)
            .body(replacing(alices, renamed))
            .exchange()
            .expectStatus()
            .is2xxSuccessful();
        clientFor(ALICE).get().uri(row(alices)).exchange().expectBody().jsonPath(TITLE_PATH).isEqualTo(renamed);
    }

    // A narrowed delete removes nothing out of scope, and must say so: answering success for a row left in
    // place is what the existence gate prevents.
    @Test
    void shouldRefuseDeletingAnotherSubjectsRowWhileItsOwnerMay() {

        final String alices = createAs(ALICE, titled(unique("Doomed")));

        clientFor(BOB).delete().uri(row(alices)).exchange().expectStatus().isNotFound();
        clientFor(ALICE).get().uri(row(alices)).exchange().expectStatus().isOk();

        clientFor(ALICE).delete().uri(row(alices)).exchange().expectStatus().is2xxSuccessful();
        clientFor(ALICE).get().uri(row(alices)).exchange().expectStatus().isNotFound();
    }

    @Test
    void shouldRefuseCreatingRowForAnotherSubjectWhileAcceptingTheCallersOwn() {

        clientFor(ALICE).post()
            .uri(collection())
            .contentType(MediaType.APPLICATION_JSON)
            .body(owned("Planted", BOB))
            .exchange()
            .expectStatus()
            .isForbidden();

        clientFor(ALICE).post()
            .uri(collection())
            .contentType(MediaType.APPLICATION_JSON)
            .body(owned("Named mine", ALICE))
            .exchange()
            .expectStatus()
            .is2xxSuccessful()
            .expectBody()
            .jsonPath(OWNER_PATH)
            .isEqualTo(ALICE);
    }

    // A body naming the id of somebody else's row is an attempt to overwrite it through create. The create
    // endpoint refuses any client-chosen id before ownership is consulted, so the row stays its owner's.
    @Test
    void shouldLeaveAnotherSubjectsRowUntouchedByCreateNamingItsId() {

        final String title = unique("Original");
        final String alices = createAs(ALICE, titled(title));

        clientFor(BOB).post()
            .uri(collection())
            .contentType(MediaType.APPLICATION_JSON)
            .body(replacing(alices, "Hijacked"))
            .exchange()
            .expectStatus()
            .isBadRequest();

        clientFor(ALICE).get()
            .uri(row(alices))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(TITLE_PATH)
            .isEqualTo(title)
            .jsonPath(OWNER_PATH)
            .isEqualTo(ALICE);
    }

    // Publishing is read access only: the row is listed and fetched like any other the caller may read, and
    // every write still addresses the owner's rows, so the other caller meets the same 404 an absent id gives.
    @Test
    void shouldShowPublishedRowToAnotherSubjectWithoutLettingThemChangeIt() {

        final String title = unique("Shown");
        final String alices = createAs(ALICE, published(title, true));

        clientFor(BOB).get()
            .uri(row(alices))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(TITLE_PATH)
            .isEqualTo(title)
            .jsonPath(OWNER_PATH)
            .isEqualTo(ALICE);
        assertThat(titlesListedFor(BOB, title)).contains(title);

        clientFor(BOB).put()
            .uri(row(alices))
            .contentType(MediaType.APPLICATION_JSON)
            .body(replacing(alices, TAKEN_OVER))
            .exchange()
            .expectStatus()
            .isNotFound();
        clientFor(BOB).delete().uri(row(alices)).exchange().expectStatus().isNotFound();
        clientFor(ALICE).get().uri(row(alices)).exchange().expectBody().jsonPath(TITLE_PATH).isEqualTo(title);
    }

    @Test
    void shouldHideTheRowAgainWhenItsOwnerWithdrawsIt() {

        final String title = unique("Withdrawn");
        final String alices = createAs(ALICE, published(title, true));
        clientFor(BOB).get().uri(row(alices)).exchange().expectStatus().isOk();

        clientFor(ALICE).put()
            .uri(row(alices))
            .contentType(MediaType.APPLICATION_JSON)
            .body("{\"id\":\"%s\",\"title\":\"%s\",\"published\":false}".formatted(alices, title))
            .exchange()
            .expectStatus()
            .is2xxSuccessful();

        clientFor(BOB).get().uri(row(alices)).exchange().expectStatus().isNotFound();
        assertThat(titlesListedFor(BOB, title)).doesNotContain(title);
        clientFor(ALICE).get().uri(row(alices)).exchange().expectStatus().isOk();
    }

    @Test
    void shouldKeepRowPrivateUnlessItsOwnerPublishedIt() {

        final String title = unique("Private");
        final String alices = createAs(ALICE, published(title, false));

        clientFor(BOB).get().uri(row(alices)).exchange().expectStatus().isNotFound();
        assertThat(titlesListedFor(BOB, title)).doesNotContain(title);
        assertThat(titlesListedFor(ALICE, title)).contains(title);
    }

    private List<String> titlesListedFor(final String subject, final String prefix) {

        final List<String> titles = new ArrayList<>();

        clientFor(subject).get()
            .uri(collection() + "?titleStartsWith=" + prefix)
            .exchange()
            .expectStatus()
            .isOk()
            .expectHeader()
            .valueEquals(HttpHeaders.CACHE_CONTROL, PRIVATE_POLICY)
            .expectBody()
            .jsonPath("$.content[*].title")
            .value(STRINGS, titles::addAll);
        return titles;
    }

    private String createAs(final String subject, final String body) {

        final Map<String,
            Object> created = clientFor(subject).post()
                .uri(collection())
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .exchange()
                .expectStatus()
                .is2xxSuccessful()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(created).as("a created row answers its own representation").isNotNull();

        return String.valueOf(created.get(ID));
    }

    private String row(final String id) {

        return collection() + '/' + id;
    }

    private RestTestClient clientFor(final String subject) {

        return client.mutate()
            .defaultHeader(AUTHORIZATION, BEARER + jwtTestFactory.mintForSubject(subject, USER))
            .build();
    }

    private static String titled(final String title) {

        return "{\"title\":\"%s\"}".formatted(title);
    }

    private static String published(final String title, final boolean published) {

        return "{\"title\":\"%s\",\"published\":%s}".formatted(title, published);
    }

    private static String owned(final String title, final String owner) {

        return "{\"title\":\"%s\",\"owner\":\"%s\"}".formatted(title, owner);
    }

    // A replacement names the row it replaces in its body as well as its path: the update port refuses a
    // body whose id is missing or differs, before ownership is consulted.
    private static String replacing(final String id, final String title) {

        return "{\"id\":\"%s\",\"title\":\"%s\"}".formatted(id, title);
    }

    private static String unique(final String stem) {

        return stem + UUID.randomUUID().toString().substring(0, UNIQUE_LENGTH);
    }
}

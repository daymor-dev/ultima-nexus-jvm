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
 * The two-subject contract of an entity owned through its parent, written once
 * and run against each store's generated endpoints.
 *
 * <p>
 * A child has no owner of its own, so a caller who knows a parent's identifier
 * could list, add to and delete its children unless the parent's ownership
 * decides. Every case asserts both halves in the same test — the other caller is
 * refused <em>and</em> the owner still reaches the row — because a refusal alone
 * is also what a store that denies everybody would answer.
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
abstract class AbstractThroughOwnership {

    /** The first caller's subject. */
    static final String ALICE = "through-alice";

    /** The second caller's subject. */
    static final String BOB = "through-bob";

    /** The JSON path of a fetched child's text. */
    static final String TEXT_PATH = "$.text";

    /** The text {@code {\"text\":\"Taken over\"}}, which several cases share. */
    private static final String TEXT_TAKEN_OVER = "{\"text\":\"Taken over\"}";

    /** The text {@code -bob}, which several cases share. */
    private static final String SUFFIX_BOB = "-bob";

    /** The text {@code -alice}, which several cases share. */
    private static final String SUFFIX_ALICE = "-alice";

    /** The role both callers hold, so only ownership can separate them. */
    private static final String USER = "USER";

    /** The HTTP {@code Authorization} header name. */
    private static final String AUTHORIZATION = "Authorization";

    /** The bearer-token scheme prefix. */
    private static final String BEARER = "Bearer ";

    /** The query parameter filtering rows by the start of their text. */
    private static final String TEXT_FILTER = "?textStartsWith=";

    /** The path of the count endpoint under a collection. */
    private static final String COUNT_PATH = "/count";

    /** The identifier property of a created row. */
    private static final String ID = "id";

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

    /**
     * Returns the parent's collection endpoint.
     *
     * @return the collection path, such as {@code /api/reminders}.
     */
    abstract String parents();

    /**
     * Returns the child's collection endpoint.
     *
     * @return the collection path, such as {@code /api/reminder-steps}.
     */
    abstract String children();

    /**
     * Returns the JSON body creating a parent the owner may publish.
     *
     * @param  title     the parent's title.
     * @param  published whether the owner shows it to other subjects.
     * @return           the request body.
     */
    abstract String parentBody(String title, boolean published);

    /**
     * Creates a child under a parent and returns its identifier.
     *
     * @param  subject  the subject creating it.
     * @param  text     the child's text.
     * @param  parentId the parent it belongs to.
     * @return          the child's identifier.
     */
    abstract String createChildAs(String subject, String text, String parentId);

    @Test
    void shouldServeTheChildToItsParentsOwnerAndAnswerNotFoundToAnotherSubject() {

        final String parent = createParentAs(ALICE, false);
        final String text = OwnershipFtHttp.unique("Mine");
        final String child = createChildAs(ALICE, text, parent);

        clientFor(ALICE).get()
            .uri(row(child))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(TEXT_PATH)
            .isEqualTo(text);
        clientFor(BOB).get().uri(row(child)).exchange().expectStatus().isNotFound();
    }

    @Test
    void shouldListOnlyTheChildrenOfParentsTheCallerMayRead() {

        final String prefix = OwnershipFtHttp.unique("List");
        createChildAs(ALICE, prefix + SUFFIX_ALICE, createParentAs(ALICE, false));
        createChildAs(BOB, prefix + SUFFIX_BOB, createParentAs(BOB, false));

        assertThat(textsListedFor(ALICE, prefix)).contains(prefix + SUFFIX_ALICE).doesNotContain(prefix + SUFFIX_BOB);
        assertThat(textsListedFor(BOB, prefix)).contains(prefix + SUFFIX_BOB).doesNotContain(prefix + SUFFIX_ALICE);
    }

    @Test
    void shouldCountOnlyTheChildrenOfParentsTheCallerMayRead() {

        final String prefix = OwnershipFtHttp.unique("Count");
        createChildAs(ALICE, prefix + SUFFIX_ALICE, createParentAs(ALICE, false));

        assertThat(countFor(ALICE, prefix)).isEqualTo(1);
        assertThat(countFor(BOB, prefix)).isZero();
    }

    @Test
    void shouldNotLetAnUnfilteredCountDiscloseTheChildrenOfAnotherSubject() {

        final long before = OwnershipFtHttp.countOf(clientFor(BOB).get().uri(children() + COUNT_PATH));
        createChildAs(ALICE, OwnershipFtHttp.unique("Hidden"), createParentAs(ALICE, false));

        assertThat(OwnershipFtHttp.countOf(clientFor(BOB).get().uri(children() + COUNT_PATH))).isEqualTo(before);
    }

    @Test
    void shouldRefusePatchingAnotherSubjectsChildWhileItsOwnerMay() {

        final String parent = createParentAs(ALICE, false);
        final String text = OwnershipFtHttp.unique("Patched");
        final String child = createChildAs(ALICE, text, parent);

        clientFor(BOB).patch()
            .uri(row(child))
            .contentType(MediaType.APPLICATION_JSON)
            .body(TEXT_TAKEN_OVER)
            .exchange()
            .expectStatus()
            .isNotFound();
        clientFor(ALICE).get().uri(row(child)).exchange().expectBody().jsonPath(TEXT_PATH).isEqualTo(text);

        clientFor(ALICE).patch()
            .uri(row(child))
            .contentType(MediaType.APPLICATION_JSON)
            .body("{\"text\":\"Patched by owner\"}")
            .exchange()
            .expectStatus()
            .is2xxSuccessful();
        clientFor(ALICE).get()
            .uri(row(child))
            .exchange()
            .expectBody()
            .jsonPath(TEXT_PATH)
            .isEqualTo("Patched by owner");
    }

    @Test
    void shouldRefuseDeletingAnotherSubjectsChildWhileItsOwnerMay() {

        final String child = createChildAs(ALICE, OwnershipFtHttp.unique("Doomed"), createParentAs(ALICE, false));

        clientFor(BOB).delete().uri(row(child)).exchange().expectStatus().isNotFound();
        clientFor(ALICE).get().uri(row(child)).exchange().expectStatus().isOk();

        clientFor(ALICE).delete().uri(row(child)).exchange().expectStatus().is2xxSuccessful();
        clientFor(ALICE).get().uri(row(child)).exchange().expectStatus().isNotFound();
    }

    @Test
    void shouldShowChildOfPublishedParentWithoutLettingAnotherSubjectChangeIt() {

        final String parent = createParentAs(ALICE, true);
        final String text = OwnershipFtHttp.unique("Shown");
        final String child = createChildAs(ALICE, text, parent);

        clientFor(BOB).get()
            .uri(row(child))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(TEXT_PATH)
            .isEqualTo(text);
        assertThat(textsListedFor(BOB, text)).contains(text);

        clientFor(BOB).patch()
            .uri(row(child))
            .contentType(MediaType.APPLICATION_JSON)
            .body(TEXT_TAKEN_OVER)
            .exchange()
            .expectStatus()
            .isNotFound();
        clientFor(BOB).delete().uri(row(child)).exchange().expectStatus().isNotFound();
        clientFor(ALICE).get().uri(row(child)).exchange().expectBody().jsonPath(TEXT_PATH).isEqualTo(text);
    }

    @Test
    void shouldHideTheChildAgainWhenItsParentIsWithdrawn() {

        final String parent = createParentAs(ALICE, true);
        final String text = OwnershipFtHttp.unique("Withdrawn");
        final String child = createChildAs(ALICE, text, parent);
        clientFor(BOB).get().uri(row(child)).exchange().expectStatus().isOk();

        clientFor(ALICE).put()
            .uri(parents() + '/' + parent)
            .contentType(MediaType.APPLICATION_JSON)
            .body(parentReplacing(parent, false))
            .exchange()
            .expectStatus()
            .is2xxSuccessful();

        clientFor(BOB).get().uri(row(child)).exchange().expectStatus().isNotFound();
        assertThat(textsListedFor(BOB, text)).doesNotContain(text);
        clientFor(ALICE).get().uri(row(child)).exchange().expectStatus().isOk();
    }

    @Test
    void shouldKeepTheChildOfParentPrivateUnlessItsOwnerPublishedIt() {

        final String text = OwnershipFtHttp.unique("Private");
        final String child = createChildAs(ALICE, text, createParentAs(ALICE, false));

        clientFor(BOB).get().uri(row(child)).exchange().expectStatus().isNotFound();
        assertThat(textsListedFor(BOB, text)).doesNotContain(text);
        assertThat(textsListedFor(ALICE, text)).contains(text);
    }

    List<String> textsListedFor(final String subject, final String prefix) {

        return OwnershipFtHttp.textsOf(clientFor(subject).get().uri(children() + TEXT_FILTER + prefix));
    }

    private long countFor(final String subject, final String prefix) {

        return OwnershipFtHttp.countOf(clientFor(subject).get().uri(children() + COUNT_PATH + TEXT_FILTER + prefix));
    }

    String createParentAs(final String subject, final boolean published) {

        return create(subject, parents(), parentBody(OwnershipFtHttp.unique("Parent"), published));
    }

    String create(final String subject, final String collection, final String body) {

        final Map<String,
            Object> created = clientFor(subject).post()
                .uri(collection)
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

    String row(final String id) {

        return children() + '/' + id;
    }

    RestTestClient clientFor(final String subject) {

        return client.mutate()
            .defaultHeader(AUTHORIZATION, BEARER + jwtTestFactory.mintForSubject(subject, USER))
            .build();
    }

    private String parentReplacing(final String id, final boolean published) {

        return parentBody("Parent withdrawn", published).replaceFirst("\\{", "{\"id\":\"" + id + "\",");
    }
}

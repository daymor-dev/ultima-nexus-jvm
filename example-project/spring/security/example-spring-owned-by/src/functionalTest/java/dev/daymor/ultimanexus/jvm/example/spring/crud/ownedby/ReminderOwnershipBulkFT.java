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

import java.util.Map;
import java.util.StringJoiner;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves that {@code @OwnedBy} narrows every row of a {@code @Bulk} write, not
 * only the single-row writes.
 *
 * <p>
 * A bulk request addresses many rows at once, and under the default per-item
 * transaction strategy each row commits on its own. Narrowing each item as it is
 * written would therefore still let a request naming one foreign row apply to all
 * the others. Every case below is a refusal that leaves both subjects' rows as they
 * were, or an attribution — never merely "the other caller sees nothing", which
 * passes when nothing is visible to anybody.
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
class ReminderOwnershipBulkFT {

    /** The generated collection endpoint for the owned entity. */
    private static final String REMINDERS = "/api/reminders";

    /** The body-driven bulk endpoint. */
    private static final String BULK = REMINDERS + "/bulk";

    /** The role both listeners hold, so only ownership can separate them. */
    private static final String USER = "USER";

    /** The role permitted to write a row no subject owns. */
    private static final String ADMIN = "ADMIN";

    /** The first subject. */
    private static final String ALICE = "reminder-alice";

    /** The second subject, whose rows Alice must never reach. */
    private static final String BOB = "reminder-bob";

    /** The administrator's subject. */
    private static final String ADMINISTRATOR = "reminder-admin";

    /** The HTTP {@code Authorization} header name. */
    private static final String AUTHORIZATION = "Authorization";

    /** The bearer-token scheme prefix. */
    private static final String BEARER = "Bearer ";

    /** The title every row starts with before a refused write. */
    private static final String ORIGINAL = "Original";

    /** The identifier property. */
    private static final String ID = "id";

    /** How many characters of a random UUID make a filter prefix unique to one test run. */
    private static final int PREFIX_SUFFIX_LENGTH = 8;

    /** The title property. */
    private static final String TITLE = "title";

    /** The JSON path of a fetched row's title. */
    private static final String TITLE_PATH = "$.title";

    /** The JSON path of the first bulk item's stored owner. */
    private static final String FIRST_OWNER_PATH = "$.outcomes[0].item.owner";

    /** Opens a bulk envelope. */
    private static final String ITEMS_OPEN = "{\"items\":[";

    /** Closes a bulk envelope. */
    private static final String ITEMS_CLOSE = "]}";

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

    // An omitted owner means "mine" for a caller who may not write shared rows, item by item exactly as for
    // a single create.
    @Test
    void shouldOwnEveryRowOfTheCallersBulkCreate() {

        clientFor(ALICE, USER).post()
            .uri(BULK)
            .contentType(MediaType.APPLICATION_JSON)
            .body(ITEMS_OPEN + titled("Water plants") + ',' + titled("Call the plumber") + ITEMS_CLOSE)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(FIRST_OWNER_PATH)
            .isEqualTo(ALICE)
            .jsonPath("$.outcomes[1].item.owner")
            .isEqualTo(ALICE);
    }

    // Filing a row under another subject is refused for the whole request, as a single create refuses it.
    @Test
    void shouldRefuseBulkCreateNamingAnotherOwner() {

        clientFor(ALICE, USER).post()
            .uri(BULK)
            .contentType(MediaType.APPLICATION_JSON)
            .body(ITEMS_OPEN + titled("Mine") + ',' + object(TITLE, "Planted", "owner", BOB) + ITEMS_CLOSE)
            .exchange()
            .expectStatus()
            .isForbidden();
    }

    // One foreign row in the request must stop the caller's own row from changing too: the refusal is decided
    // for every item before the first write.
    @Test
    void shouldApplyNothingWhenBulkUpdateIncludesAnotherSubjectsRow() {

        final String alices = createAs(clientFor(ALICE, USER), titled(ORIGINAL));
        final String bobs = createAs(clientFor(BOB, USER), titled(ORIGINAL));

        clientFor(ALICE, USER).put()
            .uri(BULK)
            .contentType(MediaType.APPLICATION_JSON)
            .body(ITEMS_OPEN + replacement(alices, "Changed") + ',' + replacement(bobs, "Hijacked") + ITEMS_CLOSE)
            .exchange()
            .expectStatus()
            .isNotFound();

        assertTitle(clientFor(ALICE, USER), alices, ORIGINAL);
        assertTitle(clientFor(BOB, USER), bobs, ORIGINAL);
    }

    @Test
    void shouldApplyNothingWhenBulkDeleteIncludesAnotherSubjectsRow() {

        final String alices = createAs(clientFor(ALICE, USER), titled("Keep mine"));
        final String bobs = createAs(clientFor(BOB, USER), titled("Keep Bob's"));

        clientFor(ALICE, USER).method(HttpMethod.DELETE)
            .uri(BULK)
            .contentType(MediaType.APPLICATION_JSON)
            .body(ITEMS_OPEN + '"' + alices + "\",\"" + bobs + '"' + ITEMS_CLOSE)
            .exchange()
            .expectStatus()
            .isNotFound();

        clientFor(ALICE, USER).get().uri(REMINDERS + '/' + alices).exchange().expectStatus().isOk();
        clientFor(BOB, USER).get().uri(REMINDERS + '/' + bobs).exchange().expectStatus().isOk();
    }

    // Reading a shared row and changing it are different permissions, in bulk as for one row.
    @Test
    void shouldLetOnlySharedRoleHolderBulkUpdateSharedRow() {

        final String shared = createAs(clientFor(ADMINISTRATOR, ADMIN, USER), titled(ORIGINAL));

        clientFor(ALICE, USER).put()
            .uri(BULK)
            .contentType(MediaType.APPLICATION_JSON)
            .body(ITEMS_OPEN + replacement(shared, "Rewritten by a reader") + ITEMS_CLOSE)
            .exchange()
            .expectStatus()
            .isNotFound();
        assertTitle(clientFor(ALICE, USER), shared, ORIGINAL);

        clientFor(ADMINISTRATOR, ADMIN, USER).put()
            .uri(BULK)
            .contentType(MediaType.APPLICATION_JSON)
            .body(ITEMS_OPEN + replacement(shared, "Curated") + ITEMS_CLOSE)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(FIRST_OWNER_PATH)
            .doesNotExist();
    }

    // A filter matches rows by their content, never by whose they are: Bob's row matching the same filter must
    // stay out of reach.
    @Test
    void shouldReachOnlyTheCallersRowsWithFilteredDelete() {

        final String prefix = "Sweep" + UUID.randomUUID().toString().substring(0, PREFIX_SUFFIX_LENGTH);
        createAs(clientFor(ALICE, USER), titled(prefix + "-alice"));
        final String bobs = createAs(clientFor(BOB, USER), titled(prefix + "-bob"));

        clientFor(ALICE, USER).delete()
            .uri(REMINDERS + "?titleStartsWith=" + prefix)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.affectedRows")
            .isEqualTo(1);

        clientFor(BOB, USER).get().uri(REMINDERS + '/' + bobs).exchange().expectStatus().isOk();
    }

    private static String titled(final String title) {

        return object(TITLE, title);
    }

    private static String replacement(final String id, final String title) {

        return object(ID, id, TITLE, title);
    }

    // Renders alternating names and values as one flat JSON object of strings.
    private static String object(final String... namesAndValues) {

        final StringJoiner members = new StringJoiner(",", "{", "}");

        for (int index = 0; index < namesAndValues.length; index += 2) {

            members.add('"' + namesAndValues[index] + "\":\"" + namesAndValues[index + 1] + '"');
        }
        return members.toString();
    }

    private static void assertTitle(final RestTestClient caller, final String id, final String title) {

        caller.get()
            .uri(REMINDERS + '/' + id)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(TITLE_PATH)
            .isEqualTo(title);
    }

    private static String createAs(final RestTestClient caller, final String body) {

        final Map<String,
            Object> created = caller.post()
                .uri(REMINDERS)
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

    private RestTestClient clientFor(final String subject, final String... roles) {

        return client.mutate()
            .defaultHeader(AUTHORIZATION, BEARER + jwtTestFactory.mintForSubject(subject, roles))
            .build();
    }
}

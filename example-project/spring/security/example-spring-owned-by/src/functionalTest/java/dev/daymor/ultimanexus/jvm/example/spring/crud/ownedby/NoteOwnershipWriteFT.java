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
 * Proves the <em>write</em> half of {@code @OwnedBy} on the blocking stack: who gets
 * to say whose row a new one is.
 *
 * <p>
 * The generated suite cannot ask this. It authenticates as one subject and asserts
 * that what it wrote comes back, which a create accepting any owner satisfies
 * perfectly — so the hole this covers was invisible for as long as only generated
 * tests existed. Here two callers hold the same role and differ only in subject,
 * which is the one arrangement that can tell an enforced owner from an accepted one.
 * </p>
 *
 * <p>
 * Each case is a refusal or an attribution, never merely "the other caller sees
 * nothing" — an assertion of that shape passes when nothing is visible to anybody,
 * so it cannot distinguish a working predicate from a broken one.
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
class NoteOwnershipWriteFT {

    /** The generated collection endpoint for the owned entity. */
    private static final String NOTES = "/api/notes";

    /** The role both listeners hold, so only ownership can separate them. */
    private static final String USER = "USER";

    /** The role permitted to write a row no subject owns. */
    private static final String ADMIN = "ADMIN";

    /** The first listener's subject. */
    private static final String ALICE = "listener-alice";

    /** The second listener's subject, which Alice must not be able to write as. */
    private static final String BOB = "listener-bob";

    /** The administrator's subject. */
    private static final String ADMINISTRATOR = "admin-dana";

    /** The HTTP {@code Authorization} header name. */
    private static final String AUTHORIZATION = "Authorization";

    /** The bearer-token scheme prefix. */
    private static final String BEARER = "Bearer ";

    /** The JSON path holding the stored row's owner. */
    private static final String OWNER_PATH = "$.owner";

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

    // The row would be stored in a scope Alice cannot read and Bob never asked for -- invisible to one
    // and unexplained to the other. Refusing is the only answer that is not a silent surprise.
    @Test
    void shouldRefuseCreatingRowOwnedBySomebodyElse() {

        clientFor(ALICE, USER).post()
            .uri(NOTES)
            .contentType(MediaType.APPLICATION_JSON)
            .body("{\"text\":\"Planted\",\"owner\":\"" + BOB + "\"}")
            .exchange()
            .expectStatus()
            .isForbidden();
    }

    // An omitted owner means "mine" for a caller who may not write shared rows. The row must therefore
    // be created AND attributed -- storing it unowned would make it shared, which on this entity
    // (sharedReadable = false) means visible to nobody at all.
    @Test
    void shouldStoreAnOwnerLessBodyAsTheCallersOwnRow() {

        clientFor(ALICE, USER).post()
            .uri(NOTES)
            .contentType(MediaType.APPLICATION_JSON)
            .body("{\"text\":\"Mine by omission\"}")
            .exchange()
            .expectStatus()
            .is2xxSuccessful()
            .expectBody()
            .jsonPath(OWNER_PATH)
            .isEqualTo(ALICE);
    }

    // Naming yourself is the ordinary case and must keep working: a check that refused every named
    // owner would be indistinguishable from one that refused the wrong ones.
    @Test
    void shouldAcceptCreatingRowTheCallerOwns() {

        clientFor(ALICE, USER).post()
            .uri(NOTES)
            .contentType(MediaType.APPLICATION_JSON)
            .body("{\"text\":\"Mine by name\",\"owner\":\"" + ALICE + "\"}")
            .exchange()
            .expectStatus()
            .is2xxSuccessful()
            .expectBody()
            .jsonPath(OWNER_PATH)
            .isEqualTo(ALICE);
    }

    // The administrator holds the shared-write role, so for them an omitted owner plausibly means
    // "shared" and must stay that way. Stamping it would quietly make the common row their own, which
    // is what the first version of this fix did.
    @Test
    void shouldLeaveTheAdministratorsOwnerLessRowShared() {

        clientFor(ADMINISTRATOR, ADMIN, USER).post()
            .uri(NOTES)
            .contentType(MediaType.APPLICATION_JSON)
            .body("{\"text\":\"Curated\"}")
            .exchange()
            .expectStatus()
            .is2xxSuccessful()
            .expectBody()
            .jsonPath(OWNER_PATH)
            .doesNotExist();
    }

    // Reading a shared row and removing it are different permissions: every listener reads the curated
    // set, only the shared-write role curates it. Answering 404 rather than 403 keeps the refusal from
    // confirming anything the caller could not already see.
    @Test
    void shouldRefuseDeletingSharedRowWithoutSharedRole() {

        final String shared = createAs(clientFor(ADMINISTRATOR, ADMIN, USER), "{\"text\":\"Curated for all\"}");

        clientFor(ALICE, USER).delete().uri(NOTES + '/' + shared).exchange().expectStatus().isNotFound();

        clientFor(ALICE, USER).get().uri(NOTES + '/' + shared).exchange().expectStatus().isOk();
    }

    // The same refusal for somebody else's own row, which the caller cannot even read.
    @Test
    void shouldRefuseDeletingAnotherSubjectsRow() {

        final String bobs = createAs(clientFor(BOB, USER), "{\"text\":\"Bob's\"}");

        clientFor(ALICE, USER).delete().uri(NOTES + '/' + bobs).exchange().expectStatus().isNotFound();

        clientFor(BOB, USER).get().uri(NOTES + '/' + bobs).exchange().expectStatus().isOk();
    }

    private static String createAs(final RestTestClient caller, final String body) {

        final Map<String,
            Object> created = caller.post()
                .uri(NOTES)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .exchange()
                .expectStatus()
                .is2xxSuccessful()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(created).as("a created row answers its own representation").isNotNull();

        return String.valueOf(created.get("id"));
    }

    private RestTestClient clientFor(final String subject, final String... roles) {

        return client.mutate()
            .defaultHeader(AUTHORIZATION, BEARER + jwtTestFactory.mintForSubject(subject, roles))
            .build();
    }
}

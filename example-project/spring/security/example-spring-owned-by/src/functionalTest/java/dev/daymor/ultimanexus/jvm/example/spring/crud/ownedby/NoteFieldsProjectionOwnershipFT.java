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
 * Proves that the ad-hoc {@code ?fields=} projection of an owned entity reads only the caller's rows.
 *
 * <p>
 * The projection queries the table directly instead of going through the service and the persistence adapter that
 * narrow every other read, so it is the read an owner predicate is most easily missing from. Two callers holding the
 * same role differ only in subject, each writes a row of their own, and each assertion pairs what the caller must see
 * with what they must not, so a projection that returned nothing, or everything, fails.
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
class NoteFieldsProjectionOwnershipFT {

    /** The generated collection endpoint for the owned entity. */
    private static final String NOTES = "/api/notes";

    /** The projection of the one field the notes differ by. */
    private static final String TEXT_ONLY = "?fields=text";

    /** The stem of the first caller's subject. */
    private static final String ALICE = "fields-alice";

    /** The stem of the second caller's subject. */
    private static final String BOB = "fields-bob";

    /** The stem of the text the first caller writes. */
    private static final String ALICE_NOTE = "alice-note";

    /** The role both callers hold, so only ownership can separate them. */
    private static final String USER = "USER";

    /** The HTTP {@code Authorization} header name. */
    private static final String AUTHORIZATION = "Authorization";

    /** The bearer-token scheme prefix. */
    private static final String BEARER = "Bearer ";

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
    void shouldProjectOnlyTheCallersOwnRowsAsPage() {

        final String alice = OwnershipFtHttp.unique(ALICE);
        final String bob = OwnershipFtHttp.unique(BOB);
        final String aliceText = OwnershipFtHttp.unique(ALICE_NOTE);
        final String bobText = OwnershipFtHttp.unique("bob-note");
        createAs(clientFor(alice), aliceText);
        createAs(clientFor(bob), bobText);

        final List<String> seenByAlice = OwnershipFtHttp.textsOf(clientFor(alice).get().uri(NOTES + TEXT_ONLY));
        final List<String> seenByBob = OwnershipFtHttp.textsOf(clientFor(bob).get().uri(NOTES + TEXT_ONLY));

        assertThat(seenByAlice).contains(aliceText).doesNotContain(bobText);
        assertThat(seenByBob).contains(bobText).doesNotContain(aliceText);
    }

    @Test
    void shouldProjectTheCallersOwnRowById() {

        final String alice = OwnershipFtHttp.unique(ALICE);
        final String text = OwnershipFtHttp.unique(ALICE_NOTE);
        final String id = createAs(clientFor(alice), text);

        clientFor(alice).get()
            .uri(NOTES + "/" + id + TEXT_ONLY)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.text")
            .isEqualTo(text);
    }

    // A refused row must read exactly as an absent one does, or the answer would confirm that the id exists.
    @Test
    void shouldAnswerNotFoundWhenProjectingAnotherCallersRowById() {

        final String id = createAs(clientFor(OwnershipFtHttp.unique(ALICE)), OwnershipFtHttp.unique("note"));
        final String absent = "00000000-0000-0000-0000-000000000000";
        final RestTestClient bob = clientFor(OwnershipFtHttp.unique(BOB));

        bob.get().uri(NOTES + "/" + id + TEXT_ONLY).exchange().expectStatus().isNotFound();
        bob.get().uri(NOTES + "/" + absent + TEXT_ONLY).exchange().expectStatus().isNotFound();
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

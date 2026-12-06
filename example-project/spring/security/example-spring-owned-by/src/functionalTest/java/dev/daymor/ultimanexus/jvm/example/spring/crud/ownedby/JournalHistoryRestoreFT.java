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
 * Proves an owned journal is restored to a recorded revision on the blocking stack, as an ordinary replace that
 * appends to the trail, and only by its owner holding both the write role and the history role.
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
class JournalHistoryRestoreFT {

    /** The generated collection endpoint for the owned, audited entity. */
    private static final String JOURNALS = "/api/journals";

    /** The role that writes journals and reads their trail. */
    private static final String USER = "USER";

    /** The role that reads journals but neither writes them nor reads their trail. */
    private static final String VIEWER = "VIEWER";

    /** The owner's subject. */
    private static final String ALICE = "restore-alice";

    /** Another subject holding the same role. */
    private static final String BOB = "restore-bob";

    /** The text the journal is created with. */
    private static final String DAY_ONE = "Day one";

    /** The text the journal is edited to. */
    private static final String DAY_TWO = "Day two";

    /** The key the journal's text is carried under. */
    private static final String TEXT = "text";

    /** The restore of the creating revision. */
    private static final String RESTORE_FIRST = "/history/1/restore";

    /** The revision the restore itself records: the create, the edit, then the restore. */
    private static final int RESTORING_REVISION = 3;

    /** The HTTP {@code Authorization} header name. */
    private static final String AUTHORIZATION = "Authorization";

    /** The bearer-token scheme prefix. */
    private static final String BEARER = "Bearer ";

    /** Types a JSON object body. */
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT
        = new ParameterizedTypeReference<>() {

        };

    /** Types a JSON array of objects. */
    private static final ParameterizedTypeReference<List<Map<String, Object>>> JSON_ARRAY
        = new ParameterizedTypeReference<>() {

        };

    /** Drives the running application over HTTP. */
    @Autowired
    private RestTestClient client;

    /** Mints a bearer token for any subject and roles. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    @Test
    void shouldPutTheRecordedTextBackAndAppendTheRestoreToTheTrail() {

        final String path = JOURNALS + "/" + createAs(ALICE);
        edit(path, DAY_TWO);

        final Map<String,
            Object> restored = clientFor(ALICE, USER).post()
                .uri(path + RESTORE_FIRST)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(restored).as("the restore answers the entity as it now is").containsEntry(TEXT, DAY_ONE);
        assertThat(
            clientFor(ALICE, USER).get().uri(path).exchange().expectBody(JSON_OBJECT).returnResult().getResponseBody())
            .as("the owner is kept, the text restored")
            .containsEntry(TEXT, DAY_ONE)
            .containsEntry("owner", ALICE);
        final List<Map<String, Object>> trail = clientFor(ALICE, USER).get()
            .uri(path + "/history")
            .exchange()
            .expectBody(JSON_ARRAY)
            .returnResult()
            .getResponseBody();
        assertThat(trail).as("nothing rewritten: the restore is a third revision").hasSize(RESTORING_REVISION);
        assertThat(trail.getFirst()).containsEntry("kind", "UPDATED").containsEntry("revision", RESTORING_REVISION);
    }

    // Bob holds both roles, so only ownership keeps him out; 404 does not tell him the row exists.
    @Test
    void shouldAnswerNotFoundToAnotherSubjectWithTheSameRoles() {

        final String path = JOURNALS + "/" + createAs(ALICE);
        edit(path, DAY_TWO);

        clientFor(BOB, USER).post().uri(path + RESTORE_FIRST).exchange().expectStatus().isNotFound();
        assertThat(textOf(path)).isEqualTo(DAY_TWO);
    }

    // A viewer may read the journal but neither write it nor read its trail.
    @Test
    void shouldRefuseTheRestoreToRoleThatOnlyReadsTheEntity() {

        final String path = JOURNALS + "/" + createAs(ALICE);
        edit(path, DAY_TWO);

        clientFor(ALICE, VIEWER).post().uri(path + RESTORE_FIRST).exchange().expectStatus().isForbidden();
        assertThat(textOf(path)).isEqualTo(DAY_TWO);
    }

    @Test
    void shouldAnswerNotFoundForRevisionThatWasNeverRecorded() {

        final String path = JOURNALS + "/" + createAs(ALICE);

        clientFor(ALICE, USER).post().uri(path + "/history/9/restore").exchange().expectStatus().isNotFound();
    }

    private String textOf(final String path) {

        final Map<String,
            Object> journal = clientFor(ALICE, USER).get()
                .uri(path)
                .exchange()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();
        assertThat(journal).isNotNull();
        return String.valueOf(journal.get(TEXT));
    }

    // A servlet replace carries the identifier in its body as well as in its path, and refuses a body without it.
    private void edit(final String path, final String text) {

        final String id = path.substring(path.lastIndexOf('/') + 1);
        clientFor(ALICE, USER).put()
            .uri(path)
            .contentType(MediaType.APPLICATION_JSON)
            .body("{\"id\":\"" + id + "\",\"text\":\"" + text + "\"}")
            .exchange()
            .expectStatus()
            .isOk();
    }

    private String createAs(final String subject) {

        final Map<String,
            Object> created = clientFor(subject, USER).post()
                .uri(JOURNALS)
                .contentType(MediaType.APPLICATION_JSON)
                .body(bodyWith(DAY_ONE))
                .exchange()
                .expectStatus()
                .is2xxSuccessful()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();
        assertThat(created).isNotNull();
        return String.valueOf(created.get("id"));
    }

    private static String bodyWith(final String text) {

        return "{\"text\":\"" + text + "\"}";
    }

    private RestTestClient clientFor(final String subject, final String... roles) {

        return client.mutate()
            .defaultHeader(AUTHORIZATION, BEARER + jwtTestFactory.mintForSubject(subject, roles))
            .build();
    }
}

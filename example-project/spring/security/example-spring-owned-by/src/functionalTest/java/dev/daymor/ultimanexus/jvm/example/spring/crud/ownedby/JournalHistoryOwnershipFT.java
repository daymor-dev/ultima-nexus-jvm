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
 * Proves the audit trail of an owned entity is guarded twice on the blocking stack: by the role that reads
 * history, and by the ownership of the row it describes.
 *
 * <p>
 * Each case separates one rule from the other. Two callers hold the same role and differ only in subject, which
 * tells the ownership scope from the role gate; a caller who may read the entity but holds no history role tells
 * the role gate from the entity's own read roles.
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
class JournalHistoryOwnershipFT {

    /** The generated collection endpoint for the owned, audited entity. */
    private static final String JOURNALS = "/api/journals";

    /** The role that reads the trail. */
    private static final String USER = "USER";

    /** The role that reads the entity but not its trail. */
    private static final String VIEWER = "VIEWER";

    /** The owner's subject. */
    private static final String ALICE = "journal-alice";

    /** Another subject holding the same role. */
    private static final String BOB = "journal-bob";

    /** The history sub-path. */
    private static final String HISTORY = "/history";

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
    void shouldServeTheTrailToTheOwnerHoldingTheHistoryRole() {

        final String id = createAs(ALICE);

        clientFor(ALICE, USER).get()
            .uri(JOURNALS + "/" + id + HISTORY)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.length()")
            .isEqualTo(1)
            .jsonPath("$[0].kind")
            .isEqualTo("CREATED");
    }

    // The role matrix admits Bob, so only ownership can keep him out; 404 is what the entity itself answers for
    // a row that is not his, and it does not tell him the row exists.
    @Test
    void shouldAnswerNotFoundToAnotherSubjectWithTheSameRole() {

        final String id = createAs(ALICE);

        clientFor(BOB, USER).get().uri(JOURNALS + "/" + id + HISTORY).exchange().expectStatus().isNotFound();
        clientFor(BOB, USER).get().uri(JOURNALS + "/" + id + HISTORY + "/1").exchange().expectStatus().isNotFound();
    }

    // A viewer may read journals through the entity's read roles; the trail is under the history role alone.
    @Test
    void shouldRefuseTheTrailToRoleThatReadsTheEntityButNotItsHistory() {

        final String id = createAs(ALICE);

        clientFor(ALICE, VIEWER).get().uri(JOURNALS + "/" + id + HISTORY).exchange().expectStatus().isForbidden();
        clientFor(ALICE, VIEWER).get()
            .uri(JOURNALS + "/" + id + HISTORY + "/1")
            .exchange()
            .expectStatus()
            .isForbidden();
    }

    @Test
    void shouldStillLetTheViewerReadTheEntityItself() {

        clientFor(ALICE, VIEWER).get().uri(JOURNALS).exchange().expectStatus().isOk();
    }

    @Test
    void shouldAnswerNotFoundForTheTrailOfRowThatDoesNotExist() {

        clientFor(ALICE, USER).get()
            .uri(JOURNALS + "/00000000-0000-0000-0000-000000000000" + HISTORY)
            .exchange()
            .expectStatus()
            .isNotFound();
    }

    private String createAs(final String subject) {

        final Map<String,
            Object> created = clientFor(subject, USER).post()
                .uri(JOURNALS)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"text\":\"Day one\"}")
                .exchange()
                .expectStatus()
                .is2xxSuccessful()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();
        assertThat(created).isNotNull();
        return String.valueOf(created.get("id"));
    }

    private RestTestClient clientFor(final String subject, final String... roles) {

        return client.mutate()
            .defaultHeader(AUTHORIZATION, BEARER + jwtTestFactory.mintForSubject(subject, roles))
            .build();
    }
}

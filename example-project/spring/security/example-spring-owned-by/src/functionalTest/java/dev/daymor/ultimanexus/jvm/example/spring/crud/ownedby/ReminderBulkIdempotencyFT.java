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
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves the blocking bulk {@code Idempotency-Key} replay is scoped to the caller: two subjects who send the same key
 * never see each other's response, and the same key with another body is refused.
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
class ReminderBulkIdempotencyFT {

    /** The body-driven bulk endpoint. */
    private static final String BULK = "/api/reminders/bulk";

    /** The role both subjects hold. */
    private static final String USER = "USER";

    /** The first subject. */
    private static final String ALICE = "idem-alice";

    /** The second subject. */
    private static final String BOB = "idem-bob";

    /** The request header carrying the key. */
    private static final String IDEMPOTENCY_KEY = "Idempotency-Key";

    /** The cache-control header name. */
    private static final String CACHE_CONTROL = "Cache-Control";

    /** The no-store directive. */
    private static final String NO_STORE = "no-store";

    /** The status of a request that succeeded. */
    private static final int OK = 200;

    /** The status of a duplicate refused while the first request of its key runs. */
    private static final int CONFLICT = 409;

    /** The status of a key reused with another body. */
    private static final int UNPROCESSABLE = 422;

    /** The JSON path of the first bulk item's stored owner. */
    private static final String FIRST_OWNER_PATH = "$.outcomes[0].item.owner";

    /** Drives the running application over HTTP. */
    @Autowired
    private RestTestClient client;

    /** Mints a bearer token for any subject and roles. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    @Test
    void shouldReplayTheStoredResponseForTheSameSubjectKeyAndBody() {

        final String key = UUID.randomUUID().toString();
        final String body = body("replay-" + key);

        final String first
            = post(ALICE, key, body).expectStatus().isOk().expectBody(String.class).returnResult().getResponseBody();
        final String replayed = post(ALICE, key, body).expectStatus()
            .isOk()
            .expectHeader()
            .valueEquals(CACHE_CONTROL, NO_STORE)
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();

        assertThat(replayed).as("the same stored response, not a second create").isEqualTo(first);
    }

    @Test
    void shouldNeverShowOneSubjectsResponseToAnother() {

        final String key = UUID.randomUUID().toString();
        final String body = body("shared-" + key);

        post(ALICE, key, body).expectStatus().isOk().expectBody().jsonPath(FIRST_OWNER_PATH).isEqualTo(ALICE);
        post(BOB, key, body).expectStatus().isOk().expectBody().jsonPath(FIRST_OWNER_PATH).isEqualTo(BOB);
    }

    // Two copies of one request sent at once: the first runs, the other is refused (409) while it runs or, if the first
    // had already finished, answered from the store. Whichever way the race falls, the write happens once: every
    // answer that carries the created row carries the same one.
    @Test
    void shouldWriteOnceWhenTwoCopiesArriveTogether() throws Exception {

        final String key = UUID.randomUUID().toString();
        final String body = body("concurrent-" + key);

        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {

            final Future<EntityExchangeResult<String>> first = executor.submit(() -> send(ALICE, key, body));
            final Future<EntityExchangeResult<String>> second = executor.submit(() -> send(ALICE, key, body));
            final List<EntityExchangeResult<String>> answers = List.of(first.get(), second.get());

            assertThat(answers).extracting(answer -> answer.getStatus().value()).containsOnly(OK, CONFLICT);
            assertThat(answers).extracting(answer -> answer.getStatus().value()).contains(OK);
            assertThat(answers.stream()
                .filter(answer -> answer.getStatus().value() == OK)
                .map(EntityExchangeResult::getResponseBody)
                .distinct()).as("a single created row").hasSize(1);
        }
    }

    @Test
    void shouldRefuseTheSameKeyWithDifferentBody() {

        final String key = UUID.randomUUID().toString();

        post(ALICE, key, body("first-" + key)).expectStatus().isOk();
        post(ALICE, key, body("second-" + key)).expectStatus().isEqualTo(UNPROCESSABLE);
    }

    private EntityExchangeResult<String> send(final String subject, final String key, final String body) {

        return post(subject, key, body).expectBody(String.class).returnResult();
    }

    private RestTestClient.ResponseSpec post(final String subject, final String key, final String body) {

        return client.mutate()
            .defaultHeader("Authorization", "Bearer " + jwtTestFactory.mintForSubject(subject, USER))
            .build()
            .post()
            .uri(BULK)
            .contentType(MediaType.APPLICATION_JSON)
            .header(IDEMPOTENCY_KEY, key)
            .body(body)
            .exchange();
    }

    private static String body(final String title) {

        return "{\"items\":[{\"title\":\"" + title + "\"}]}";
    }
}

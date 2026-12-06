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

package dev.daymor.ultimanexus.jvm.example.spring.reactive;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.EntityExchangeResult;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end contract of {@code Idempotency-Key} replay on the single writes of the reactive {@link Locker}: a
 * repeated key and body answers the stored response and writes once, another body under the same key is refused
 * with {@code 422}, a failed request is not remembered, and a courier is never answered with another courier's
 * response.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class, CourierFixtures.class
})
class LockerIdempotencyFT {

    /** The collection path. */
    private static final String LOCKERS = "/api/lockers";

    /** The path of one locker. */
    private static final String BY_ID = "/api/lockers/{id}";

    /** The collection path with the zone filter. */
    private static final String IN_ZONE = "/api/lockers?zoneEq={zone}&size=50";

    /** The request header carrying the key. */
    private static final String IDEMPOTENCY_KEY = "Idempotency-Key";

    /** The label of the first request. */
    private static final String FIRST_LABEL = "idem-1";

    /** {@code label} body field. */
    private static final String LABEL = "label";

    /** {@code zone} body field. */
    private static final String ZONE = "zone";

    /** {@code id} body field. */
    private static final String ID = "id";

    /** The first courier. */
    private static final String ALICE = "idem-courier-alice";

    /** The second courier. */
    private static final String BOB = "idem-courier-bob";

    /** The status of a created locker. */
    private static final int CREATED = 201;

    /** The status of a duplicate refused while the first request of its key runs. */
    private static final int CONFLICT = 409;

    /** The status a refused key reuse answers. */
    private static final int UNPROCESSABLE = 422;

    /** The length of the random suffix that keeps a test's zone its own. */
    private static final int SUFFIX_LENGTH = 8;

    /** The couriers' clients. */
    @Autowired
    private CourierFixtures couriers;

    @Test
    void shouldWriteOnceAndReplayTheStoredResponseWhenTheSameKeyAndBodyAreSentAgain() {

        final String zone = unique("replay");
        final String key = UUID.randomUUID().toString();
        final Map<String, Object> body = Map.of(LABEL, FIRST_LABEL, ZONE, zone);

        final String first = createdId(post(ALICE, key, body));
        final String second = createdId(post(ALICE, key, body));

        assertThat(second).as("the repeat answered the stored response, it did not create again").isEqualTo(first);
        assertThat(rowsIn(ALICE, zone)).hasSize(1);
    }

    // Two copies of one request sent at once: the first runs, the other is refused (409) while it runs or, if the first
    // had already finished, answered from the store. Whichever way the race falls, the locker is created once.
    @Test
    void shouldWriteOnceWhenTwoCopiesArriveTogether() throws Exception {

        final String zone = unique("race");
        final String key = UUID.randomUUID().toString();
        final Map<String, Object> body = Map.of(LABEL, FIRST_LABEL, ZONE, zone);

        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {

            final Future<EntityExchangeResult<String>> first = executor.submit(() -> exchanged(ALICE, key, body));
            final Future<EntityExchangeResult<String>> second = executor.submit(() -> exchanged(ALICE, key, body));
            final List<EntityExchangeResult<String>> answers = List.of(first.get(), second.get());

            assertThat(answers).extracting(answer -> answer.getStatus().value()).containsOnly(CREATED, CONFLICT);
            assertThat(answers).extracting(answer -> answer.getStatus().value()).contains(CREATED);
        }
        assertThat(rowsIn(ALICE, zone)).as("the write happened once").hasSize(1);
    }

    @Test
    void shouldRefuseAnotherBodyUnderTheSameKeyAndWriteNothing() {

        final String zone = unique("reuse");
        final String key = UUID.randomUUID().toString();
        createdId(post(ALICE, key, Map.of(LABEL, FIRST_LABEL, ZONE, zone)));

        post(ALICE, key, Map.of(LABEL, "idem-2", ZONE, zone)).expectStatus().isEqualTo(UNPROCESSABLE);

        assertThat(rowsIn(ALICE, zone)).hasSize(1);
    }

    @Test
    void shouldNeverAnswerCourierWithResponseStoredForOtherCourier() {

        final String zone = unique("scope");
        final String key = UUID.randomUUID().toString();
        final Map<String, Object> body = Map.of(LABEL, FIRST_LABEL, ZONE, zone);

        final String alices = createdId(post(ALICE, key, body));
        final String bobs = createdId(post(BOB, key, body));

        assertThat(bobs).as("bob's request created his own locker").isNotEqualTo(alices);
        couriers.clientFor(BOB).get().uri(BY_ID, bobs).exchange().expectStatus().isOk();
        couriers.clientFor(ALICE).get().uri(BY_ID, bobs).exchange().expectStatus().isNotFound();
        assertThat(rowsIn(ALICE, zone)).hasSize(1);
        assertThat(rowsIn(BOB, zone)).hasSize(1);
    }

    @Test
    void shouldNotRememberFailedRequestSoItCanBeRetriedUnderSameKey() {

        final String zone = unique("retry");
        final String key = UUID.randomUUID().toString();

        post(ALICE, key, Map.of(LABEL, "", ZONE, zone)).expectStatus().isBadRequest();
        final String created = createdId(post(ALICE, key, Map.of(LABEL, FIRST_LABEL, ZONE, zone)));

        assertThat(created).isNotBlank();
        assertThat(rowsIn(ALICE, zone)).hasSize(1);
    }

    private
        EntityExchangeResult<String> exchanged(final String courier, final String key, final Map<String, Object> body) {

        return post(courier, key, body).expectBody(String.class).returnResult();
    }

    private WebTestClient.ResponseSpec post(final String courier, final String key, final Map<String, Object> body) {

        return couriers.clientFor(courier)
            .post()
            .uri(LOCKERS)
            .contentType(MediaType.APPLICATION_JSON)
            .header(IDEMPOTENCY_KEY, key)
            .bodyValue(body)
            .exchange();
    }

    private static String createdId(final WebTestClient.ResponseSpec response) {

        final Map<String,
            Object> created = response.expectStatus()
                .isCreated()
                .expectBody(new ParameterizedTypeReference<Map<String, Object>>() {})
                .returnResult()
                .getResponseBody();
        assertThat(created).isNotNull();
        return String.valueOf(created.get(ID));
    }

    @SuppressWarnings("unchecked")
    private List<Object> rowsIn(final String courier, final String zone) {

        final Map<String,
            Object> page = couriers.clientFor(courier)
                .get()
                .uri(IN_ZONE, zone)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(new ParameterizedTypeReference<Map<String, Object>>() {})
                .returnResult()
                .getResponseBody();
        assertThat(page).isNotNull();
        return (List<Object>) page.get("content");
    }

    private static String unique(final String prefix) {

        return prefix + '-' + UUID.randomUUID().toString().substring(0, SUFFIX_LENGTH);
    }
}

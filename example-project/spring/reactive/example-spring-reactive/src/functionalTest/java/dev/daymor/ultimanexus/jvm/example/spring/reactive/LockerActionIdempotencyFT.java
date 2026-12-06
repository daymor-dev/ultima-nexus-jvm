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

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end contract of {@code Idempotency-Key} replay on the idempotent business action
 * {@code @Action(idempotent = true) Locker.relabel}: a repeated key and body answers the stored response without
 * running the action again, another body under the same key is refused with {@code 422}, a failed request is not
 * remembered, and a courier is never answered with another courier's response.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class, CourierFixtures.class
})
class LockerActionIdempotencyFT {

    /** The collection path. */
    private static final String LOCKERS = "/api/lockers";

    /** The path of one locker. */
    private static final String BY_ID = "/api/lockers/{id}";

    /** The path of the relabel action on one locker. */
    private static final String RELABEL_PATH = "/api/lockers/{id}/relabel";

    /** The request header carrying the key. */
    private static final String IDEMPOTENCY_KEY = "Idempotency-Key";

    /** {@code label} body and response field. */
    private static final String LABEL = "label";

    /** The action's body field. */
    private static final String NEW_LABEL = "newLabel";

    /** {@code id} response field. */
    private static final String ID = "id";

    /** The first courier. */
    private static final String ALICE = "idem-action-alice";

    /** The second courier. */
    private static final String BOB = "idem-action-bob";

    /** The first replacement label. */
    private static final String FIRST = "first-label";

    /** A label set by a later, different request. */
    private static final String LATER = "later-label";

    /** The label bob sets on his own locker. */
    private static final String BOBS = "bobs-label";

    /** The status a refused key reuse answers. */
    private static final int UNPROCESSABLE = 422;

    /** The couriers' clients. */
    @Autowired
    private CourierFixtures couriers;

    @Test
    void shouldAnswerTheStoredResponseAndNotRunTheActionAgainWhenTheSameKeyAndBodyAreSentAgain() {

        final String locker = create(ALICE);
        final String key = UUID.randomUUID().toString();

        assertThat(labelOf(relabel(ALICE, locker, key, FIRST))).isEqualTo(FIRST);
        relabel(ALICE, locker, UUID.randomUUID().toString(), LATER).expectStatus().isOk();

        assertThat(labelOf(relabel(ALICE, locker, key, FIRST))).as("the stored response, not a new run")
            .isEqualTo(FIRST);
        assertThat(currentLabel(ALICE, locker)).as("the replay did not relabel again").isEqualTo(LATER);
    }

    @Test
    void shouldRefuseAnotherBodyUnderTheSameKeyAndChangeNothing() {

        final String locker = create(ALICE);
        final String key = UUID.randomUUID().toString();
        relabel(ALICE, locker, key, FIRST).expectStatus().isOk();

        relabel(ALICE, locker, key, "other-label").expectStatus().isEqualTo(UNPROCESSABLE);

        assertThat(currentLabel(ALICE, locker)).isEqualTo(FIRST);
    }

    @Test
    void shouldNeverAnswerCourierWithResponseStoredForOtherCourier() {

        final String lockersOfAlice = create(ALICE);
        final String lockersOfBob = create(BOB);
        final String key = UUID.randomUUID().toString();
        relabel(ALICE, lockersOfAlice, key, FIRST).expectStatus().isOk();

        relabel(BOB, lockersOfAlice, key, FIRST).expectStatus().isNotFound();
        assertThat(labelOf(relabel(BOB, lockersOfBob, key, BOBS))).isEqualTo(BOBS);
        assertThat(currentLabel(ALICE, lockersOfAlice)).isEqualTo(FIRST);
    }

    @Test
    void shouldNotRememberFailedRequestSoItCanBeRetriedUnderSameKey() {

        final String locker = create(ALICE);
        final String key = UUID.randomUUID().toString();

        relabel(ALICE, UUID.randomUUID().toString(), key, FIRST).expectStatus().isNotFound();

        assertThat(labelOf(relabel(ALICE, locker, key, FIRST))).isEqualTo(FIRST);
    }

    private WebTestClient.ResponseSpec relabel(
        final String courier, final String locker, final String key, final String label) {

        return couriers.clientFor(courier)
            .post()
            .uri(RELABEL_PATH, locker)
            .contentType(MediaType.APPLICATION_JSON)
            .header(IDEMPOTENCY_KEY, key)
            .bodyValue(Map.of(NEW_LABEL, label))
            .exchange();
    }

    private String create(final String courier) {

        return String.valueOf(body(couriers.clientFor(courier)
            .post()
            .uri(LOCKERS)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(LABEL, "initial", "zone", "idem-action"))
            .exchange()
            .expectStatus()
            .isCreated()).get(ID));
    }

    private String currentLabel(final String courier, final String locker) {

        return labelOf(couriers.clientFor(courier).get().uri(BY_ID, locker).exchange());
    }

    private static String labelOf(final WebTestClient.ResponseSpec response) {

        return String.valueOf(body(response.expectStatus().isOk()).get(LABEL));
    }

    private static Map<String, Object> body(final WebTestClient.ResponseSpec response) {

        final Map<String,
            Object> parsed = response.expectBody(new ParameterizedTypeReference<Map<String, Object>>() {})
                .returnResult()
                .getResponseBody();
        assertThat(parsed).isNotNull();
        return parsed;
    }
}

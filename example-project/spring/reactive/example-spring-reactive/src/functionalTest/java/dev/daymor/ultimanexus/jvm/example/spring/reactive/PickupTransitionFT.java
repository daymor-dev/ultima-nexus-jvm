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

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

/**
 * Proves, between three couriers holding the same role, that the transitions of a pickup - methods of the record - run
 * in the scope their party narrows the caller's to: the sender alone schedules, the carrier alone collects, and every
 * refusal answers {@code 404} and leaves the row exactly as it was.
 *
 * <p>
 * Each case asserts both halves: the party the declaration admits moves the row <em>and</em> everybody else, the
 * other party included, finds nothing to move and changes nothing, because a refusal alone is also what a stack that
 * admits nobody answers.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class, CourierFixtures.class
})
class PickupTransitionFT {

    /** The pickups' collection endpoint. */
    private static final String PICKUPS = "/api/pickups";

    /** The pickups' by-id endpoint. */
    private static final String PICKUP = "/api/pickups/{id}";

    /** A transition endpoint of one pickup. */
    private static final String TRANSITION = "/api/pickups/{id}/{event}";

    /** The JSON path of a response's status. */
    private static final String STATUS = "$.status";

    /** The JSON path of a response's window. */
    private static final String WINDOW = "$.window";

    /** The event only the sender may drive. */
    private static final String SCHEDULE_EVENT = "schedule";

    /** The event only the carrier may drive. */
    private static final String COLLECT = "collect";

    /** The state a collected pickup is in. */
    private static final String COLLECTED = "COLLECTED";

    /** The status of an event the pickup's state does not permit. */
    private static final int CONFLICT = 409;

    /** The state a pickup starts in. */
    private static final String REQUESTED = "REQUESTED";

    /** The state a scheduled pickup is in. */
    private static final String SCHEDULED = "SCHEDULED";

    /** The window the sender schedules. */
    private static final String MORNING = "morning";

    /** The sender, who owns the pickup. */
    private static final String ALICE = "pickup-alice";

    /** The carrier, the second subject. */
    private static final String BOB = "pickup-bob";

    /** A courier who is neither the sender nor the carrier. */
    private static final String CAROL = "pickup-carol";

    /** The callers every case drives the application as. */
    @Autowired
    private CourierFixtures couriers;

    @Test
    void shouldLetTheSenderScheduleTheirPickupAndKeepTheWindow() {

        final String pickup = request();

        schedule(ALICE, pickup).expectStatus().isOk().expectBody().jsonPath(STATUS).isEqualTo(SCHEDULED);

        read(ALICE, pickup).expectBody().jsonPath(STATUS).isEqualTo(SCHEDULED).jsonPath(WINDOW).isEqualTo(MORNING);
    }

    @Test
    void shouldRefuseSchedulingToTheCarrierAndToStrangersAndLeaveThePickupUnchanged() {

        final String pickup = request();

        schedule(BOB, pickup).expectStatus().isNotFound();
        schedule(CAROL, pickup).expectStatus().isNotFound();

        read(ALICE, pickup).expectBody().jsonPath(STATUS).isEqualTo(REQUESTED).jsonPath(WINDOW).doesNotExist();
        read(BOB, pickup).expectBody().jsonPath(STATUS).isEqualTo(REQUESTED);
    }

    @Test
    void shouldLetTheCarrierCollectScheduledPickup() {

        final String pickup = request();
        schedule(ALICE, pickup).expectStatus().isOk();

        drive(BOB, pickup, COLLECT).expectStatus().isOk().expectBody().jsonPath(STATUS).isEqualTo(COLLECTED);

        read(ALICE, pickup).expectBody().jsonPath(STATUS).isEqualTo(COLLECTED).jsonPath(WINDOW).isEqualTo(MORNING);
    }

    @Test
    void shouldRefuseCollectingToTheSenderAndToStrangersAndLeaveThePickupUnchanged() {

        final String pickup = request();
        schedule(ALICE, pickup).expectStatus().isOk();

        drive(ALICE, pickup, COLLECT).expectStatus().isNotFound();
        drive(CAROL, pickup, COLLECT).expectStatus().isNotFound();

        read(ALICE, pickup).expectBody().jsonPath(STATUS).isEqualTo(SCHEDULED);
        read(BOB, pickup).expectBody().jsonPath(STATUS).isEqualTo(SCHEDULED);
    }

    @Test
    void shouldRefuseCollectingPickupThatIsNotScheduledYetAsConflict() {

        final String pickup = request();

        drive(BOB, pickup, COLLECT).expectStatus().isEqualTo(CONFLICT);

        read(ALICE, pickup).expectBody().jsonPath(STATUS).isEqualTo(REQUESTED);
    }

    @Test
    void shouldHideThePickupFromStrangersEntirely() {

        final String pickup = request();

        couriers.clientFor(CAROL).get().uri(PICKUP, pickup).exchange().expectStatus().isNotFound();
    }

    private String request() {

        return CourierFixtures.idOf(couriers.clientFor(ALICE)
            .post()
            .uri(PICKUPS)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(
                Map.of("address", CourierFixtures.unique("Dock"), "sender", ALICE, "carrier", BOB, "status", REQUESTED))
            .exchange());
    }

    private WebTestClient.ResponseSpec schedule(final String subject, final String pickup) {

        return couriers.clientFor(subject)
            .post()
            .uri(TRANSITION, pickup, SCHEDULE_EVENT)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of("slot", MORNING))
            .exchange();
    }

    private WebTestClient.ResponseSpec drive(final String subject, final String pickup, final String event) {

        return couriers.clientFor(subject).post().uri(TRANSITION, pickup, event).exchange();
    }

    private WebTestClient.ResponseSpec read(final String subject, final String pickup) {

        return couriers.clientFor(subject).get().uri(PICKUP, pickup).exchange().expectStatus().isOk();
    }
}

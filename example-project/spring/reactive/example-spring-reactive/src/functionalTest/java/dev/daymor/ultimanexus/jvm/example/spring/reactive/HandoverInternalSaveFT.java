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

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves that an owned state-machine entity keeps its generated save with {@code SAVE_INTERNAL} and nothing else
 * listed: the desk saves through the generated service as the caller, the owner is decided by the service, the
 * generated routes and the transition work, and the stack exposes no create route.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class, CourierFixtures.class, HandoverDesk.class
})
class HandoverInternalSaveFT {

    /** The desk the handovers are created at. */
    private static final String DESK = "/api/handover-desk";

    /** The by-id endpoint of the generated routes. */
    private static final String HANDOVER = "/api/handovers/{id}";

    /** The collection endpoint of the generated routes. */
    private static final String HANDOVERS = "/api/handovers";

    /** The courier who hands the parcel over. */
    private static final String ALICE = "handover-alice";

    /** A courier who owns nothing. */
    private static final String BOB = "handover-bob";

    /** The initial state of a handover. */
    private static final String PENDING = "PENDING";

    /** The path suffix of the confirm transition. */
    private static final String CONFIRM = "/confirm";

    /** The request field holding the label. */
    private static final String LABEL = "label";

    /** The status of a request that found nothing the caller may reach. */
    private static final int NOT_FOUND = 404;

    /** The status of a route that does not accept the method. */
    private static final int METHOD_NOT_ALLOWED = 405;

    /** The JSON path of a response's status. */
    private static final String STATUS = "$.status";

    /** The callers every case drives the application as. */
    @Autowired
    private CourierFixtures couriers;

    @Test
    void shouldSaveThroughTheServiceAsTheCallerAndReadItBackOnlyAsTheOwner() {

        final String id = place(ALICE);

        couriers.clientFor(ALICE)
            .get()
            .uri(HANDOVER, id)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(STATUS)
            .isEqualTo(PENDING)
            .jsonPath("$.courier")
            .isEqualTo(ALICE);
        couriers.clientFor(BOB).get().uri(HANDOVER, id).exchange().expectStatus().isNotFound();
    }

    @Test
    void shouldMoveTheRowThroughItsTransitionWithoutAnUpdateOrDeleteListed() {

        final String id = place(ALICE);

        couriers.clientFor(BOB).post().uri(HANDOVER + CONFIRM, id).exchange().expectStatus().isNotFound();
        couriers.clientFor(ALICE)
            .post()
            .uri(HANDOVER + CONFIRM, id)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(STATUS)
            .isEqualTo("CONFIRMED");
    }

    @Test
    void shouldRefuseAnotherCourierTheTransitionsAndLeaveTheRowUnchanged() {

        final String id = place(ALICE);

        for (final String event: new String[] {
            "confirm", "cancel"
        }) {

            couriers.clientFor(BOB).post().uri(HANDOVER + '/' + event, id).exchange().expectStatus().isNotFound();
        }
        couriers.clientFor(ALICE)
            .get()
            .uri(HANDOVER, id)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(STATUS)
            .isEqualTo(PENDING);
    }

    @Test
    void shouldExposeNoCreateRoute() {

        assertThat(couriers.clientFor(ALICE)
            .post()
            .uri(HANDOVERS)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(LABEL, "nope"))
            .exchange()
            .returnResult(String.class)
            .getStatus()
            .value()).isIn(NOT_FOUND, METHOD_NOT_ALLOWED);
    }

    private String place(final String subject) {

        final WebTestClient.ResponseSpec created = couriers.clientFor(subject)
            .post()
            .uri(DESK)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(LABEL, "crate"))
            .exchange()
            .expectStatus()
            .isCreated();

        return CourierFixtures.idOf(created);
    }
}

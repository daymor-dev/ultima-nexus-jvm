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
import java.util.UUID;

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
 * Proves, between three users holding the same role, that the transitions of a booking - methods of the record - run
 * inside the party they are reserved to: the requester alone schedules, the approver alone confirms, and every refusal
 * answers {@code 404} and leaves the row exactly as it was.
 *
 * <p>
 * Each case asserts both halves: the party the declaration admits moves the row <em>and</em> everybody else, the
 * other party included, finds nothing to move and changes nothing, because a refusal alone is also what a store that
 * admits nobody answers.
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
class BookingTransitionFT {

    /** The bookings' collection endpoint. */
    private static final String BOOKINGS = "/api/bookings";

    /** The JSON path of a response's status. */
    private static final String STATUS = "$.status";

    /** The JSON path of a response's slot. */
    private static final String SLOT = "$.slot";

    /** The event only the requester may drive. */
    private static final String SCHEDULE_EVENT = "schedule";

    /** The event only the approver may drive. */
    private static final String CONFIRM_EVENT = "confirm";

    /** The state a booking starts in. */
    private static final String REQUESTED = "REQUESTED";

    /** The state a scheduled booking is in. */
    private static final String SCHEDULED = "SCHEDULED";

    /** The state a confirmed booking is in. */
    private static final String CONFIRMED = "CONFIRMED";

    /** The slot the requester schedules. */
    private static final String MORNING = "morning";

    /** The status of an event the booking's state does not permit. */
    private static final int CONFLICT = 409;

    /** The role every caller holds. */
    private static final String USER = "USER";

    /** The requester, who owns the booking. */
    private static final String ALICE = "booking-alice";

    /** The approver, the second subject. */
    private static final String BOB = "booking-bob";

    /** A user who is neither the requester nor the approver. */
    private static final String CAROL = "booking-carol";

    /** The header carrying the caller's token. */
    private static final String AUTHORIZATION = "Authorization";

    /** The scheme of the caller's token. */
    private static final String BEARER = "Bearer ";

    /** The number of characters that make a sample unique. */
    private static final int UNIQUE_LENGTH = 8;

    /** The shape of a created row's representation. */
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT
        = new ParameterizedTypeReference<>() {

        };

    /** The client every case calls the application with. */
    @Autowired
    private RestTestClient client;

    /** Mints the token each caller authenticates with. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    @Test
    void shouldLetTheRequesterScheduleTheirBookingAndKeepTheSlot() {

        final String booking = request();

        schedule(ALICE, booking).expectStatus().isOk().expectBody().jsonPath(STATUS).isEqualTo(SCHEDULED);

        read(ALICE, booking).jsonPath(STATUS).isEqualTo(SCHEDULED).jsonPath(SLOT).isEqualTo(MORNING);
    }

    @Test
    void shouldRefuseSchedulingToTheApproverAndToStrangersAndLeaveTheBookingUnchanged() {

        final String booking = request();

        schedule(BOB, booking).expectStatus().isNotFound();
        schedule(CAROL, booking).expectStatus().isNotFound();

        read(ALICE, booking).jsonPath(STATUS).isEqualTo(REQUESTED).jsonPath(SLOT).doesNotExist();
        read(BOB, booking).jsonPath(STATUS).isEqualTo(REQUESTED);
    }

    @Test
    void shouldLetTheApproverConfirmScheduledBooking() {

        final String booking = request();
        schedule(ALICE, booking).expectStatus().isOk();

        drive(BOB, booking, CONFIRM_EVENT).expectStatus().isOk().expectBody().jsonPath(STATUS).isEqualTo(CONFIRMED);

        read(ALICE, booking).jsonPath(STATUS).isEqualTo(CONFIRMED).jsonPath(SLOT).isEqualTo(MORNING);
    }

    @Test
    void shouldRefuseConfirmingToTheRequesterAndToStrangersAndLeaveTheBookingUnchanged() {

        final String booking = request();
        schedule(ALICE, booking).expectStatus().isOk();

        drive(ALICE, booking, CONFIRM_EVENT).expectStatus().isNotFound();
        drive(CAROL, booking, CONFIRM_EVENT).expectStatus().isNotFound();

        read(ALICE, booking).jsonPath(STATUS).isEqualTo(SCHEDULED);
        read(BOB, booking).jsonPath(STATUS).isEqualTo(SCHEDULED);
    }

    @Test
    void shouldRefuseConfirmingBookingThatIsNotScheduledYetAsConflict() {

        final String booking = request();

        drive(BOB, booking, CONFIRM_EVENT).expectStatus().isEqualTo(CONFLICT);

        read(ALICE, booking).jsonPath(STATUS).isEqualTo(REQUESTED);
    }

    @Test
    void shouldHideTheBookingFromStrangersEntirely() {

        final String booking = request();

        clientFor(CAROL).get().uri(BOOKINGS + '/' + booking).exchange().expectStatus().isNotFound();
    }

    private String request() {

        final Map<String,
            Object> created = clientFor(ALICE).post()
                .uri(BOOKINGS)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("topic", unique("Review"), "requester", ALICE, "approver", BOB))
                .exchange()
                .expectStatus()
                .is2xxSuccessful()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(created).as("a created row answers its own representation").isNotNull();

        return String.valueOf(created.get("id"));
    }

    private RestTestClient.ResponseSpec schedule(final String subject, final String booking) {

        return clientFor(subject).post()
            .uri(BOOKINGS + '/' + booking + '/' + SCHEDULE_EVENT)
            .contentType(MediaType.APPLICATION_JSON)
            .body(Map.of("newSlot", MORNING))
            .exchange();
    }

    private RestTestClient.ResponseSpec drive(final String subject, final String booking, final String event) {

        return clientFor(subject).post().uri(BOOKINGS + '/' + booking + '/' + event).exchange();
    }

    private RestTestClient.BodyContentSpec read(final String subject, final String booking) {

        return clientFor(subject).get().uri(BOOKINGS + '/' + booking).exchange().expectStatus().isOk().expectBody();
    }

    private RestTestClient clientFor(final String subject) {

        return client.mutate()
            .defaultHeader(AUTHORIZATION, BEARER + jwtTestFactory.mintForSubject(subject, USER))
            .build();
    }

    private static String unique(final String stem) {

        return stem + UUID.randomUUID().toString().substring(0, UNIQUE_LENGTH);
    }
}

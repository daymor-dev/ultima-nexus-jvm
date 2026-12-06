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
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test for the reactive lifecycle state machine,
 * exercising the generated reactive transitions controller, the reactive
 * guarded transition use cases, and the R2DBC output adapter against a real
 * PostgreSQL database through {@link WebTestClient} bound to a running
 * reactive server.
 *
 * <p>
 * Proves the state machine drives guarded transitions over the non-blocking
 * WebFlux + R2DBC stack: a legal event advances the state and persists it, an
 * illegal or guard-rejected event is refused with {@code 409 Conflict}, and
 * {@code GET /{id}/transitions} advertises the events legal from the current
 * state.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
class ShipmentFT {

    /** The base path the {@code Shipment} entity is exposed at. */
    private static final String PATH = "/api/shipments";

    /** A sample shipment reference. */
    private static final String REFERENCE = "SHP-1";

    /** The JSON pointer to the body's status field. */
    private static final String STATUS_FIELD = "$.status";

    /** The {@code submit} transition event. */
    private static final String SUBMIT = "submit";

    /** The {@code ship} transition event. */
    private static final String SHIP = "ship";

    /** How many callers race for the same transition. */
    private static final int CALLERS = 8;

    /** The {@code cancel} transition event. */
    private static final String CANCEL = "cancel";

    /** The randomly assigned reactive server port. */
    @LocalServerPort
    private int port;

    /** Mints the bearer token every request needs: one @Secured entity locks the whole application. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** Reads the history rows directly. */
    @Autowired
    private DatabaseClient database;

    /** The reactive HTTP test client bound to the running server. */
    private WebTestClient webTestClient;

    @BeforeEach
    void bindClient() {

        webTestClient = AuthenticatedWebTestClients.boundTo(port, jwtTestFactory);
    }

    @Test
    void shouldDriveSubmitThenShipWhenPaid() {

        final ShipmentView created = create(REFERENCE, true);

        drive(created.id(), SUBMIT).expectStatus().isOk().expectBody().jsonPath(STATUS_FIELD).isEqualTo("SUBMITTED");
        drive(created.id(), SHIP).expectStatus().isOk().expectBody().jsonPath(STATUS_FIELD).isEqualTo("SHIPPED");
    }

    @Test
    void shouldRejectShipWhenNotPaid() {

        final ShipmentView created = create("SHP-UNPAID", false);

        drive(created.id(), SUBMIT).expectStatus().isOk();
        drive(created.id(), SHIP).expectStatus().isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void shouldRejectIllegalEventFromCurrentState() {

        final ShipmentView created = create("SHP-ILLEGAL", true);

        drive(created.id(), SHIP).expectStatus().isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void shouldDriveTypeLevelCancelFromDraft() {

        final ShipmentView created = create("SHP-CANCEL", true);

        drive(created.id(), CANCEL).expectStatus().isOk().expectBody().jsonPath(STATUS_FIELD).isEqualTo("CANCELLED");
    }

    @Test
    void shouldListLegalTransitionsForCurrentState() {

        final ShipmentView created = create("SHP-LIST", true);

        webTestClient.get()
            .uri(PATH + "/" + created.id() + "/transitions")
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(String.class)
            .value(body -> assertThat(body).contains(SUBMIT).contains(CANCEL).doesNotContain(SHIP));
    }

    @Test
    void shouldLetExactlyOneOfManyConcurrentCallersDriveTheSameTransition() {

        final ShipmentView created = create("SHP-RACE", true);

        final List<Integer> statuses = java.util.stream.IntStream.range(0, CALLERS)
            .parallel()
            .mapToObj(caller -> drive(created.id(), SUBMIT).returnResult(String.class).getStatus().value())
            .toList();

        assertThat(statuses).filteredOn(status -> status == HttpStatus.OK.value()).hasSize(1);
        assertThat(statuses).filteredOn(status -> status == HttpStatus.CONFLICT.value()).hasSize(CALLERS - 1);
        assertThat(historyRows(created.id())).isEqualTo(1L);
    }

    @Test
    void shouldAppendOneHistoryRowPerCommittedTransitionWithoutJdbcTemplate() {

        final ShipmentView created = create("SHP-HISTORY", true);

        drive(created.id(), SUBMIT).expectStatus().isOk();
        drive(created.id(), SHIP).expectStatus().isOk();

        assertThat(historyRows(created.id())).isEqualTo(2L);
    }

    @Test
    void shouldLeaveNoHistoryRowForRefusedTransition() {

        final ShipmentView created = create("SHP-NO-HISTORY", false);

        drive(created.id(), SUBMIT).expectStatus().isOk();
        drive(created.id(), SHIP).expectStatus().isEqualTo(HttpStatus.CONFLICT);

        assertThat(historyRows(created.id())).isEqualTo(1L);
    }

    private Long historyRows(final UUID id) {

        return database.sql("SELECT COUNT(*) FROM transition_history WHERE entity_id = :id")
            .bind("id", id.toString())
            .map(row -> row.get(0, Long.class))
            .one()
            .block();
    }

    private WebTestClient.ResponseSpec drive(final UUID id, final String event) {

        return webTestClient.post().uri(PATH + "/" + id + "/" + event).exchange();
    }

    private ShipmentView create(final String reference, final boolean paid) {

        return webTestClient.post()
            .uri(PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(new ShipmentView(null, reference, "DRAFT", paid))
            .exchange()
            .expectStatus()
            .isCreated()
            .expectBody(ShipmentView.class)
            .returnResult()
            .getResponseBody();
    }

    /**
     * Minimal view of a {@code Shipment} response body for serialization in
     * the test client.
     *
     * @param id        The shipment id (absent on create requests).
     * @param reference The shipment reference.
     * @param status    The lifecycle state.
     * @param paid      Whether the shipment is paid.
     */
    private record ShipmentView(@Nullable UUID id, @Nullable String reference, @Nullable String status, boolean paid) {}
}

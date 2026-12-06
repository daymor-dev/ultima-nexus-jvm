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

import java.util.UUID;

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
 * End-to-end functional test for a read-only reactive state machine: a {@code Waybill} declares only
 * {@code FIND_BY_ID} and {@code FIND_ALL}, compiles, serves its reads and its transitions, and exposes no
 * write route.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
class WaybillFT {

    /** The base path the {@code Waybill} entity is exposed at. */
    private static final String PATH = "/api/waybills";

    /** The approved state. */
    private static final String APPROVED = "APPROVED";

    /** The initial state. */
    private static final String DRAFT = "DRAFT";

    /** The approve drive route suffix. */
    private static final String APPROVE = "/approve";

    /** The JSON pointer to the body's status field. */
    private static final String STATUS_FIELD = "$.status";

    /** The randomly assigned reactive server port. */
    @LocalServerPort
    private int port;

    /** Mints the bearer token every request needs. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** Files waybills directly: the stack has no create route. */
    @Autowired
    private DatabaseClient database;

    /** The reactive HTTP test client bound to the running server. */
    private WebTestClient webTestClient;

    @BeforeEach
    void bindClient() {

        webTestClient = AuthenticatedWebTestClients.boundTo(port, jwtTestFactory);
    }

    @Test
    void shouldReadFiledWaybillById() {

        final UUID id = file("WB-READ");

        webTestClient.get()
            .uri(PATH + "/" + id)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(STATUS_FIELD)
            .isEqualTo(DRAFT);
    }

    @Test
    void shouldDriveTransitionOnReadOnlyStack() {

        final UUID id = file("WB-APPROVE");

        webTestClient.post()
            .uri(PATH + "/" + id + APPROVE)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(STATUS_FIELD)
            .isEqualTo(APPROVED);
        webTestClient.get().uri(PATH + "/" + id).exchange().expectBody().jsonPath(STATUS_FIELD).isEqualTo(APPROVED);
    }

    @Test
    void shouldRefuseAnIllegalTransition() {

        final UUID id = file("WB-TWICE");

        webTestClient.post().uri(PATH + "/" + id + APPROVE).exchange().expectStatus().isOk();
        webTestClient.post().uri(PATH + "/" + id + APPROVE).exchange().expectStatus().isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void shouldRunTheApprovalHandlerAndWriteHistoryInTheTransitionsTransaction() {

        final UUID id = file("WB-HANDLED");

        webTestClient.post().uri(PATH + "/" + id + APPROVE).exchange().expectStatus().isOk();

        assertThat(approvals(id)).isEqualTo(1L);
        assertThat(historyRows(id)).isEqualTo(1L);
    }

    @Test
    void shouldRollBackTheTransitionAndLeaveNoHistoryRowWhenTheHandlerFails() {

        final UUID id = file("WB-FAIL-1");

        webTestClient.post().uri(PATH + "/" + id + APPROVE).exchange().expectStatus().is5xxServerError();

        webTestClient.get().uri(PATH + "/" + id).exchange().expectBody().jsonPath(STATUS_FIELD).isEqualTo(DRAFT);
        assertThat(approvals(id)).isZero();
        assertThat(historyRows(id)).isZero();
    }

    @Test
    void shouldKeepAnInternalTransitionOffTheWire() {

        final UUID id = file("WB-INTERNAL");

        webTestClient.post().uri(PATH + "/" + id + "/reject").exchange().expectStatus().is4xxClientError();
        webTestClient.get()
            .uri(PATH + "/" + id + "/transitions")
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(String.class)
            .value(body -> assertThat(body).contains("approve").doesNotContain("reject"));
        webTestClient.get().uri(PATH + "/" + id).exchange().expectBody().jsonPath(STATUS_FIELD).isEqualTo(DRAFT);
    }

    @Test
    void shouldExposeNoCreateRoute() {

        webTestClient.post()
            .uri(PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue("{\"reference\":\"WB-NEW\"}")
            .exchange()
            .expectStatus()
            .is4xxClientError();
    }

    @Test
    void shouldExposeNoReplaceRoute() {

        final UUID id = file("WB-PUT");

        webTestClient.put()
            .uri(PATH + "/" + id)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue("{\"reference\":\"WB-CHANGED\"}")
            .exchange()
            .expectStatus()
            .is4xxClientError();
    }

    private Long historyRows(final UUID id) {

        return count("SELECT COUNT(*) FROM transition_history WHERE entity_id = :id", id.toString());
    }

    private Long approvals(final UUID id) {

        return count("SELECT COUNT(*) FROM waybill_approval WHERE waybill_id = :id", id);
    }

    private Long count(final String sql, final Object key) {

        return database.sql(sql).bind("id", key).map(row -> row.get(0, Long.class)).one().block();
    }

    private UUID file(final String reference) {

        final UUID id = UUID.randomUUID();
        database.sql("INSERT INTO waybill (id, reference, status) VALUES (:id, :reference, 'DRAFT')")
            .bind("id", id)
            .bind("reference", reference)
            .then()
            .block();
        return id;
    }
}

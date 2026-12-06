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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.AuthenticatedFtTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test that a restore of a soft-deleted, versioned {@link SupportTicket} evaluates the
 * conditional headers (RFC 9110 section 13.1) exactly as a delete does: an {@code If-Match} naming a version the
 * ticket never held answers {@code 412 Precondition Failed} and leaves the ticket in the trash, and a restore that
 * names no precondition still brings it back.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import({
    PostgresContainerTestConfig.class, AuthenticatedFtTestConfig.class
})
@ActiveProfiles("test")
class SupportTicketConditionalRestoreFT {

    /** HTTP base path for the generated controller. */
    private static final String TICKETS_PATH = "/api/support-tickets";

    /** Single-resource path template. */
    private static final String BY_ID = TICKETS_PATH + "/{id}";

    /** Restore path template. */
    private static final String RESTORE = BY_ID + "/restore";

    /** An If-Match tag naming a version this ticket never held. */
    private static final String UNHELD_TAG = "\"999\"";

    /** The body type of a JSON object. */
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT
        = new ParameterizedTypeReference<>() {

        };

    /** The injected web client. */
    @Autowired
    private RestTestClient client;

    @Test
    void shouldRefuseRestoreAndKeepTicketDeletedWhenIfMatchIsStale() {

        final String id = createDeletedTicket();

        client.post()
            .uri(RESTORE, id)
            .header(HttpHeaders.IF_MATCH, UNHELD_TAG)
            .exchange()
            .expectStatus()
            .isEqualTo(HttpStatus.PRECONDITION_FAILED);

        client.get().uri(BY_ID, id).exchange().expectStatus().isNotFound();
    }

    @Test
    void shouldRestoreWhenNoPreconditionIsNamed() {

        final String id = createDeletedTicket();

        client.post().uri(RESTORE, id).exchange().expectStatus().isNoContent();

        client.get().uri(BY_ID, id).exchange().expectStatus().isOk();
    }

    private String createDeletedTicket() {

        final Map<String,
            Object> created = client.post()
                .uri(TICKETS_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("subject", "ticket-" + UUID.randomUUID()))
                .exchange()
                .expectStatus()
                .isCreated()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(created).as("a created ticket answers its representation").isNotNull();
        final String id = String.valueOf(created.get("id"));

        client.delete().uri(BY_ID, id).exchange().expectStatus().isNoContent();

        return id;
    }
}

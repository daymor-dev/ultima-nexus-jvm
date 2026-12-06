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

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.awaitility.Awaitility;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test proving a reactive {@code @History} entity
 * actually records revisions.
 *
 * <p>
 * This test exists because a reactive audit trail's failure mode is silent:
 * the revision is appended after the reactive write commits, so a broken
 * recording path leaves every CRUD test green while nothing is written to the
 * trail. It therefore asserts the recorded revisions themselves — that a
 * create and an update each left exactly one revision, that the trail is
 * returned newest first, and that the first revision still holds the balance
 * the entity was created with after the second overwrites it.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
class VoucherHistoryFT {

    /** The base path the {@code Voucher} entity is exposed at. */
    private static final String PATH = "/api/vouchers";

    /** The initial balance a voucher is created with. */
    private static final BigDecimal INITIAL_BALANCE = new BigDecimal("10.00");

    /** The balance the voucher is updated to. */
    private static final BigDecimal UPDATED_BALANCE = new BigDecimal("25.00");

    /** The business code the probed voucher carries. */
    private static final String CODE = "VCH-1";

    /** How long the trail may take to catch up with the committed writes. */
    private static final Duration TRAIL_TIMEOUT = Duration.ofSeconds(10);

    /** The number of revisions a create-then-update leaves. */
    private static final int EXPECTED_REVISIONS = 2;

    /** The randomly assigned reactive server port. */
    @LocalServerPort
    private int port;

    /** Mints the bearer token every request needs: one @Secured entity locks the whole application. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    @Test
    void shouldRecordOneRevisionPerCommittedReactiveWrite() {

        final WebTestClient client = AuthenticatedWebTestClients.boundTo(port, jwtTestFactory);
        final UUID id = create(client, CODE);

        try {

            update(client, id);

            Awaitility.await().atMost(TRAIL_TIMEOUT).untilAsserted(() -> {

                final List<Map<String, Object>> trail = readTrail(client, id);
                assertThat(trail).as("a create and an update each record one revision").hasSize(EXPECTED_REVISIONS);
                assertThat(trail.get(0).get("revision")).as("newest revision first").isEqualTo(EXPECTED_REVISIONS);
                assertThat(trail.get(0).get("kind")).isEqualTo("UPDATED");
                assertThat(revisionBalance(trail.get(1))).as("the first revision keeps the created balance")
                    .isEqualByComparingTo(INITIAL_BALANCE);
            });
        } finally {

            // The context is shared with the generated VoucherFT, whose cursor and count
            // assertions are computed from the rows IT seeds — a row left behind here shifts
            // them in whichever test happens to run later.
            delete(client, id);
        }
    }

    private UUID create(final WebTestClient client, final String code) {

        final VoucherView created = client.post()
            .uri(PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(new VoucherView(null, code, INITIAL_BALANCE))
            .exchange()
            .expectStatus()
            .isCreated()
            .expectBody(VoucherView.class)
            .returnResult()
            .getResponseBody();
        assertThat(created).isNotNull();
        assertThat(created.id()).isNotNull();
        return created.id();
    }

    private void update(final WebTestClient client, final UUID id) {

        client.put()
            .uri(PATH + "/" + id)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(new VoucherView(id, CODE, UPDATED_BALANCE))
            .exchange()
            .expectStatus()
            .isOk();
    }

    private void delete(final WebTestClient client, final UUID id) {

        client.delete().uri(PATH + "/" + id).exchange().expectStatus().isNoContent();
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> readTrail(final WebTestClient client, final UUID id) {

        return client.get()
            .uri(PATH + "/" + id + "/history")
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(List.class)
            .returnResult()
            .getResponseBody();
    }

    @SuppressWarnings("unchecked")
    private static BigDecimal revisionBalance(final Map<String, Object> revision) {

        final Map<String, Object> state = (Map<String, Object>) revision.get("state");
        return new BigDecimal(String.valueOf(state.get("balance")));
    }

    /**
     * Minimal view of a {@code Voucher} response body for serialization in the
     * test client.
     *
     * @param id      The voucher id (absent on create requests).
     * @param code    The voucher code.
     * @param balance The voucher balance.
     */
    private record VoucherView(@Nullable UUID id, @Nullable String code, @Nullable BigDecimal balance) {}
}

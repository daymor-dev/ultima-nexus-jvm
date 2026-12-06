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
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Functional test of the voucher redemption, which spends a balance through the
 * generated service's compare-and-set write.
 *
 * <p>
 * The concurrent case is the point: several redemptions of the whole balance
 * arrive together, every one of them reads the full balance, and exactly one may
 * spend it. Shares {@link VoucherHistoryFT}'s configuration, so both run in one
 * context, and removes every voucher it creates.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
class VoucherRedemptionFT {

    /** The voucher resource. */
    private static final String PATH = "/api/vouchers";

    /** The redemptions of a voucher, under its path. */
    private static final String REDEMPTIONS = "/redemptions";

    /** The relabelling of a voucher, under its path. */
    private static final String RELABEL_PATH = "/relabel";

    /** The code a relabel replaces. */
    private static final String OLD_CODE = "VCH-OLD";

    /** The code a relabel writes. */
    private static final String NEW_CODE = "VCH-NEW";

    /** What a new voucher holds. */
    private static final BigDecimal BALANCE = new BigDecimal("10.00");

    /** What one redemption spends. */
    private static final BigDecimal PART = new BigDecimal("4.00");

    /** How many redemptions race for the balance. */
    private static final int RACERS = 8;

    /** The port the application under test listens on. */
    @LocalServerPort
    private int port;

    /** Signs the bearer tokens the requests carry. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    @Test
    void shouldSpendAmountFromBalanceWhenCovered() {

        final WebTestClient client = AuthenticatedWebTestClients.boundTo(port, jwtTestFactory);
        final UUID id = create(client, "VCH-SPEND");

        try {

            final VoucherView redeemed = client.post()
                .uri(voucherPath(id) + REDEMPTIONS)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(new Redemption(PART))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(VoucherView.class)
                .returnResult()
                .getResponseBody();

            assertThat(redeemed).isNotNull();
            assertThat(redeemed.balance()).isEqualByComparingTo(BALANCE.subtract(PART));
        } finally {

            delete(client, id);
        }
    }

    @Test
    void shouldRefuseRedemptionAboveBalance() {

        final WebTestClient client = AuthenticatedWebTestClients.boundTo(port, jwtTestFactory);
        final UUID id = create(client, "VCH-OVER");

        try {

            assertThat(redeem(client, id, BALANCE.add(PART))).isEqualTo(HttpStatus.CONFLICT);
            assertThat(balanceOf(client, id)).as("a refused redemption spends nothing").isEqualByComparingTo(BALANCE);
        } finally {

            delete(client, id);
        }
    }

    @Test
    void shouldLetExactlyOneConcurrentRedemptionSpendTheSameBalance() {

        final WebTestClient client = AuthenticatedWebTestClients.boundTo(port, jwtTestFactory);
        final UUID id = create(client, "VCH-RACE");

        try {

            final List<HttpStatusCode> answers = Flux.range(0, RACERS)
                .parallel(RACERS)
                .runOn(Schedulers.boundedElastic())
                .map(racer -> redeem(client, id, BALANCE))
                .sequential()
                .collectList()
                .block();

            assertThat(answers).as("every racer read the full balance, and exactly one may spend it")
                .containsOnlyOnce(HttpStatus.OK)
                .hasSize(RACERS);
            assertThat(balanceOf(client, id)).as("the balance was spent once, not several times")
                .isEqualByComparingTo(BigDecimal.ZERO);
        } finally {

            delete(client, id);
        }
    }

    @Test
    void shouldChangeOnlyTheCodeWhenRelabelling() {

        final WebTestClient client = AuthenticatedWebTestClients.boundTo(port, jwtTestFactory);
        final UUID id = create(client, OLD_CODE);

        try {

            final VoucherView relabelled = relabel(client, id, NEW_CODE).expectStatus()
                .isOk()
                .expectBody(VoucherView.class)
                .returnResult()
                .getResponseBody();

            assertThat(relabelled).isNotNull();
            assertThat(relabelled.code()).isEqualTo(NEW_CODE);
            assertThat(relabelled.balance()).as("the row as stored, balance included").isEqualByComparingTo(BALANCE);
        } finally {

            delete(client, id);
        }
    }

    @Test
    void shouldKeepSpentBalanceWhenRelabelRunsAfterRedemption() {

        final WebTestClient client = AuthenticatedWebTestClients.boundTo(port, jwtTestFactory);
        final UUID id = create(client, "VCH-LOST");

        try {

            // The caller of a full replacement would have read the voucher before the redemption and written
            // the old balance back; the relabel carries no balance, so there is nothing to lose.
            assertThat(redeem(client, id, PART)).isEqualTo(HttpStatus.OK);
            relabel(client, id, "VCH-KEPT").expectStatus().isOk();

            assertThat(balanceOf(client, id)).as("the spent balance survives the relabel")
                .isEqualByComparingTo(BALANCE.subtract(PART));
        } finally {

            delete(client, id);
        }
    }

    @Test
    void shouldAnswerNotFoundWhenRelabellingMissingVoucher() {

        final WebTestClient client = AuthenticatedWebTestClients.boundTo(port, jwtTestFactory);

        relabel(client, UUID.randomUUID(), "VCH-NONE").expectStatus().isNotFound();
    }

    @Test
    void shouldKeepEverySpentEuroWhenRelabelsRaceWithRedemptions() {

        final WebTestClient client = AuthenticatedWebTestClients.boundTo(port, jwtTestFactory);
        final UUID id = create(client, "VCH-MIX");

        try {

            final List<Outcome> outcomes = Flux.range(0, RACERS)
                .parallel(RACERS)
                .runOn(Schedulers.boundedElastic())
                .map(racer -> race(client, id, racer))
                .sequential()
                .collectList()
                .block();

            assertThat(outcomes).as("a relabel is answered 200 whatever the redemptions do")
                .filteredOn(outcome -> !outcome.redemption())
                .extracting(Outcome::status)
                .containsOnly(HttpStatus.OK);
            final long spent = outcomes.stream()
                .filter(outcome -> outcome.redemption() && outcome.status().is2xxSuccessful())
                .count();
            assertThat(balanceOf(client, id))
                .as("every redemption answered 200 spent its euro, and no relabel undid one")
                .isEqualByComparingTo(BALANCE.subtract(BigDecimal.valueOf(spent)));
        } finally {

            delete(client, id);
        }
    }

    private static Outcome race(final WebTestClient client, final UUID id, final int racer) {

        if (racer % 2 == 0) {

            return new Outcome(true, redeem(client, id, BigDecimal.ONE));
        }
        return new Outcome(false, relabel(client, id, "VCH-" + racer).returnResult(Void.class).getStatus());
    }

    private static WebTestClient.ResponseSpec relabel(final WebTestClient client, final UUID id, final String code) {

        return client.post()
            .uri(voucherPath(id) + RELABEL_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(new Relabel(code))
            .exchange();
    }

    private static HttpStatusCode redeem(final WebTestClient client, final UUID id, final BigDecimal amount) {

        return client.post()
            .uri(voucherPath(id) + REDEMPTIONS)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(new Redemption(amount))
            .exchange()
            .returnResult(Void.class)
            .getStatus();
    }

    private static UUID create(final WebTestClient client, final String code) {

        final VoucherView created = client.post()
            .uri(PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(new VoucherView(null, code, BALANCE))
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

    private static @Nullable BigDecimal balanceOf(final WebTestClient client, final UUID id) {

        final VoucherView stored = client.get()
            .uri(voucherPath(id))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(VoucherView.class)
            .returnResult()
            .getResponseBody();
        assertThat(stored).isNotNull();

        return stored.balance();
    }

    private static String voucherPath(final UUID id) {

        return PATH + "/" + id;
    }

    private static void delete(final WebTestClient client, final UUID id) {

        client.delete().uri(voucherPath(id)).exchange().expectStatus().isNoContent();
    }

    /**
     * The redemption request body.
     *
     * @param amount the amount to spend.
     */
    private record Redemption(BigDecimal amount) {}

    /**
     * The relabel request body.
     *
     * @param code the new voucher code.
     */
    private record Relabel(String code) {}

    /**
     * What one racer was answered.
     *
     * @param redemption whether the racer redeemed, rather than relabelled.
     * @param status     the answer.
     */
    private record Outcome(boolean redemption, HttpStatusCode status) {}

    /**
     * The voucher as the API renders it.
     *
     * @param id      the identifier.
     * @param code    the voucher code.
     * @param balance the remaining balance.
     */
    private record VoucherView(@Nullable UUID id, @Nullable String code, @Nullable BigDecimal balance) {}
}

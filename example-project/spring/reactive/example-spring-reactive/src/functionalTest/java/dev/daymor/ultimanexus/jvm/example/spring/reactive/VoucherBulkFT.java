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
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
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
 * Proves {@code @Bulk(SAVE_ALL)} on the reactive stack answers the wire contract the blocking stack does: the
 * names a client sent are echoed, a refused item is reported in its own slot while the rest are stored, an
 * all-or-nothing request stores nothing, a blank field is refused naming the item it is on, and a request over
 * the item cap is refused whole.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
class VoucherBulkFT {

    /** The request key of the client names. */
    private static final String CLIENT_IDS = "clientIds";

    /** The first client name. */
    private static final String OFFLINE_1 = "offline-1";

    /** The second client name. */
    private static final String OFFLINE_2 = "offline-2";

    /** The JSON path of the first outcome's client name. */
    private static final String FIRST_CLIENT_ID = "$.outcomes[0].clientId";

    /** The status of a created item. */
    private static final String CREATED = "CREATED";

    /** The code prefix of the voucher that is refused. */
    private static final String BAD_PREFIX = "bulk-bad";

    /** The query listing every stored voucher. */
    private static final String LIST_ALL = "?size=200";

    /** The length of the random suffix that keeps codes unique. */
    private static final int SUFFIX_LENGTH = 8;

    /** The generated collection endpoint. */
    private static final String VOUCHERS = "/api/vouchers";

    /** The body-driven bulk endpoint. */
    private static final String BULK = VOUCHERS + "/bulk";

    /** The request key of a voucher's code. */
    private static final String CODE = "code";

    /** The request key of a voucher's balance. */
    private static final String BALANCE = "balance";

    /** The envelope key holding the items. */
    private static final String ITEMS = "items";

    /** A balance the table's check allows. */
    private static final int POSITIVE_BALANCE = 5;

    /** A balance the table's check refuses. */
    private static final int NEGATIVE_BALANCE = -1;

    /** The status a partially successful bulk request answers. */
    private static final int MULTI_STATUS = 207;

    /** The status of an item the store refused. */
    private static final String FAILED = "FAILED";

    /** The JSON path of the first outcome's status. */
    private static final String FIRST_STATUS = "$.outcomes[0].status";

    /** The JSON path of the second outcome's status. */
    private static final String SECOND_STATUS = "$.outcomes[1].status";

    /** The JSON path of every stored code in a page. */
    private static final String EVERY_CODE = "$..code";

    /** The default item cap of one request. */
    private static final int DEFAULT_CAP = 100;

    /** The randomly assigned reactive server port. */
    @LocalServerPort
    private int port;

    /** Mints the bearer token every request needs. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** The reactive HTTP test client bound to the running server. */
    private WebTestClient webTestClient;

    @BeforeEach
    void bindClient() {

        webTestClient = AuthenticatedWebTestClients.boundTo(port, jwtTestFactory);
    }

    @Test
    void shouldCreateEveryItemAndEchoTheNamesSent() {

        final String first = unique("bulk-a");
        final String second = unique("bulk-b");

        webTestClient.post()
            .uri(BULK)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(ITEMS, List.of(voucher(first, POSITIVE_BALANCE), voucher(second, POSITIVE_BALANCE)),
                CLIENT_IDS, List.of(OFFLINE_1, OFFLINE_2)))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.successCount")
            .isEqualTo(2)
            .jsonPath(FIRST_CLIENT_ID)
            .isEqualTo(OFFLINE_1)
            .jsonPath(FIRST_STATUS)
            .isEqualTo(CREATED)
            .jsonPath("$.outcomes[0].item.code")
            .isEqualTo(first)
            .jsonPath("$.outcomes[0].item.id")
            .isNotEmpty()
            .jsonPath("$.outcomes[1].clientId")
            .isEqualTo(OFFLINE_2)
            .jsonPath("$.outcomes[1].item.code")
            .isEqualTo(second);
    }

    @Test
    void shouldReportTheRefusedItemInItsOwnSlotAndKeepTheRest() {

        final String kept = unique("bulk-kept");

        webTestClient.post()
            .uri(BULK)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(ITEMS,
                List.of(voucher(unique("bulk-refused"), NEGATIVE_BALANCE), voucher(kept, POSITIVE_BALANCE)), CLIENT_IDS,
                List.of("bad", "good")))
            .exchange()
            .expectStatus()
            .isEqualTo(MULTI_STATUS)
            .expectBody()
            .jsonPath(FIRST_STATUS)
            .isEqualTo(FAILED)
            .jsonPath(FIRST_CLIENT_ID)
            .isEqualTo("bad")
            .jsonPath("$.outcomes[0].error.status")
            .isNotEmpty()
            .jsonPath(SECOND_STATUS)
            .isEqualTo(CREATED)
            .jsonPath("$.failureCount")
            .isEqualTo(1);

        assertStored(kept);
    }

    @Test
    void shouldStoreNothingWhenTheRequestIsAllOrNothingAndAnItemIsRefused() {

        final String rolledBack = unique("bulk-rolled-back");

        webTestClient.post()
            .uri(BULK)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(ITEMS,
                List.of(voucher(rolledBack, POSITIVE_BALANCE), voucher(unique(BAD_PREFIX), NEGATIVE_BALANCE)),
                "strategyOverride", "ALL_OR_NOTHING"))
            .exchange()
            .expectStatus()
            .isEqualTo(MULTI_STATUS)
            .expectBody()
            .jsonPath(FIRST_STATUS)
            .isEqualTo("SKIPPED")
            .jsonPath(SECOND_STATUS)
            .isEqualTo(FAILED);

        assertNotStored(rolledBack);
    }

    @Test
    void shouldRefuseTheWholeRequestWhenStrictHandlingFindsRefusedItem() {

        final String rolledBack = unique("bulk-strict");

        webTestClient.post()
            .uri(BULK)
            .contentType(MediaType.APPLICATION_JSON)
            .header("Prefer", "handling=strict")
            .bodyValue(Map.of(ITEMS,
                List.of(voucher(rolledBack, POSITIVE_BALANCE), voucher(unique(BAD_PREFIX), NEGATIVE_BALANCE))))
            .exchange()
            .expectStatus()
            .isBadRequest();

        assertNotStored(rolledBack);
    }

    @Test
    void shouldRefuseBlankFieldNamingTheItemAndStoreNothing() {

        final String valid = unique("bulk-valid");

        webTestClient.post()
            .uri(BULK)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(ITEMS, List.of(voucher(valid, POSITIVE_BALANCE), voucher(" ", POSITIVE_BALANCE))))
            .exchange()
            .expectStatus()
            .isBadRequest()
            .expectBody()
            .jsonPath("$.errors[0].field")
            .isEqualTo("items[1].code");

        assertNotStored(valid);
    }

    @Test
    void shouldRefuseRequestOverTheItemCap() {

        final List<Map<String, Object>> tooMany = IntStream.rangeClosed(0, DEFAULT_CAP)
            .mapToObj(index -> voucher(unique("bulk-cap-" + index), POSITIVE_BALANCE))
            .toList();

        webTestClient.post()
            .uri(BULK)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(ITEMS, tooMany))
            .exchange()
            .expectStatus()
            .isBadRequest();
    }

    private void assertStored(final String code) {

        webTestClient.get()
            .uri(VOUCHERS + LIST_ALL)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(EVERY_CODE)
            .value(codes -> assertThat(((List<?>) codes).contains(code)).isTrue());
    }

    private void assertNotStored(final String code) {

        webTestClient.get()
            .uri(VOUCHERS + LIST_ALL)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(EVERY_CODE)
            .value(codes -> assertThat(((List<?>) codes).contains(code)).isFalse());
    }

    private static Map<String, Object> voucher(final String code, final int balance) {

        return Map.of(CODE, code, BALANCE, balance);
    }

    private static String unique(final String prefix) {

        return prefix + '-' + UUID.randomUUID().toString().substring(0, SUFFIX_LENGTH);
    }
}

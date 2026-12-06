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

package dev.daymor.ultimanexus.jvm.example.spring.performance;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

/**
 * Proves a reactive {@code @Bulk(SAVE_ALL)} request binds each item of the body to the entity's request type when
 * the application serialises through DSL-JSON: the items are created and reported with the values and the to-one
 * reference they named, rather than failing because the generic item type was lost when the body was read.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerTestConfig.class)
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
class QuoteBulkFT {

    /** The instrument collection endpoint. */
    private static final String INSTRUMENTS = "/api/instruments";

    /** The body-driven bulk endpoint. */
    private static final String BULK = "/api/quotes/bulk";

    /** The key of a name or a symbol-bearing field. */
    private static final String SYMBOL = "symbol";

    /** The first quote's symbol. */
    private static final String FIRST_SYMBOL = "BLK1";

    /** The second quote's symbol. */
    private static final String SECOND_SYMBOL = "BLK2";

    /** The first quote's price. */
    private static final BigDecimal FIRST_PRICE = new BigDecimal("10.5");

    /** The second quote's price. */
    private static final BigDecimal SECOND_PRICE = BigDecimal.valueOf(3);

    /** The key of a quote's price. */
    private static final String PRICE = "price";

    /** The server's port. */
    @LocalServerPort
    private int port;

    /** The client bound to the running server. */
    private WebTestClient webTestClient;

    @BeforeEach
    void bindClient() {

        webTestClient = WebTestClient.bindToServer().baseUrl("http://localhost:" + port).build();
    }

    @Test
    void shouldBindEveryItemToTheRequestTypeWhenTheBodyIsReadWithDslJson() {

        final String instrumentId = String.valueOf(webTestClient.post()
            .uri(INSTRUMENTS)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of("name", "Bulk instrument"))
            .exchange()
            .expectStatus()
            .is2xxSuccessful()
            .returnResult(Map.class)
            .getResponseBody()
            .blockFirst()
            .get("id"));

        webTestClient.post()
            .uri(BULK)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of("items",
                List.of(Map.of(SYMBOL, FIRST_SYMBOL, PRICE, FIRST_PRICE, "instrument", Map.of("id", instrumentId)),
                    Map.of(SYMBOL, SECOND_SYMBOL, PRICE, SECOND_PRICE))))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.successCount")
            .isEqualTo(2)
            .jsonPath("$.outcomes[0].item.symbol")
            .isEqualTo(FIRST_SYMBOL)
            .jsonPath("$.outcomes[1].item.symbol")
            .isEqualTo(SECOND_SYMBOL);
    }
}

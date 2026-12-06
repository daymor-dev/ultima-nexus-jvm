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

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves the reactive Idempotency-Key replay on the bulk route answers the wire contract the blocking stack does.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class VoucherBulkIdempotencyFT extends AbstractVoucherBulkFt {

    @Test
    void shouldReplayTheStoredResponseWhenTheSameKeyAndBodyAreSentAgain() {

        final String code = unique("idem-replay");
        final Map<String, Object> body = Map.of(ITEMS, List.of(Map.of(CODE, code, BALANCE, POSITIVE_BALANCE)));
        final String key = UUID.randomUUID().toString();

        final String firstId = client().post()
            .uri(BULK)
            .contentType(MediaType.APPLICATION_JSON)
            .header(IDEMPOTENCY_KEY, key)
            .bodyValue(body)
            .exchange()
            .expectStatus()
            .isOk()
            .expectHeader()
            .valueEquals(CACHE_CONTROL, NO_STORE)
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();
        final String replayed = client().post()
            .uri(BULK)
            .contentType(MediaType.APPLICATION_JSON)
            .header(IDEMPOTENCY_KEY, key)
            .bodyValue(body)
            .exchange()
            .expectStatus()
            .isOk()
            .expectHeader()
            .valueEquals(CACHE_CONTROL, NO_STORE)
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();

        assertThat(replayed).as("the same response, not a second create").isEqualTo(firstId);
        client().get()
            .uri(VOUCHERS + "?size=200")
            .exchange()
            .expectBody()
            .jsonPath("$.content[?(@.code=='" + code + "')]")
            .value(found -> assertThat((List<?>) found).hasSize(1));
    }

    @Test
    void shouldRefuseTheSameKeyWithDifferentBody() {

        final String key = UUID.randomUUID().toString();

        client().post()
            .uri(BULK)
            .contentType(MediaType.APPLICATION_JSON)
            .header(IDEMPOTENCY_KEY, key)
            .bodyValue(Map.of(ITEMS, List.of(Map.of(CODE, unique("idem-a"), BALANCE, POSITIVE_BALANCE))))
            .exchange()
            .expectStatus()
            .isOk();
        client().post()
            .uri(BULK)
            .contentType(MediaType.APPLICATION_JSON)
            .header(IDEMPOTENCY_KEY, key)
            .bodyValue(Map.of(ITEMS, List.of(Map.of(CODE, unique("idem-b"), BALANCE, POSITIVE_BALANCE))))
            .exchange()
            .expectStatus()
            .isEqualTo(UNPROCESSABLE);
    }

    @Test
    void shouldNotRememberRefusedRequestSoItCanBeRetried() {

        final String key = UUID.randomUUID().toString();
        final Map<String, Object> over = Map.of(ITEMS,
            IntStream.rangeClosed(0, DEFAULT_CAP)
                .mapToObj(index -> voucher(UUID.randomUUID().toString(), unique("idem-cap-" + index), POSITIVE_BALANCE))
                .toList());

        for (int attempt = 0; attempt < 2; attempt++) {

            client().put()
                .uri(BULK)
                .contentType(MediaType.APPLICATION_JSON)
                .header(IDEMPOTENCY_KEY, key)
                .bodyValue(over)
                .exchange()
                .expectStatus()
                .isBadRequest();
        }
    }
}

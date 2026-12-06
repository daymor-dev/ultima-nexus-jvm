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
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves the reactive bulk patch and delete answers the wire contract the blocking stack does.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class VoucherBulkPatchDeleteFT extends AbstractVoucherBulkFt {

    @Test
    void shouldPatchEveryTargetAndEchoTheNamesSent() {

        final String first = created(unique("patch-a"));
        final String second = created(unique("patch-b"));
        final String patched = unique("patched-a");

        client().patch()
            .uri(BULK)
            .contentType(MERGE_PATCH)
            .bodyValue(Map.of(ITEMS,
                List.of(Map.of(ID, first, PATCH, Map.of(CODE, patched)),
                    Map.of(ID, second, PATCH, Map.of(BALANCE, PATCHED_BALANCE))),
                CLIENT_IDS, List.of("p1", "p2")))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(FIRST_CLIENT_ID)
            .isEqualTo("p1")
            .jsonPath(FIRST_STATUS)
            .isEqualTo(UPDATED)
            .jsonPath(FIRST_CODE)
            .isEqualTo(patched)
            .jsonPath(SECOND_STATUS)
            .isEqualTo(UPDATED);

        assertThat(codeOf(first)).isEqualTo(patched);
    }

    @Test
    void shouldReportPatchOfUnknownRowAsNotFoundInItsOwnSlot() {

        final String kept = created(unique("patch-kept"));
        final String patched = unique("patch-kept-new");

        client().patch()
            .uri(BULK)
            .contentType(MERGE_PATCH)
            .bodyValue(Map.of(ITEMS,
                List.of(Map.of(ID, UUID.randomUUID().toString(), PATCH, Map.of(CODE, unique("patch-ghost"))),
                    Map.of(ID, kept, PATCH, Map.of(CODE, patched)))))
            .exchange()
            .expectStatus()
            .isEqualTo(MULTI_STATUS)
            .expectBody()
            .jsonPath(FIRST_STATUS)
            .isEqualTo(FAILED)
            .jsonPath(FIRST_ERROR_STATUS)
            .isEqualTo(NOT_FOUND)
            .jsonPath(SECOND_STATUS)
            .isEqualTo(UPDATED);

        assertThat(codeOf(kept)).isEqualTo(patched);
    }

    @Test
    void shouldRefusePatchWhoseIdentifierIsNotOfTheEntitysType() {

        client().patch()
            .uri(BULK)
            .contentType(MERGE_PATCH)
            .bodyValue(Map.of(ITEMS, List.of(Map.of(ID, "not-a-uuid", PATCH, Map.of(CODE, unique("patch-bad"))))))
            .exchange()
            .expectStatus()
            .isBadRequest();
    }

    @Test
    void shouldDeleteTheRowsThatAreThereAndSkipTheOnesThatAreNot() {

        final String present = created(unique("delete-present"));
        final String absent = UUID.randomUUID().toString();

        client().method(HttpMethod.DELETE)
            .uri(BULK)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(ITEMS, List.of(present, absent)))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(FIRST_STATUS)
            .isEqualTo("DELETED")
            .jsonPath(SECOND_STATUS)
            .isEqualTo(SKIPPED);

        client().get().uri(VOUCHER_BY_ID, present).exchange().expectStatus().isNotFound();
    }

    @Test
    void shouldRefuseTheDeleteOverTheItemCap() {

        final List<String> tooMany
            = IntStream.rangeClosed(0, DEFAULT_CAP).mapToObj(index -> UUID.randomUUID().toString()).toList();

        client().method(HttpMethod.DELETE)
            .uri(BULK)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(ITEMS, tooMany))
            .exchange()
            .expectStatus()
            .isBadRequest();
    }
}

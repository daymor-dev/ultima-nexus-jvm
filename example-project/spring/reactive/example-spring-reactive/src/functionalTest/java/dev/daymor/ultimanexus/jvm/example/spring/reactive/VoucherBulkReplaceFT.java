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
 * Proves the reactive bulk replace answers the wire contract the blocking stack does.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class VoucherBulkReplaceFT extends AbstractVoucherBulkFt {

    @Test
    void shouldReplaceEveryItemAndEchoTheNamesSent() {

        final String first = created(unique("replace-a"));
        final String second = created(unique("replace-b"));
        final String renamed = unique("replaced-a");

        client().put()
            .uri(BULK)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(ITEMS,
                List.of(voucher(first, renamed, POSITIVE_BALANCE),
                    voucher(second, unique("replaced-b"), POSITIVE_BALANCE)),
                CLIENT_IDS, List.of("one", "two")))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.successCount")
            .isEqualTo(2)
            .jsonPath(FIRST_CLIENT_ID)
            .isEqualTo("one")
            .jsonPath(FIRST_STATUS)
            .isEqualTo(UPDATED)
            .jsonPath(FIRST_CODE)
            .isEqualTo(renamed)
            .jsonPath("$.outcomes[1].clientId")
            .isEqualTo("two");

        assertThat(codeOf(first)).isEqualTo(renamed);
    }

    @Test
    void shouldReportTheRefusedReplaceInItsOwnSlotAndKeepTheRest() {

        final String refused = created(unique("replace-refused"));
        final String kept = created(unique("replace-kept"));
        final String renamed = unique("replace-renamed");

        client().put()
            .uri(BULK)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(ITEMS,
                List.of(voucher(refused, unique(REPLACE_BAD), NEGATIVE_BALANCE),
                    voucher(kept, renamed, POSITIVE_BALANCE))))
            .exchange()
            .expectStatus()
            .isEqualTo(MULTI_STATUS)
            .expectBody()
            .jsonPath(FIRST_STATUS)
            .isEqualTo(FAILED)
            .jsonPath(FIRST_ERROR_STATUS)
            .isNotEmpty()
            .jsonPath(SECOND_STATUS)
            .isEqualTo(UPDATED)
            .jsonPath("$.failureCount")
            .isEqualTo(1);

        assertThat(codeOf(kept)).isEqualTo(renamed);
    }

    @Test
    void shouldReportAnItemCarryingNoIdentifierAsFailedAlone() {

        final String kept = created(unique("replace-id-kept"));

        client().put()
            .uri(BULK)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(ITEMS,
                List.of(Map.of(CODE, unique("replace-anonymous"), BALANCE, POSITIVE_BALANCE),
                    voucher(kept, unique("replace-id-renamed"), POSITIVE_BALANCE))))
            .exchange()
            .expectStatus()
            .isEqualTo(MULTI_STATUS)
            .expectBody()
            .jsonPath(FIRST_STATUS)
            .isEqualTo(FAILED)
            .jsonPath(FIRST_ERROR_STATUS)
            .isEqualTo(BAD_REQUEST)
            .jsonPath(SECOND_STATUS)
            .isEqualTo(UPDATED);
    }

    @Test
    void shouldReportAnUnknownIdentifierAsNotFoundInItsOwnSlot() {

        client().put()
            .uri(BULK)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(ITEMS, List.of(voucher(UUID.randomUUID().toString(), unique("ghost"), POSITIVE_BALANCE))))
            .exchange()
            .expectStatus()
            .isEqualTo(MULTI_STATUS)
            .expectBody()
            .jsonPath(FIRST_STATUS)
            .isEqualTo(FAILED)
            .jsonPath(FIRST_ERROR_STATUS)
            .isEqualTo(NOT_FOUND);
    }

    @Test
    void shouldWriteNothingWhenTheReplaceIsAllOrNothingAndAnItemIsRefused() {

        final String untouched = unique("replace-untouched");
        final String first = created(untouched);
        final String second = created(unique("replace-second"));

        client().put()
            .uri(BULK)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(ITEMS,
                List.of(voucher(first, unique("replace-rolled-back"), POSITIVE_BALANCE),
                    voucher(second, unique(REPLACE_BAD), NEGATIVE_BALANCE)),
                "strategyOverride", "ALL_OR_NOTHING"))
            .exchange()
            .expectStatus()
            .isEqualTo(MULTI_STATUS)
            .expectBody()
            .jsonPath(FIRST_STATUS)
            .isEqualTo(SKIPPED)
            .jsonPath(SECOND_STATUS)
            .isEqualTo(FAILED);

        assertThat(codeOf(first)).isEqualTo(untouched);
    }

    @Test
    void shouldRefuseTheWholeReplaceWhenStrictHandlingFindsRefusedItem() {

        final String untouched = unique("replace-strict");
        final String first = created(untouched);

        client().put()
            .uri(BULK)
            .contentType(MediaType.APPLICATION_JSON)
            .header("Prefer", "handling=strict")
            .bodyValue(Map.of(ITEMS,
                List.of(voucher(first, unique("replace-strict-new"), POSITIVE_BALANCE),
                    voucher(created(unique("replace-strict-bad")), unique(REPLACE_BAD), NEGATIVE_BALANCE))))
            .exchange()
            .expectStatus()
            .isBadRequest();

        assertThat(codeOf(first)).isEqualTo(untouched);
    }

    @Test
    void shouldRefuseBlankFieldOfReplacementNamingTheItem() {

        final String id = created(unique("replace-blank"));

        client().put()
            .uri(BULK)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(ITEMS,
                List.of(voucher(id, unique("replace-ok"), POSITIVE_BALANCE), voucher(id, " ", POSITIVE_BALANCE))))
            .exchange()
            .expectStatus()
            .isBadRequest()
            .expectBody()
            .jsonPath("$.errors[0].field")
            .isEqualTo("items[1].code");
    }

    @Test
    void shouldRefuseTheReplaceOverTheItemCap() {

        final List<Map<String, Object>> tooMany = IntStream.rangeClosed(0, DEFAULT_CAP)
            .mapToObj(index -> voucher(UUID.randomUUID().toString(), unique("cap-" + index), POSITIVE_BALANCE))
            .toList();

        client().put()
            .uri(BULK)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(ITEMS, tooMany))
            .exchange()
            .expectStatus()
            .isBadRequest();
    }
}

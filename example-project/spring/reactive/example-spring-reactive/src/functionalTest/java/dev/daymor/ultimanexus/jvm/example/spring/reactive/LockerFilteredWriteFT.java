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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end contract of the reactive predicate-driven writes on the owned {@link Locker}: a filtered write
 * reaches only the caller's own rows, and a replacement stays the caller's.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class, CourierFixtures.class
})
class LockerFilteredWriteFT {

    /** The bulk path. */
    private static final String BULK = "/api/lockers/bulk";

    /** The collection path with the zone filter. */
    private static final String IN_ZONE = "/api/lockers?zoneEq={zone}";

    /** The path of one locker. */
    private static final String BY_ID = "/api/lockers/{id}";

    /** {@code affectedRows} of the aggregate answer. */
    private static final String AFFECTED = "$.affectedRows";

    /** JSON path of the label in an answer. */
    private static final String JSON_LABEL = "$.label";

    /** The label a patch writes. */
    private static final String PATCHED = "patched";

    /** The label a replacement carries. */
    private static final String REPLACED = "replaced";

    /** The prefix of the labels a test seeds. */
    private static final String LOCKER_PREFIX = "locker-";

    /** The label of the first seeded locker. */
    private static final String FIRST_LABEL = LOCKER_PREFIX + "0";

    /** {@code label} body field. */
    private static final String LABEL = "label";

    /** {@code zone} body field. */
    private static final String ZONE = "zone";

    /** The first courier. */
    private static final String ALICE = "locker-courier-alice";

    /** The second courier. */
    private static final String BOB = "locker-courier-bob";

    /** The merge patch media type. */
    private static final MediaType MERGE_PATCH = MediaType.parseMediaType("application/merge-patch+json");

    /** The length of the random suffix that keeps a test's zone its own. */
    private static final int SUFFIX_LENGTH = 8;

    /** The couriers' clients. */
    @Autowired
    private CourierFixtures couriers;

    @Test
    void shouldDeleteOnlyTheCallersOwnMatchingLockers() {

        final String zone = unique("delete");
        final List<String> alices = seed(ALICE, zone, 2);
        final String bobs = seed(BOB, zone, 1).getFirst();

        couriers.clientFor(ALICE)
            .delete()
            .uri(IN_ZONE, zone)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(AFFECTED)
            .isEqualTo(2);

        alices.forEach(id -> couriers.clientFor(ALICE).get().uri(BY_ID, id).exchange().expectStatus().isNotFound());
        couriers.clientFor(BOB).get().uri(BY_ID, bobs).exchange().expectStatus().isOk();
    }

    @Test
    void shouldWriteNothingWhenTheFilterMatchesOnlyAnotherCouriersLockers() {

        final String zone = unique("foreign");
        final String bobs = seed(BOB, zone, 1).getFirst();

        couriers.clientFor(ALICE)
            .delete()
            .uri(IN_ZONE, zone)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(AFFECTED)
            .isEqualTo(0);

        couriers.clientFor(BOB).get().uri(BY_ID, bobs).exchange().expectStatus().isOk();
    }

    @Test
    void shouldPatchOnlyTheCallersOwnMatchingLockers() {

        final String zone = unique("patch");
        final String alices = seed(ALICE, zone, 1).getFirst();
        final String bobs = seed(BOB, zone, 1).getFirst();

        couriers.clientFor(ALICE)
            .patch()
            .uri(IN_ZONE, zone)
            .contentType(MERGE_PATCH)
            .bodyValue(Map.of(LABEL, PATCHED))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(AFFECTED)
            .isEqualTo(1);

        couriers.clientFor(ALICE)
            .get()
            .uri(BY_ID, alices)
            .exchange()
            .expectBody()
            .jsonPath(JSON_LABEL)
            .isEqualTo(PATCHED);
        couriers.clientFor(BOB)
            .get()
            .uri(BY_ID, bobs)
            .exchange()
            .expectBody()
            .jsonPath(JSON_LABEL)
            .isEqualTo(FIRST_LABEL);
    }

    @Test
    void shouldReplaceTheCallersOwnLockersAndKeepThemTheirs() {

        final String zone = unique("replace");
        final String alices = seed(ALICE, zone, 1).getFirst();
        final String bobs = seed(BOB, zone, 1).getFirst();

        couriers.clientFor(ALICE)
            .put()
            .uri(IN_ZONE, zone)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(LABEL, REPLACED, ZONE, zone))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(AFFECTED)
            .isEqualTo(1);

        couriers.clientFor(ALICE)
            .get()
            .uri(BY_ID, alices)
            .exchange()
            .expectBody()
            .jsonPath(JSON_LABEL)
            .isEqualTo(REPLACED)
            .jsonPath("$.owner")
            .isEqualTo(ALICE);
        couriers.clientFor(BOB)
            .get()
            .uri(BY_ID, bobs)
            .exchange()
            .expectBody()
            .jsonPath(JSON_LABEL)
            .isEqualTo(FIRST_LABEL);
    }

    private List<String> seed(final String courier, final String zone, final int count) {

        final List<Map<String, Object>> lockers = new ArrayList<>();

        for (int index = 0; index < count; index++) {

            lockers.add(Map.of(LABEL, LOCKER_PREFIX + index, ZONE, zone));
        }
        final WebTestClient client = couriers.clientFor(courier);
        final Map<String,
            Object> answer = client.post()
                .uri(BULK)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("items", lockers))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(new ParameterizedTypeReference<Map<String, Object>>() {})
                .returnResult()
                .getResponseBody();
        assertThat(answer).isNotNull();
        return outcomesOf(answer).stream().map(LockerFilteredWriteFT::idOf).toList();
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> outcomesOf(final Map<String, Object> answer) {

        return (List<Map<String, Object>>) answer.get("outcomes");
    }

    @SuppressWarnings("unchecked")
    private static String idOf(final Map<String, Object> outcome) {

        return String.valueOf(((Map<String, Object>) outcome.get("item")).get("id"));
    }

    private static String unique(final String prefix) {

        return prefix + '-' + UUID.randomUUID().toString().substring(0, SUFFIX_LENGTH);
    }
}

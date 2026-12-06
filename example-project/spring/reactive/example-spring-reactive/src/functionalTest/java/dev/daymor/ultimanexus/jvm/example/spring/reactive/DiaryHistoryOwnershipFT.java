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

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

/**
 * Proves the audit trail of an owned entity is guarded twice on the reactive stack: by the role that reads
 * history, and by the ownership of the row it describes.
 *
 * <p>
 * Two couriers hold the same role and differ only in subject, which tells the ownership scope from the role
 * gate; a viewer who may read the entity but holds no history role tells the role gate from the entity's own
 * read roles.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class, CourierFixtures.class
})
class DiaryHistoryOwnershipFT {

    /** The generated collection endpoint for the owned, audited entity. */
    private static final String DIARIES = "/api/diaries";

    /** The property holding the text of a diary. */
    private static final String ENTRY = "entry";

    /** The If-Match tag of a diary nobody has rewritten. */
    private static final String FIRST_VERSION = "\"0\"";

    /** The history sub-path. */
    private static final String HISTORY = "/history";

    /** The role that reads the trail. */
    private static final String COURIER = "COURIER";

    /** The role that reads the entity but not its trail. */
    private static final String VIEWER = "VIEWER";

    /** The owner's subject. */
    private static final String ALICE = "diary-alice";

    /** Another subject holding the same role. */
    private static final String BOB = "diary-bob";

    /** How long the trail may take to show a write. */
    private static final Duration TRAIL_TIMEOUT = Duration.ofSeconds(15);

    /** Creates the callers' clients. */
    @Autowired
    private CourierFixtures couriers;

    @Test
    void shouldServeTheTrailToTheOwnerHoldingTheHistoryRole() {

        final String id = createAs(ALICE);

        // A revision is recorded after the write commits, so the trail fills in shortly after the create answers.
        Awaitility.await()
            .atMost(TRAIL_TIMEOUT)
            .untilAsserted(() -> couriers.clientWithRoles(ALICE, COURIER)
                .get()
                .uri(DIARIES + "/" + id + HISTORY)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.length()")
                .isEqualTo(1)
                .jsonPath("$[0].kind")
                .isEqualTo("CREATED"));
    }

    // The role matrix admits Bob, so only ownership can keep him out; 404 is what the entity itself answers for
    // a row that is not his, and it does not tell him the row exists.
    @Test
    void shouldAnswerNotFoundToAnotherSubjectWithTheSameRole() {

        final String id = createAs(ALICE);

        couriers.clientWithRoles(BOB, COURIER)
            .get()
            .uri(DIARIES + "/" + id + HISTORY)
            .exchange()
            .expectStatus()
            .isNotFound();
        couriers.clientWithRoles(BOB, COURIER)
            .get()
            .uri(DIARIES + "/" + id + HISTORY + "/1")
            .exchange()
            .expectStatus()
            .isNotFound();
    }

    // A viewer may read diaries through the entity's read roles; the trail is under the history role alone.
    @Test
    void shouldRefuseTheTrailToRoleThatReadsTheEntityButNotItsHistory() {

        final String id = createAs(ALICE);

        couriers.clientWithRoles(ALICE, VIEWER)
            .get()
            .uri(DIARIES + "/" + id + HISTORY)
            .exchange()
            .expectStatus()
            .isForbidden();
        couriers.clientWithRoles(ALICE, VIEWER)
            .get()
            .uri(DIARIES + "/" + id + HISTORY + "/1")
            .exchange()
            .expectStatus()
            .isForbidden();
    }

    @Test
    void shouldAnswerNotFoundForTheTrailOfRowThatDoesNotExist() {

        couriers.clientWithRoles(ALICE, COURIER)
            .get()
            .uri(DIARIES + "/00000000-0000-0000-0000-000000000000" + HISTORY)
            .exchange()
            .expectStatus()
            .isNotFound();
    }

    // A conditional PUT loads the stored row through the owner's scope and then writes through the service's own
    // updateById, so the update event - and the trail entry the history listener derives from it - is not lost.
    @Test
    void shouldRecordTheUpdateOfConditionalPut() {

        final String id = createAs(ALICE);

        couriers.clientWithRoles(ALICE, COURIER)
            .put()
            .uri(DIARIES + "/" + id)
            .header(HttpHeaders.IF_UNMODIFIED_SINCE, "Wed, 01 Jul 2026 00:00:00 GMT")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(ENTRY, "Day two"))
            .exchange()
            .expectStatus()
            .isOk();

        Awaitility.await()
            .atMost(TRAIL_TIMEOUT)
            .untilAsserted(() -> couriers.clientWithRoles(ALICE, COURIER)
                .get()
                .uri(DIARIES + "/" + id + HISTORY)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$[?(@.kind == 'UPDATED')]")
                .exists());
    }

    // The conditional delete reads the row in the writable scope, so another subject's row is absent to it (404, no
    // hint that it exists) and the owner's row is removed.
    @Test
    void shouldDeleteOnlyTheOwnersRowWhenTheDeleteNamesPrecondition() {

        final String id = createAs(ALICE);

        couriers.clientWithRoles(BOB, COURIER)
            .delete()
            .uri(DIARIES + "/" + id)
            .header(HttpHeaders.IF_MATCH, FIRST_VERSION)
            .exchange()
            .expectStatus()
            .isNotFound();
        couriers.clientWithRoles(ALICE, COURIER).get().uri(DIARIES + "/" + id).exchange().expectStatus().isOk();

        couriers.clientWithRoles(ALICE, COURIER)
            .delete()
            .uri(DIARIES + "/" + id)
            .header(HttpHeaders.IF_MATCH, FIRST_VERSION)
            .exchange()
            .expectStatus()
            .isNoContent();
        couriers.clientWithRoles(ALICE, COURIER).get().uri(DIARIES + "/" + id).exchange().expectStatus().isNotFound();
    }

    private String createAs(final String subject) {

        final AtomicReference<String> id = new AtomicReference<>("");

        couriers.clientWithRoles(subject, COURIER)
            .post()
            .uri(DIARIES)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(ENTRY, "Day one"))
            .exchange()
            .expectStatus()
            .is2xxSuccessful()
            .expectBody()
            .jsonPath("$.id")
            .value(found -> id.set(String.valueOf(found)));
        return id.get();
    }
}

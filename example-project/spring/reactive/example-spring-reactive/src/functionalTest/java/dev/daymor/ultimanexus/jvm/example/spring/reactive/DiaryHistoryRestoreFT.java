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
import org.springframework.http.MediaType;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

/**
 * Proves an owned diary is restored to a recorded revision on the reactive stack, as an ordinary replace that appends
 * to the trail, and only by its owner holding the write role and the history role.
 *
 * <p>
 * A viewer reads diaries but neither writes them nor reads their trail; another courier holds the same roles as the
 * owner and differs only in subject, which leaves ownership alone to refuse him.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class, CourierFixtures.class
})
class DiaryHistoryRestoreFT {

    /** The generated collection endpoint for the owned, audited entity. */
    private static final String DIARIES = "/api/diaries";

    /** The property holding the text of a diary. */
    private static final String ENTRY = "entry";

    /** Where a diary's text is in its body. */
    private static final String ENTRY_PATH = "$.entry";

    /** The text the diary is created with. */
    private static final String DAY_ONE = "Day one";

    /** The text the diary is edited to. */
    private static final String DAY_TWO = "Day two";

    /** The restore of the creating revision. */
    private static final String RESTORE_FIRST = "/history/1/restore";

    /** The trail sub-path. */
    private static final String HISTORY = "/history";

    /** The role that writes diaries and reads their trail. */
    private static final String COURIER = "COURIER";

    /** The role that reads diaries only. */
    private static final String VIEWER = "VIEWER";

    /** The owner's subject. */
    private static final String ALICE = "restore-diary-alice";

    /** Another subject holding the same role. */
    private static final String BOB = "restore-diary-bob";

    /** The revisions recorded once the diary was created and edited. */
    private static final int EDITED_REVISIONS = 2;

    /** The revisions recorded once the edit was restored away. */
    private static final int RESTORED_REVISIONS = 3;

    /** How long the trail may take to show a write. */
    private static final Duration TRAIL_TIMEOUT = Duration.ofSeconds(15);

    /** Creates the callers' clients. */
    @Autowired
    private CourierFixtures couriers;

    @Test
    void shouldPutTheRecordedEntryBackAndAppendTheRestoreToTheTrail() {

        final String path = editedDiaryOf(ALICE);

        couriers.clientWithRoles(ALICE, COURIER)
            .post()
            .uri(path + RESTORE_FIRST)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(ENTRY_PATH)
            .isEqualTo(DAY_ONE);

        couriers.clientWithRoles(ALICE, COURIER)
            .get()
            .uri(path)
            .exchange()
            .expectBody()
            .jsonPath(ENTRY_PATH)
            .isEqualTo(DAY_ONE)
            .jsonPath("$.owner")
            .isEqualTo(ALICE);
        awaitRevisions(path, RESTORED_REVISIONS);
    }

    // Bob holds the owner's roles, so only ownership keeps him out; 404 does not tell him the row exists.
    @Test
    void shouldAnswerNotFoundToAnotherSubjectWithTheSameRole() {

        final String path = editedDiaryOf(ALICE);

        couriers.clientWithRoles(BOB, COURIER).post().uri(path + RESTORE_FIRST).exchange().expectStatus().isNotFound();
        entryIs(path, DAY_TWO);
    }

    @Test
    void shouldRefuseTheRestoreToRoleThatOnlyReadsTheEntity() {

        final String path = editedDiaryOf(ALICE);

        couriers.clientWithRoles(ALICE, VIEWER)
            .post()
            .uri(path + RESTORE_FIRST)
            .exchange()
            .expectStatus()
            .isForbidden();
        entryIs(path, DAY_TWO);
    }

    @Test
    void shouldAnswerNotFoundForRevisionThatWasNeverRecorded() {

        final String path = editedDiaryOf(ALICE);

        couriers.clientWithRoles(ALICE, COURIER)
            .post()
            .uri(path + "/history/9/restore")
            .exchange()
            .expectStatus()
            .isNotFound();
    }

    private void entryIs(final String path, final String entry) {

        couriers.clientWithRoles(ALICE, COURIER)
            .get()
            .uri(path)
            .exchange()
            .expectBody()
            .jsonPath(ENTRY_PATH)
            .isEqualTo(entry);
    }

    private void awaitRevisions(final String path, final int revisions) {

        // A revision is recorded after the write commits, so the trail fills in shortly after the write answers.
        Awaitility.await()
            .atMost(TRAIL_TIMEOUT)
            .untilAsserted(() -> couriers.clientWithRoles(ALICE, COURIER)
                .get()
                .uri(path + HISTORY)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.length()")
                .isEqualTo(revisions));
    }

    private String editedDiaryOf(final String subject) {

        final AtomicReference<String> id = new AtomicReference<>("");

        couriers.clientWithRoles(subject, COURIER)
            .post()
            .uri(DIARIES)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(ENTRY, DAY_ONE))
            .exchange()
            .expectStatus()
            .is2xxSuccessful()
            .expectBody()
            .jsonPath("$.id")
            .value(found -> id.set(String.valueOf(found)));
        final String path = DIARIES + "/" + id.get();
        couriers.clientWithRoles(subject, COURIER)
            .put()
            .uri(path)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(ENTRY, DAY_TWO))
            .exchange()
            .expectStatus()
            .isOk();
        awaitRevisions(path, EDITED_REVISIONS);
        return path;
    }
}

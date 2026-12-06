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

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end proof that the soft delete, the restore and the trash of an owned reactive entity narrow by owner, against
 * a real PostgreSQL through the generated WebFlux controller, reactive service and R2DBC adapter.
 *
 * <p>
 * Two couriers hold the same role and differ only in subject, so only the ownership scope can tell their jottings
 * apart. The cases decide what the owner scope promises on the paths a soft delete adds: a courier hides, lists and
 * restores their own jottings, and can neither restore, list, read nor delete another courier's. Each refusal reads
 * as {@code 404}, the answer an id that does not exist gets, and each is followed by a check that the other courier's
 * row was left exactly as it was - a restore that quietly reached the row would fail it.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class, CourierFixtures.class
})
class JottingSoftDeleteOwnershipFT {

    /** The generated collection endpoint of the owned, soft-deleting entity. */
    private static final String JOTTINGS = "/api/jottings";

    /** The path template of a jotting addressed by id. */
    private static final String BY_ID = JOTTINGS + "/{id}";

    /** The path template of the restore of a jotting addressed by id. */
    private static final String RESTORE = BY_ID + "/restore";

    /** The trash listing. */
    private static final String TRASH = JOTTINGS + "/deleted";

    /** The role the entity gates its reads and writes on. */
    private static final String ROLE = "COURIER";

    /** The name of the first courier. */
    private static final String ALICE = "alice";

    /** The name of the second courier, who holds the same role. */
    private static final String BOB = "bob";

    /** The identifier property of a response body. */
    private static final String ID = "id";

    /** The body type of a JSON object. */
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT
        = new ParameterizedTypeReference<>() {};

    /** The body type of a JSON array of objects. */
    private static final ParameterizedTypeReference<List<Map<String, Object>>> JSON_ARRAY
        = new ParameterizedTypeReference<>() {};

    /** Creates the callers' clients. */
    @Autowired
    private CourierFixtures couriers;

    @Test
    void shouldHideListAndRestoreTheOwnersJotting() {

        final WebTestClient alice = courier(subject(ALICE));
        final String id = createAs(alice);

        alice.delete().uri(BY_ID, id).exchange().expectStatus().isNoContent();

        alice.get().uri(BY_ID, id).exchange().expectStatus().isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(trashIds(alice)).as("the owner finds the deleted jotting in the trash").containsExactly(id);

        alice.post().uri(RESTORE, id).exchange().expectStatus().isNoContent();

        alice.get().uri(BY_ID, id).exchange().expectStatus().isOk();
        assertThat(trashIds(alice)).as("the trash no longer holds it").isEmpty();
    }

    @Test
    void shouldNotRestoreAnotherCouriersJotting() {

        final WebTestClient alice = courier(subject(ALICE));
        final WebTestClient bob = courier(subject(BOB));
        final String id = createAs(alice);
        alice.delete().uri(BY_ID, id).exchange().expectStatus().isNoContent();

        bob.post().uri(RESTORE, id).exchange().expectStatus().isEqualTo(HttpStatus.NOT_FOUND);

        alice.get().uri(BY_ID, id).exchange().expectStatus().isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(trashIds(alice)).as("the row is still deleted for its owner, so bob restored nothing")
            .containsExactly(id);

        alice.post().uri(RESTORE, id).exchange().expectStatus().isNoContent();
        alice.get().uri(BY_ID, id).exchange().expectStatus().isOk();
    }

    @Test
    void shouldNotListAnotherCouriersDeletedJottingsInTheTrash() {

        final WebTestClient alice = courier(subject(ALICE));
        final WebTestClient bob = courier(subject(BOB));
        final String aliceId = createAs(alice);
        final String bobId = createAs(bob);
        alice.delete().uri(BY_ID, aliceId).exchange().expectStatus().isNoContent();
        bob.delete().uri(BY_ID, bobId).exchange().expectStatus().isNoContent();

        assertThat(trashIds(alice)).as("alice sees her own deleted jotting only").containsExactly(aliceId);
        assertThat(trashIds(bob)).as("bob sees his own deleted jotting only").containsExactly(bobId);
    }

    @Test
    void shouldNotDeleteOrReadAnotherCouriersJotting() {

        final WebTestClient alice = courier(subject(ALICE));
        final WebTestClient bob = courier(subject(BOB));
        final String id = createAs(alice);

        bob.delete().uri(BY_ID, id).exchange().expectStatus().isEqualTo(HttpStatus.NOT_FOUND);

        alice.get().uri(BY_ID, id).exchange().expectStatus().isOk();
        assertThat(trashIds(alice)).as("a refused delete hid nothing").isEmpty();
    }

    @Test
    void shouldAnswerNotFoundWhenRestoringJottingThatIsNotDeletedOrUnknown() {

        final WebTestClient alice = courier(subject(ALICE));
        final String live = createAs(alice);

        alice.post().uri(RESTORE, live).exchange().expectStatus().isEqualTo(HttpStatus.NOT_FOUND);
        alice.post().uri(RESTORE, UUID.randomUUID()).exchange().expectStatus().isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void shouldAnswerNotFoundWhenDeletingJottingAlreadyDeleted() {

        final WebTestClient alice = courier(subject(ALICE));
        final String id = createAs(alice);
        alice.delete().uri(BY_ID, id).exchange().expectStatus().isNoContent();

        alice.delete().uri(BY_ID, id).exchange().expectStatus().isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void shouldSoftDeleteTheOwnersRowsOfBulkDeleteAndKeepThemRestorable() {

        final WebTestClient alice = courier(subject(ALICE));
        final String first = createAs(alice);
        final String second = createAs(alice);

        bulkDelete(alice, first, second).expectStatus().isOk();

        alice.get().uri(BY_ID, first).exchange().expectStatus().isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(trashIds(alice)).as("a hard delete would leave nothing to list")
            .containsExactlyInAnyOrder(first, second);

        alice.post().uri(RESTORE, first).exchange().expectStatus().isNoContent();
        alice.get().uri(BY_ID, first).exchange().expectStatus().isOk();
    }

    @Test
    void shouldNotBulkDeleteAnotherCouriersRows() {

        final WebTestClient alice = courier(subject(ALICE));
        final WebTestClient bob = courier(subject(BOB));
        final String mine = createAs(alice);
        final String theirs = createAs(bob);

        bulkDelete(alice, mine, theirs).expectStatus().isEqualTo(HttpStatus.NOT_FOUND);

        alice.get().uri(BY_ID, mine).exchange().expectStatus().isOk();
        bob.get().uri(BY_ID, theirs).exchange().expectStatus().isOk();
        assertThat(trashIds(alice)).as("the refused bulk delete hid nothing").isEmpty();
        assertThat(trashIds(bob)).isEmpty();
    }

    private static WebTestClient.ResponseSpec bulkDelete(final WebTestClient courier, final String... ids) {

        return courier.method(HttpMethod.DELETE)
            .uri(JOTTINGS + "/bulk")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of("items", List.of(ids)))
            .exchange();
    }

    private WebTestClient courier(final String subject) {

        return couriers.clientWithRoles(subject, ROLE);
    }

    // A subject of its own per case, so a trash never holds a row an earlier case left behind.
    private static String subject(final String name) {

        return "jotting-" + name + "-" + UUID.randomUUID();
    }

    private static String createAs(final WebTestClient courier) {

        final Map<String,
            Object> created = courier.post()
                .uri(JOTTINGS)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("body", "Gate code changed"))
                .exchange()
                .expectStatus()
                .is2xxSuccessful()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(created).as("the create answers the stored jotting").isNotNull();
        return String.valueOf(created.get(ID));
    }

    private static List<String> trashIds(final WebTestClient courier) {

        final List<Map<String, Object>> trash = courier.get()
            .uri(TRASH)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(JSON_ARRAY)
            .returnResult()
            .getResponseBody();

        assertThat(trash).as("the trash answers a list").isNotNull();
        return trash.stream().map(entry -> String.valueOf(entry.get(ID))).toList();
    }
}

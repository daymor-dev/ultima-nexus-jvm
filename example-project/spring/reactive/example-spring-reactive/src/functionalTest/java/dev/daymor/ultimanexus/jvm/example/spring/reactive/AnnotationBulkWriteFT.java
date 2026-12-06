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

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves {@code @OwnedBy} narrows the reactive bulk replace, patch and delete as it narrows the single-row
 * writes: a caller replaces, patches and deletes their own rows, a row that is someone else's answers
 * {@code 404} for the whole request and is left untouched, and a replace naming a foreign owner is refused.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class, CourierFixtures.class
})
class AnnotationBulkWriteFT {

    /** The generated collection endpoint for the owned entity. */
    private static final String ANNOTATIONS = "/api/annotations";

    /** The body-driven bulk endpoint. */
    private static final String BULK = ANNOTATIONS + "/bulk";

    /** The single-row endpoint. */
    private static final String BY_ID = ANNOTATIONS + "/{id}";

    /** The first caller's subject. */
    private static final String ALICE = "bulk-write-courier-alice";

    /** The second caller's subject. */
    private static final String BOB = "bulk-write-courier-bob";

    /** The request key of a note's text. */
    private static final String NOTE = "note";

    /** The request key of a row's identifier. */
    private static final String ID = "id";

    /** The envelope key holding the items. */
    private static final String ITEMS = "items";

    /** The JSON path of the first outcome's status. */
    private static final String FIRST_STATUS = "$.outcomes[0].status";

    /** The media type of a merge patch. */
    private static final MediaType MERGE_PATCH = MediaType.parseMediaType("application/merge-patch+json");

    /** The text or key {@code Replaced mine}. */
    private static final String REPLACED_MINE = "Replaced mine";

    /** The text or key {@code UPDATED}. */
    private static final String UPDATED = "UPDATED";

    /** The text or key {@code Replace guarded mine}. */
    private static final String GUARDED_MINE = "Replace guarded mine";

    /** The text or key {@code Replace guarded alices}. */
    private static final String GUARDED_ALICES = "Replace guarded alices";

    /** The text or key {@code Replace foreign owner}. */
    private static final String FOREIGN_OWNER_NOTE = "Replace foreign owner";

    /** The text or key {@code Patch bobs}. */
    private static final String PATCH_BOBS = "Patch bobs";

    /** The text or key {@code patch}. */
    private static final String PATCH = "patch";

    /** The text or key {@code Patched mine}. */
    private static final String PATCHED_MINE = "Patched mine";

    /** The text or key {@code Delete mine}. */
    private static final String DELETE_MINE = "Delete mine";

    /** The text or key {@code Delete bobs}. */
    private static final String DELETE_BOBS = "Delete bobs";

    /** The callers every case drives the application as. */
    @Autowired
    private CourierFixtures couriers;

    @Test
    void shouldReplaceTheCallersOwnRowsAndKeepThemTheirs() {

        final String own = createdBy(ALICE, "Replace mine");

        couriers.clientFor(ALICE)
            .put()
            .uri(BULK)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(ITEMS, List.of(Map.of(ID, own, NOTE, REPLACED_MINE))))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(FIRST_STATUS)
            .isEqualTo(UPDATED)
            .jsonPath("$.outcomes[0].item.owner")
            .isEqualTo(ALICE);
        assertThat(noteOf(ALICE, own)).isEqualTo(REPLACED_MINE);
    }

    @Test
    void shouldRefuseTheWholeReplaceWhenRowIsSomeoneElsesAndLeaveItUntouched() {

        final String mine = createdBy(ALICE, GUARDED_MINE);
        final String alices = createdBy(ALICE, GUARDED_ALICES);

        couriers.clientFor(BOB)
            .put()
            .uri(BULK)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(ITEMS,
                List.of(Map.of(ID, createdBy(BOB, "Replace bobs"), NOTE, "Bob replaced"),
                    Map.of(ID, alices, NOTE, "Bob took it"))))
            .exchange()
            .expectStatus()
            .isNotFound();
        assertThat(noteOf(ALICE, alices)).isEqualTo(GUARDED_ALICES);
        assertThat(noteOf(ALICE, mine)).isEqualTo(GUARDED_MINE);
    }

    @Test
    void shouldRefuseTheWholeReplaceNamingAnotherOwner() {

        final String own = createdBy(ALICE, FOREIGN_OWNER_NOTE);

        couriers.clientFor(ALICE)
            .put()
            .uri(BULK)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(ITEMS, List.of(Map.of(ID, own, NOTE, "Handed over", "owner", BOB))))
            .exchange()
            .expectStatus()
            .isForbidden();
        assertThat(noteOf(ALICE, own)).isEqualTo(FOREIGN_OWNER_NOTE);
    }

    @Test
    void shouldPatchTheCallersOwnRowsAndRefuseTheWholeRequestForSomeoneElses() {

        final String own = createdBy(ALICE, "Patch mine");
        final String bobs = createdBy(BOB, PATCH_BOBS);

        couriers.clientFor(ALICE)
            .patch()
            .uri(BULK)
            .contentType(MERGE_PATCH)
            .bodyValue(Map.of(ITEMS, List.of(Map.of(ID, own, PATCH, Map.of(NOTE, PATCHED_MINE)))))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(FIRST_STATUS)
            .isEqualTo(UPDATED);
        assertThat(noteOf(ALICE, own)).isEqualTo(PATCHED_MINE);

        couriers.clientFor(ALICE)
            .patch()
            .uri(BULK)
            .contentType(MERGE_PATCH)
            .bodyValue(Map.of(ITEMS,
                List.of(Map.of(ID, own, PATCH, Map.of(NOTE, "Patched twice")),
                    Map.of(ID, bobs, PATCH, Map.of(NOTE, "Patched bobs")))))
            .exchange()
            .expectStatus()
            .isNotFound();
        assertThat(noteOf(ALICE, own)).isEqualTo(PATCHED_MINE);
        assertThat(noteOf(BOB, bobs)).isEqualTo(PATCH_BOBS);
    }

    @Test
    void shouldDeleteTheCallersOwnRowsAndRefuseTheWholeRequestForSomeoneElses() {

        final String own = createdBy(ALICE, DELETE_MINE);
        final String bobs = createdBy(BOB, DELETE_BOBS);

        couriers.clientFor(ALICE)
            .method(HttpMethod.DELETE)
            .uri(BULK)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(ITEMS, List.of(own, bobs)))
            .exchange()
            .expectStatus()
            .isNotFound();
        assertThat(noteOf(ALICE, own)).isEqualTo(DELETE_MINE);
        assertThat(noteOf(BOB, bobs)).isEqualTo(DELETE_BOBS);

        couriers.clientFor(ALICE)
            .method(HttpMethod.DELETE)
            .uri(BULK)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(ITEMS, List.of(own)))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(FIRST_STATUS)
            .isEqualTo("DELETED");
        couriers.clientFor(ALICE).get().uri(BY_ID, own).exchange().expectStatus().isNotFound();
    }

    @Test
    void shouldKeepTwoCallersUsingTheSameKeyApart() {

        final String key = "shared-key-" + System.nanoTime();

        for (final String subject: List.of(ALICE, BOB)) {

            final String body = couriers.clientFor(subject)
                .post()
                .uri(BULK)
                .contentType(MediaType.APPLICATION_JSON)
                .header("Idempotency-Key", key)
                .bodyValue(Map.of(ITEMS, List.of(Map.of(NOTE, "Keyed note"))))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(String.class)
                .returnResult()
                .getResponseBody();

            assertThat(body).as("the response each caller gets is their own").contains('"' + subject + '"');
        }
    }

    private String createdBy(final String subject, final String note) {

        final WebTestClient client = couriers.clientFor(subject);
        final byte[] body = client.post()
            .uri(ANNOTATIONS)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(NOTE, note))
            .exchange()
            .expectStatus()
            .is2xxSuccessful()
            .expectBody()
            .returnResult()
            .getResponseBodyContent();

        return field(new String(body, StandardCharsets.UTF_8), ID);
    }

    private String noteOf(final String subject, final String id) {

        final byte[] body = couriers.clientFor(subject)
            .get()
            .uri(BY_ID, id)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .returnResult()
            .getResponseBodyContent();

        return field(new String(body, StandardCharsets.UTF_8), NOTE);
    }

    private static String field(final String json, final String name) {

        final String marker = "\"" + name + "\":\"";
        final int start = json.indexOf(marker) + marker.length();

        return json.substring(start, json.indexOf('"', start));
    }
}

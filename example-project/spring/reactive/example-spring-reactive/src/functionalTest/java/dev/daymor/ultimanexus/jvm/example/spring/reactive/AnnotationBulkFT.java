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
import org.springframework.http.MediaType;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves {@code @OwnedBy} narrows every item of a reactive {@code @Bulk(SAVE_ALL)} request, as it narrows a
 * single create: an omitted owner is the caller, a foreign owner is refused for the whole request, and the
 * refusal leaves the caller's own items unstored.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class, CourierFixtures.class
})
class AnnotationBulkFT {

    /** The note of the item the caller may not plant. */
    private static final String UNPLANTED = "Bulk mine unplanted";

    /** The note of the item that stays private. */
    private static final String PRIVATE_NOTE = "Bulk private note";

    /** The generated collection endpoint for the owned entity. */
    private static final String ANNOTATIONS = "/api/annotations";

    /** The body-driven bulk endpoint. */
    private static final String BULK = ANNOTATIONS + "/bulk";

    /** The first caller's subject. */
    private static final String ALICE = "bulk-courier-alice";

    /** The second caller's subject. */
    private static final String BOB = "bulk-courier-bob";

    /** The request key of a note's text. */
    private static final String NOTE = "note";

    /** The envelope key holding the items. */
    private static final String ITEMS = "items";

    /** The callers every case drives the application as. */
    @Autowired
    private CourierFixtures couriers;

    @Test
    void shouldOwnEveryItemOfTheCallersBulkCreate() {

        couriers.clientFor(ALICE)
            .post()
            .uri(BULK)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(ITEMS, List.of(Map.of(NOTE, "Bulk gate code"), Map.of(NOTE, "Bulk side door"))))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.outcomes[0].item.owner")
            .isEqualTo(ALICE)
            .jsonPath("$.outcomes[1].item.owner")
            .isEqualTo(ALICE);
    }

    @Test
    void shouldRefuseTheWholeRequestNamingAnotherOwnerAndStoreNothing() {

        couriers.clientFor(ALICE)
            .post()
            .uri(BULK)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(ITEMS, List.of(Map.of(NOTE, UNPLANTED), Map.of(NOTE, "Bulk planted", "owner", BOB))))
            .exchange()
            .expectStatus()
            .isForbidden();

        final byte[] listed = couriers.clientFor(ALICE)
            .get()
            .uri(ANNOTATIONS)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .returnResult()
            .getResponseBodyContent();

        assertThat(new String(listed, StandardCharsets.UTF_8)).as("the caller's own item was not stored")
            .doesNotContain(UNPLANTED);
    }

    @Test
    void shouldKeepTheCallersBulkItemsFromTheOtherCaller() {

        couriers.clientFor(ALICE)
            .post()
            .uri(BULK)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(ITEMS, List.of(Map.of(NOTE, PRIVATE_NOTE))))
            .exchange()
            .expectStatus()
            .isOk();

        final byte[] listed = couriers.clientFor(BOB)
            .get()
            .uri(ANNOTATIONS)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .returnResult()
            .getResponseBodyContent();

        assertThat(new String(listed, StandardCharsets.UTF_8)).doesNotContain(PRIVATE_NOTE);
    }
}

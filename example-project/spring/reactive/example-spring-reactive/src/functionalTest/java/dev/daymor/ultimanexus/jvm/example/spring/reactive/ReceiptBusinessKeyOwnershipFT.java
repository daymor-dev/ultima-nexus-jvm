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

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

/**
 * End-to-end proof that the lookup by business key of an owned reactive entity is narrowed to its owner as the lookup
 * by id is, against a real PostgreSQL through the generated WebFlux controller, reactive service and R2DBC adapter.
 *
 * <p>
 * Two couriers hold the same role and differ only in subject, so only the ownership scope can tell their receipts
 * apart. The owner reads a receipt by its reference; the other courier gets {@code 404} exactly as for a reference no
 * receipt carries, so the lookup cannot be used to learn which references exist.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class, CourierFixtures.class
})
class ReceiptBusinessKeyOwnershipFT {

    /** The generated collection endpoint of the owned entity. */
    private static final String RECEIPTS = "/api/receipts";

    /** The lookup by business key under the collection endpoint. */
    private static final String BY_REFERENCE = RECEIPTS + "/by-business-key/{reference}";

    /** The role the entity gates its reads and writes on. */
    private static final String ROLE = "COURIER";

    /** The name of the receipt's courier. */
    private static final String ALICE = "alice";

    /** The name of the other courier, who holds the same role. */
    private static final String BOB = "bob";

    /** The reference property of a body. */
    private static final String REFERENCE = "reference";

    /** Creates the callers' clients. */
    @Autowired
    private CourierFixtures couriers;

    @Test
    void shouldReadOwnReceiptByItsReference() {

        final WebTestClient alice = courier(ALICE);
        final String reference = unique();
        create(alice, reference);

        alice.get()
            .uri(BY_REFERENCE, reference)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$." + REFERENCE)
            .isEqualTo(reference);
    }

    // Both couriers hold the role, so only the owner scope separates them: the lookup must not find what it may not
    // read.
    @Test
    void shouldAnswerNotFoundWhenAnotherCourierLooksTheReceiptUpByItsReference() {

        final String reference = unique();
        create(courier(ALICE), reference);

        courier(BOB).get().uri(BY_REFERENCE, reference).exchange().expectStatus().isNotFound();
    }

    // Another courier's reference and a reference nobody holds must be indistinguishable.
    @Test
    void shouldAnswerNotFoundWhenNoReceiptCarriesTheReference() {

        courier(ALICE).get().uri(BY_REFERENCE, unique()).exchange().expectStatus().isNotFound();
    }

    private WebTestClient courier(final String name) {

        return couriers.clientWithRoles("receipt-" + name + "-" + UUID.randomUUID(), ROLE);
    }

    private static void create(final WebTestClient courier, final String reference) {

        courier.post()
            .uri(RECEIPTS)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(REFERENCE, reference, "body", "Gate code changed"))
            .exchange()
            .expectStatus()
            .is2xxSuccessful();
    }

    private static String unique() {

        return "RCP-" + UUID.randomUUID();
    }
}

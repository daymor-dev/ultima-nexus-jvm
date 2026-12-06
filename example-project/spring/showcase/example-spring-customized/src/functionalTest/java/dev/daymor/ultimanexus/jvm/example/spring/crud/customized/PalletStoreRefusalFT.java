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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import java.util.Map;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.AuthenticatedFtTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

/**
 * Proves a write the store refuses is answered as the client's mistake, not a
 * server failure, against a real PostgreSQL schema.
 *
 * <p>
 * The two refusals no request validation can pre-empt: deleting a
 * {@link Pallet} a {@link Carton} still sits on (SQLSTATE {@code 23503},
 * answered {@code 409}) and storing a pallet over the weight its table's
 * {@code CHECK} allows (SQLSTATE {@code 23514}, answered {@code 400}). Both
 * answer an RFC 9457 problem whose wording names no constraint, column or SQL.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import({
    PostgresContainerTestConfig.class, AuthenticatedFtTestConfig.class
})
@ActiveProfiles("test")
class PalletStoreRefusalFT {

    /** The generated pallet collection. */
    private static final String PALLETS = "/api/pallets";

    /** The request key of a pallet's label. */
    private static final String LABEL = "label";

    /** The request key of a pallet's weight. */
    private static final String WEIGHT = "weightKg";

    /** A weight the table's check allows. */
    private static final int LIGHT_KG = 400;

    /** A weight over the table's 1000 kg limit. */
    private static final int OVERWEIGHT_KG = 5000;

    /** The JSON pointer to the problem's status. */
    private static final String STATUS = "$.status";

    /** The JSON pointer to the problem's title. */
    private static final String TITLE = "$.title";

    /** The test client bound to the running server. */
    @Autowired
    private RestTestClient client;

    /** Seeds the carton the refused delete would orphan. */
    @Autowired
    private EntityManagerFactory emf;

    @BeforeEach
    void clearTables() {

        try (EntityManager em = emf.createEntityManager()) {

            em.getTransaction().begin();
            em.createNativeQuery("truncate table carton, pallet cascade").executeUpdate();
            em.getTransaction().commit();
        }
    }

    @Test
    void shouldAnswerConflictWhenDeletingPalletCartonStillSitsOn() {

        final PalletEntity pallet = persistPallet();
        persistCarton(pallet);

        client.delete()
            .uri(PALLETS + "/{id}", pallet.getId())
            .exchange()
            .expectStatus()
            .isEqualTo(HttpStatus.CONFLICT)
            .expectBody()
            .jsonPath(STATUS)
            .isEqualTo(HttpStatus.CONFLICT.value())
            .jsonPath(TITLE)
            .isEqualTo("Conflicting reference");
    }

    @Test
    void shouldAnswerBadRequestWhenPalletBreaksTheTableCheck() {

        client.post()
            .uri(PALLETS)
            .contentType(MediaType.APPLICATION_JSON)
            .body(Map.of(LABEL, "PAL-HEAVY", WEIGHT, OVERWEIGHT_KG))
            .exchange()
            .expectStatus()
            .isBadRequest()
            .expectBody()
            .jsonPath(STATUS)
            .isEqualTo(HttpStatus.BAD_REQUEST.value())
            .jsonPath("$.detail")
            .isEqualTo("A value is outside what is allowed.");
    }

    @Test
    void shouldStorePalletWithinTheTableCheck() {

        client.post()
            .uri(PALLETS)
            .contentType(MediaType.APPLICATION_JSON)
            .body(Map.of(LABEL, "PAL-LIGHT", WEIGHT, LIGHT_KG))
            .exchange()
            .expectStatus()
            .isCreated();
    }

    private PalletEntity persistPallet() {

        try (EntityManager em = emf.createEntityManager()) {

            em.getTransaction().begin();
            final PalletEntity pallet = PalletEntity.builder().label("PAL-1").weightKg(LIGHT_KG).build();
            em.persist(pallet);
            em.getTransaction().commit();
            return pallet;
        }
    }

    private void persistCarton(final PalletEntity pallet) {

        try (EntityManager em = emf.createEntityManager()) {

            em.getTransaction().begin();
            em.persist(CartonEntity.builder().barcode("CTN-1").pallet(em.merge(pallet)).build());
            em.getTransaction().commit();
        }
    }
}

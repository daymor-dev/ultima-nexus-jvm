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
import java.util.concurrent.atomic.AtomicReference;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.AuthenticatedFtTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves a to-one relationship of an entity served without a DTO layer is read
 * and written over REST JSON as an id reference, against a real PostgreSQL
 * schema.
 *
 * <p>
 * A {@link Crate} names the {@link Pallet} it sits on as {@code {"id": "..."}}:
 * the response renders that reference, and a create, a replacement and a patch
 * accept it. Nothing else of the pallet crosses the wire, so reading a crate
 * never loads the pallet row and a body cannot rewrite it.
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
class CrateToOneJsonFT {

    /** The generated crate collection. */
    private static final String CRATES = "/api/crates";

    /** The generated crate by-id endpoint. */
    private static final String CRATE_BY_ID = "/api/crates/{id}";

    /** The JSON field naming the pallet. */
    private static final String PALLET = "pallet";

    /** The JSON field holding an identifier. */
    private static final String ID = "id";

    /** The JSON field holding a label. */
    private static final String LABEL = "label";

    /** The JSON pointer to the pallet's identifier. */
    private static final String PALLET_ID = "$.pallet.id";

    /** The label of the first pallet. */
    private static final String FIRST_PALLET = "PAL-A";

    /** The label of the second pallet. */
    private static final String SECOND_PALLET = "PAL-B";

    /** The label of the crate every scenario files. */
    private static final String CRATE_LABEL = "CRT-1";

    /** A label a body carries for the pallet it points at. */
    private static final String RENAMED_LABEL = "RENAMED";

    /** A weight within the pallet table's check. */
    private static final int WEIGHT_KG = 100;

    /** The test client bound to the running server. */
    @Autowired
    private RestTestClient client;

    /** Seeds the pallets the crates are loaded onto. */
    @Autowired
    private EntityManagerFactory emf;

    @BeforeEach
    void clearTables() {

        try (EntityManager em = emf.createEntityManager()) {

            em.getTransaction().begin();
            em.createNativeQuery("truncate table crate, carton, pallet cascade").executeUpdate();
            em.getTransaction().commit();
        }
    }

    @Test
    void shouldStoreAndRenderPalletAsIdReferenceWhenCreatingCrate() {

        final String pallet = persistPallet(FIRST_PALLET);

        final String crate = createCrate(CRATE_LABEL, pallet);

        client.get()
            .uri(CRATE_BY_ID, crate)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(PALLET_ID)
            .isEqualTo(pallet)
            .jsonPath("$.pallet.label")
            .doesNotExist();
    }

    @Test
    void shouldRenderPalletReferenceWhenListingCrates() {

        final String pallet = persistPallet(FIRST_PALLET);
        createCrate(CRATE_LABEL, pallet);

        client.get()
            .uri(CRATES)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.content[0].pallet.id")
            .isEqualTo(pallet);
    }

    @Test
    void shouldMoveCrateToAnotherPalletWhenReplacingWithIdReference() {

        final String first = persistPallet(FIRST_PALLET);
        final String second = persistPallet(SECOND_PALLET);
        final String crate = createCrate(CRATE_LABEL, first);

        client.put()
            .uri(CRATE_BY_ID, crate)
            .contentType(MediaType.APPLICATION_JSON)
            .body(Map.of(ID, crate, LABEL, CRATE_LABEL, PALLET, Map.of(ID, second)))
            .exchange()
            .expectStatus()
            .isOk();

        assertThat(palletOf(crate)).isEqualTo(second);
    }

    @Test
    void shouldMoveCrateToAnotherPalletWhenPatchingWithIdReference() {

        final String first = persistPallet(FIRST_PALLET);
        final String second = persistPallet(SECOND_PALLET);
        final String crate = createCrate(CRATE_LABEL, first);

        client.patch()
            .uri(CRATE_BY_ID, crate)
            .contentType(MediaType.parseMediaType("application/merge-patch+json"))
            .body(Map.of(PALLET, Map.of(ID, second)))
            .exchange()
            .expectStatus()
            .is2xxSuccessful();

        assertThat(palletOf(crate)).isEqualTo(second);
    }

    @Test
    void shouldKeepPalletRowUntouchedWhenBodyCarriesMoreThanItsId() {

        final String pallet = persistPallet(FIRST_PALLET);

        final String crate = createCrate(CRATE_LABEL, pallet, Map.of(ID, pallet, LABEL, RENAMED_LABEL));

        assertThat(palletOf(crate)).isEqualTo(pallet);
        client.get()
            .uri("/api/pallets/{id}", pallet)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.label")
            .isEqualTo(FIRST_PALLET);
    }

    private String createCrate(final String label, final String pallet) {

        return createCrate(label, pallet, Map.of(ID, pallet));
    }

    private String createCrate(final String label, final String pallet, final Map<String, String> reference) {

        final AtomicReference<String> id = new AtomicReference<>();

        client.post()
            .uri(CRATES)
            .contentType(MediaType.APPLICATION_JSON)
            .body(Map.of(LABEL, label, PALLET, reference))
            .exchange()
            .expectStatus()
            .isCreated()
            .expectBody()
            .jsonPath("$.id")
            .value(String.class, id::set);
        assertThat(pallet).isNotBlank();
        return id.get();
    }

    private String palletOf(final String crate) {

        final AtomicReference<String> pallet = new AtomicReference<>();

        client.get()
            .uri(CRATE_BY_ID, crate)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(PALLET_ID)
            .value(String.class, pallet::set);
        return pallet.get();
    }

    private String persistPallet(final String label) {

        try (EntityManager em = emf.createEntityManager()) {

            em.getTransaction().begin();
            final PalletEntity pallet = PalletEntity.builder().label(label).weightKg(WEIGHT_KG).build();
            em.persist(pallet);
            em.getTransaction().commit();
            return String.valueOf(pallet.getId());
        }
    }
}

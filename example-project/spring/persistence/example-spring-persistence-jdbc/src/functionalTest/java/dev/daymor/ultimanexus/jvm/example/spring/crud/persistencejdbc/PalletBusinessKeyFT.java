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

package dev.daymor.ultimanexus.jvm.example.spring.crud.persistencejdbc;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test of the lookup by business key of a Spring Data JDBC entity, against a real PostgreSQL
 * through the generated MVC controller, service and JDBC adapter.
 *
 * <p>
 * The cases decide what the lookup promises: a code names the one pallet that holds it, an unknown code answers
 * {@code 404}, and a soft-deleted pallet is outside the lookup exactly as it is outside the lookup by id, until it is
 * restored.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(PostgresContainerTestConfig.class)
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
class PalletBusinessKeyFT {

    /** The base path the {@code Pallet} entity is exposed at. */
    private static final String PATH = "/api/pallets";

    /** The lookup by business key. */
    private static final String BY_CODE = PATH + "/by-business-key/{code}";

    /** The path template of a pallet addressed by id. */
    private static final String BY_ID = PATH + "/{id}";

    /** The path template of the restore of a pallet addressed by id. */
    private static final String RESTORE = BY_ID + "/restore";

    /** The code property of the request and response bodies. */
    private static final String CODE = "code";

    /** The note property of the request body. */
    private static final String NOTE = "note";

    /** The identifier property of the response body. */
    private static final String ID = "id";

    /** The body type of a JSON object. */
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT
        = new ParameterizedTypeReference<>() {

        };

    /** Drives the running application over HTTP. */
    @Autowired
    private RestTestClient client;

    @Test
    void shouldFindThePalletByItsCode() {

        final String code = unique();
        final String id = create(code);

        client.get()
            .uri(BY_CODE, code)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$." + ID)
            .isEqualTo(id)
            .jsonPath("$." + CODE)
            .isEqualTo(code);
    }

    @Test
    void shouldAnswerNotFoundWhenNoPalletHoldsTheCode() {

        client.get().uri(BY_CODE, unique()).exchange().expectStatus().isNotFound();
    }

    // The unique constraint the key implies is what lets the lookup name one row.
    @Test
    void shouldRefuseSecondPalletWithTheSameCode() {

        final String code = unique();
        create(code);

        client.post()
            .uri(PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .body(body(code))
            .exchange()
            .expectStatus()
            .is4xxClientError();
    }

    // The deleted pallet is outside every read, so it is outside the lookup by code too.
    @Test
    void shouldAnswerNotFoundForDeletedPalletUntilItIsRestored() {

        final String code = unique();
        final String id = create(code);

        client.delete().uri(BY_ID, id).exchange().expectStatus().isNoContent();
        client.get().uri(BY_CODE, code).exchange().expectStatus().isNotFound();

        client.post().uri(RESTORE, id).exchange().expectStatus().isNoContent();
        client.get().uri(BY_CODE, code).exchange().expectStatus().isOk();
    }

    private String create(final String code) {

        final Map<String,
            Object> created = client.post()
                .uri(PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body(code))
                .exchange()
                .expectStatus()
                .isCreated()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(created).as("a created pallet answers its representation").isNotNull();

        return String.valueOf(created.get(ID));
    }

    private static String body(final String code) {

        return "{\"" + CODE + "\":\"" + code + "\",\"" + NOTE + "\":\"on the quay\"}";
    }

    private static String unique() {

        return "PAL-" + UUID.randomUUID();
    }
}

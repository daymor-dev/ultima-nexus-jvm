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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end contract of the identity of a {@code PUT} replace on the reactive stack, the same rule the blocking stack
 * applies: the path id is authoritative, the body may omit its id, and a body that carries another id is refused with
 * {@code 400 Bad Request} without touching the stored row.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
class CrateReplaceIdentityFT {

    /** The collection path. */
    private static final String CRATES = "/api/crates";

    /** The path of one crate. */
    private static final String BY_ID = CRATES + "/{id}";

    /** {@code id} body field. */
    private static final String ID = "id";

    /** {@code label} body field. */
    private static final String LABEL = "label";

    /** JSON path of the label in an answer. */
    private static final String JSON_LABEL = "$.label";

    /** The label a crate is created with. */
    private static final String ORIGINAL = "original";

    /** The label a replacement carries. */
    private static final String REPLACED = "replaced";

    /** The random port of the booted application. */
    @LocalServerPort
    private int port;

    /** Mints the bearer tokens. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** The authenticated client. */
    private WebTestClient client;

    @BeforeEach
    void bindClient() {

        client = AuthenticatedWebTestClients.boundTo(port, jwtTestFactory);
    }

    @Test
    void shouldReplaceTheAddressedCrateWhenTheBodyOmitsItsId() {

        final String id = create();

        client.put()
            .uri(BY_ID, id)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(LABEL, REPLACED))
            .exchange()
            .expectStatus()
            .isOk();

        assertLabel(id, REPLACED);
    }

    @Test
    void shouldReplaceTheAddressedCrateWhenTheBodyCarriesTheSameId() {

        final String id = create();

        client.put()
            .uri(BY_ID, id)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(ID, id, LABEL, REPLACED))
            .exchange()
            .expectStatus()
            .isOk();

        assertLabel(id, REPLACED);
    }

    @Test
    void shouldRefuseAndKeepTheCrateWhenTheBodyCarriesAnotherId() {

        final String id = create();
        final String other = UUID.randomUUID().toString();

        client.put()
            .uri(BY_ID, id)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(ID, other, LABEL, REPLACED))
            .exchange()
            .expectStatus()
            .isBadRequest();

        assertLabel(id, ORIGINAL);
        client.get().uri(BY_ID, other).exchange().expectStatus().isNotFound();
    }

    private String create() {

        final Map<String,
            Object> created = client.post()
                .uri(CRATES)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of(LABEL, ORIGINAL))
                .exchange()
                .expectStatus()
                .is2xxSuccessful()
                .expectBody(new ParameterizedTypeReference<Map<String, Object>>() {})
                .returnResult()
                .getResponseBody();

        assertThat(created).as("a created crate answers its representation").isNotNull();

        return String.valueOf(created.get(ID));
    }

    private void assertLabel(final String id, final String label) {

        client.get().uri(BY_ID, id).exchange().expectStatus().isOk().expectBody().jsonPath(JSON_LABEL).isEqualTo(label);
    }
}

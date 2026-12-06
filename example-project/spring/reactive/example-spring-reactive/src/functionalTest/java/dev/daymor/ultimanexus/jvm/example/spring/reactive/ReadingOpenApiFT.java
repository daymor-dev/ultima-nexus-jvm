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
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test of the reactive OpenAPI starter: the specification a WebFlux application serves, the
 * {@code @ApiMeta} declarations of an entity in it, the RFC 9745 / 8594 / 8288 headers of a deprecated entity on
 * the wire, and the protection of the specification itself.
 *
 * <p>
 * {@code Reading} declares {@code @ApiMeta} with a group, a summary and a deprecation. The specification groups
 * its operations under that tag, summarises them, flags them deprecated and documents the status matrix of the
 * single-entity handlers; a live read answers {@code Deprecation}, {@code Sunset} and {@code Link}; and an anonymous
 * caller reads neither the specification nor Swagger UI, because the generated security chain authenticates every
 * exchange it has no public rule for.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
class ReadingOpenApiFT {

    /** The document path. */
    private static final String API_DOCS = "/v3/api-docs";

    /** The collection route of the entity. */
    private static final String READINGS = "/api/readings";

    /** The route of one reading. */
    private static final String BY_ID = READINGS + "/{id}";

    /** The JSON path of the by-id read in the specification. */
    private static final String GET_BY_ID = "$.paths['/api/readings/{id}'].get";

    /** The body type of a JSON object. */
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT
        = new ParameterizedTypeReference<>() {};

    /** The randomly assigned reactive server port. */
    @LocalServerPort
    private int port;

    /** Mints the bearer token every request needs. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** The caller. */
    private WebTestClient caller;

    @BeforeEach
    void bindClient() {

        caller = AuthenticatedWebTestClients.boundTo(port, jwtTestFactory);
    }

    @Test
    void shouldGroupAndSummariseTheOperationsUnderTheApiMetaTag() {

        caller.get()
            .uri(API_DOCS)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(GET_BY_ID + ".tags[0]")
            .isEqualTo("Sensors")
            .jsonPath(GET_BY_ID + ".summary")
            .isEqualTo("Sensor readings")
            .jsonPath(GET_BY_ID + ".description")
            .isEqualTo("Readings reported by the field sensors.");
    }

    @Test
    void shouldFlagEveryOperationOfDeprecatedEntityDeprecatedInTheSpecification() {

        caller.get()
            .uri(API_DOCS)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(GET_BY_ID + ".deprecated")
            .isEqualTo(true)
            .jsonPath("$.paths['/api/readings'].post.deprecated")
            .isEqualTo(true)
            .jsonPath(GET_BY_ID + ".responses['200'].headers.Deprecation")
            .exists()
            .jsonPath(GET_BY_ID + ".responses['200'].headers.Sunset")
            .exists();
    }

    @Test
    void shouldDocumentTheStatusMatrixOfTheSingleEntityHandlers() {

        caller.get()
            .uri(API_DOCS)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(GET_BY_ID + ".responses['404']")
            .exists()
            .jsonPath(GET_BY_ID + ".responses['500']")
            .exists()
            .jsonPath("$.paths['/api/readings'].post.responses['201']")
            .exists()
            .jsonPath("$.paths['/api/readings'].post.responses['400']")
            .exists()
            .jsonPath("$.paths['/api/readings/{id}'].delete.responses['204']")
            .exists();
    }

    @Test
    void shouldEmitTheDeprecationHeadersOnTheWire() {

        final UUID id = create();

        final HttpHeaders headers = caller.get()
            .uri(BY_ID, id)
            .exchange()
            .expectStatus()
            .isOk()
            .returnResult(JSON_OBJECT)
            .getResponseHeaders();

        assertThat(headers.getFirst("Deprecation")).isEqualTo("@1780272000");
        assertThat(headers.getFirst("Sunset")).isEqualTo("Thu, 31 Dec 2026 00:00:00 GMT");
        assertThat(headers.get(HttpHeaders.LINK))
            .containsExactly("<https://api.example.com/v2/readings>; rel=\"successor-version\"");
    }

    @Test
    void shouldNotServeTheSpecificationOrTheUiToAnAnonymousCaller() {

        final WebTestClient anonymous = WebTestClient.bindToServer().baseUrl("http://localhost:" + port).build();

        anonymous.get().uri(API_DOCS).exchange().expectStatus().isEqualTo(HttpStatus.UNAUTHORIZED);
        anonymous.get().uri("/swagger-ui/index.html").exchange().expectStatus().isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    private UUID create() {

        final Map<String,
            Object> created = caller.post()
                .uri(READINGS)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("sensor", "SENSOR-" + UUID.randomUUID()))
                .exchange()
                .expectStatus()
                .isCreated()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(created).isNotNull();
        return UUID.fromString(String.valueOf(created.get("id")));
    }
}

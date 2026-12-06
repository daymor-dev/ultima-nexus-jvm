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

import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test for the annotation-driven reactive stack,
 * exercising the generated WebFlux controller, reactive service, and R2DBC
 * output adapter against a real PostgreSQL database through
 * {@link WebTestClient} bound to a running reactive server.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
class ReadingFT {

    /** The base path the {@code Reading} entity is exposed at. */
    private static final String PATH = "/api/readings";

    /** A sample sensor reference. */
    private static final String SENSOR = "SENSOR-1";

    /** The JSON pointer to the body's sensor field. */
    private static final String SENSOR_FIELD = "$.sensor";

    /** The randomly assigned reactive server port. */
    @LocalServerPort
    private int port;

    /** Mints the bearer token every request needs: one @Secured entity locks the whole application. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** The reactive HTTP test client bound to the running server. */
    private WebTestClient webTestClient;

    @BeforeEach
    void bindClient() {

        webTestClient = AuthenticatedWebTestClients.boundTo(port, jwtTestFactory);
    }

    @Test
    void shouldCreateThenReadReadingWhenPosted() {

        final ReadingView created = create(SENSOR);

        assertThat(created.id()).isNotNull();
        assertThat(created.sensor()).isEqualTo(SENSOR);

        webTestClient.get()
            .uri(PATH + "/" + created.id())
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(SENSOR_FIELD)
            .isEqualTo(SENSOR);
    }

    @Test
    void shouldStreamReadingsWhenListed() {

        create("SENSOR-LIST");

        webTestClient.get()
            .uri(PATH)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBodyList(ReadingView.class)
            .value(readings -> assertThat(readings).isNotEmpty());
    }

    @Test
    void shouldReturnNotFoundWhenReadingAbsent() {

        webTestClient.get()
            .uri(PATH + "/" + UUID.randomUUID())
            .exchange()
            .expectStatus()
            .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void shouldDeleteReadingWhenRequested() {

        final ReadingView created = create("SENSOR-DELETE");

        webTestClient.delete().uri(PATH + "/" + created.id()).exchange().expectStatus().isNoContent();
        webTestClient.get().uri(PATH + "/" + created.id()).exchange().expectStatus().isEqualTo(HttpStatus.NOT_FOUND);
    }

    private ReadingView create(final String sensor) {

        return webTestClient.post()
            .uri(PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(new ReadingView(null, sensor))
            .exchange()
            .expectStatus()
            .isCreated()
            .expectBody(ReadingView.class)
            .returnResult()
            .getResponseBody();
    }

    /**
     * Minimal view of a {@code Reading} response body for serialization in
     * the test client.
     *
     * @param id     The reading id (absent on create requests).
     * @param sensor The sensor reference.
     */
    private record ReadingView(@Nullable UUID id, @Nullable String sensor) {}
}

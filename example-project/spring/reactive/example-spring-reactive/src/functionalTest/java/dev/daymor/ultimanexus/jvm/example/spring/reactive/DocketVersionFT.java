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
 * End-to-end functional test of a versioned entity on the reactive stack: two clients read the same docket, the first
 * one's write moves its version, and the second one's write against the version it read is refused with
 * {@code 412 Precondition Failed} instead of silently overwriting the first.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
class DocketVersionFT {

    /** The base path the {@code Docket} entity is exposed at. */
    private static final String PATH = "/api/dockets";

    /** The title a docket is created with. */
    private static final String DRAFT = "Draft";

    /** The title the first client writes. */
    private static final String FIRST_TITLE = "First client's title";

    /** The title the second client writes. */
    private static final String SECOND_TITLE = "Second";

    /** The title property of the request and response bodies. */
    private static final String TITLE = "title";

    /** The version property the response body publishes. */
    private static final String VERSION = "version";

    /** The identifier property of the response body. */
    private static final String ID = "id";

    /** The conditional-write request header. */
    private static final String IF_MATCH = "If-Match";

    /** The body type of a JSON object. */
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT
        = new ParameterizedTypeReference<>() {};

    /** The randomly assigned reactive server port. */
    @LocalServerPort
    private int port;

    /** Mints the bearer token every request needs. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** The first client. */
    private WebTestClient first;

    /** The second client. */
    private WebTestClient second;

    @BeforeEach
    void bindClients() {

        first = AuthenticatedWebTestClients.boundTo(port, jwtTestFactory);
        second = AuthenticatedWebTestClients.boundTo(port, jwtTestFactory);
    }

    @Test
    void shouldPublishTheVersionInTheBodyAndAsTheEtagWhenReadingVersionedDocket() {

        final String path = PATH + "/" + create("Quarterly filing");

        final Map<String, Object> body = read(first, path);

        assertThat(body).as("the body carries the version the ETag names").containsKey(VERSION);
        assertThat(eTagOf(first, path)).as("a versioned docket is read with its version as the ETag").isNotNull();
    }

    @Test
    void shouldRefuseTheSecondClientsWriteWhenTheFirstOneWroteInBetween() {

        final String path = PATH + "/" + create(DRAFT);
        final String read = eTagOf(first, path);
        assertThat(eTagOf(second, path)).as("both clients read the same version").isEqualTo(read);

        update(first, path, read, FIRST_TITLE).expectStatus().isOk();
        update(second, path, read, "Second client's title").expectStatus().isEqualTo(HttpStatus.PRECONDITION_FAILED);

        assertThat(read(second, path)).as("the first client's write stands").containsEntry(TITLE, FIRST_TITLE);
    }

    @Test
    void shouldMoveTheVersionWhenWriteSucceeds() {

        final String path = PATH + "/" + create(DRAFT);
        final Object before = read(first, path).get(VERSION);

        update(first, path, eTagOf(first, path), "Revised").expectStatus().isOk();

        assertThat(read(first, path).get(VERSION)).as("the version moved with the write").isNotEqualTo(before);
    }

    @Test
    void shouldAcceptTheSecondClientsWriteWhenItRereadTheVersion() {

        final String path = PATH + "/" + create(DRAFT);
        update(first, path, eTagOf(first, path), "First").expectStatus().isOk();

        update(second, path, eTagOf(second, path), SECOND_TITLE).expectStatus().isOk();

        assertThat(read(first, path)).containsEntry(TITLE, SECOND_TITLE);
    }

    private String create(final String title) {

        final Map<String,
            Object> created = first.post()
                .uri(PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of(TITLE, title))
                .exchange()
                .expectStatus()
                .is2xxSuccessful()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(created).as("a created docket answers its representation").isNotNull();

        return String.valueOf(created.get(ID));
    }

    private static WebTestClient.ResponseSpec update(
        final WebTestClient caller, final String path, final String version, final String title) {

        return caller.put()
            .uri(path)
            .header(IF_MATCH, version)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(TITLE, title))
            .exchange();
    }

    private static Map<String, Object> read(final WebTestClient caller, final String path) {

        final Map<String,
            Object> body = caller.get()
                .uri(path)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(body).isNotNull();

        return body;
    }

    private static String eTagOf(final WebTestClient caller, final String path) {

        final HttpHeaders headers = caller.get()
            .uri(path)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(JSON_OBJECT)
            .returnResult()
            .getResponseHeaders();

        assertThat(headers.getETag()).isNotNull();

        return headers.getETag();
    }
}

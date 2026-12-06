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
 * End-to-end functional test of the HTTP cache policy ({@code @Cached(service = OFF)}) of a versioned, audited
 * reactive entity, against a real PostgreSQL through the generated WebFlux controller.
 *
 * <p>
 * The reactive stack has no service-tier cache, so the response header is the whole of {@code @Cached}: reads answer
 * {@code Cache-Control: max-age=300, public} with {@code Vary: Accept} next to their validators, a revalidation with
 * the {@code ETag} answers {@code 304 Not Modified} that still carries the policy, {@code If-None-Match} decides
 * alone when {@code If-Modified-Since} is also sent (RFC 9110 section 13.1.3), and every write reply forbids storing.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
class FolioHttpCacheFT {

    /** The base path the {@code Folio} entity is exposed at. */
    private static final String PATH = "/api/folios";

    /** The path template of a folio addressed by id. */
    private static final String BY_ID = PATH + "/{id}";

    /** The title property of the request and response bodies. */
    private static final String TITLE = "title";

    /** The identifier property of the response body. */
    private static final String ID = "id";

    /** The subject who reads and writes the folios. */
    private static final String ALICE = "folio-cache-alice";

    /** The policy the entity declares: five minutes, shared because the entity is neither secured nor owned. */
    private static final String POLICY = "max-age=300, public";

    /** The directive every write reply carries. */
    private static final String NO_STORE = "no-store";

    /** An entity tag no folio ever held. */
    private static final String UNHELD_TAG = "\"999999\"";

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

        caller = AuthenticatedWebTestClients.boundToSubject(port, jwtTestFactory, ALICE);
    }

    @Test
    void shouldAnswerThePolicyNextToTheValidatorsWhenReadingOneFolio() {

        final UUID id = create();

        final HttpHeaders headers = read(id).expectStatus().isOk().returnResult(JSON_OBJECT).getResponseHeaders();

        assertThat(headers.getCacheControl()).isEqualTo(POLICY);
        assertThat(headers.getVary()).contains(HttpHeaders.ACCEPT);
        assertThat(headers.getETag()).as("the cache revalidates with the version").isNotNull();
        assertThat(headers.getFirst(HttpHeaders.LAST_MODIFIED)).as("or with the audit instant").isNotNull();
    }

    @Test
    void shouldAnswerThePolicyOnThePage() {

        create();

        caller.get()
            .uri(PATH)
            .exchange()
            .expectStatus()
            .isOk()
            .expectHeader()
            .valueEquals(HttpHeaders.CACHE_CONTROL, POLICY);
    }

    @Test
    void shouldAnswerNotModifiedThatKeepsThePolicyWhenTheEntityTagStillMatches() {

        final UUID id = create();
        final String eTag = read(id).expectStatus().isOk().returnResult(JSON_OBJECT).getResponseHeaders().getETag();

        caller.get()
            .uri(BY_ID, id)
            .header(HttpHeaders.IF_NONE_MATCH, eTag)
            .exchange()
            .expectStatus()
            .isEqualTo(HttpStatus.NOT_MODIFIED)
            .expectHeader()
            .valueEquals(HttpHeaders.CACHE_CONTROL, POLICY)
            .expectHeader()
            .valueEquals(HttpHeaders.ETAG, eTag)
            .expectBody()
            .isEmpty();
    }

    @Test
    void shouldLetIfNoneMatchDecideAloneWhenIfModifiedSinceWouldAnswerNotModified() {

        final UUID id = create();
        final HttpHeaders read = read(id).expectStatus().isOk().returnResult(JSON_OBJECT).getResponseHeaders();
        final String lastModified = read.getFirst(HttpHeaders.LAST_MODIFIED);

        caller.get()
            .uri(BY_ID, id)
            .header(HttpHeaders.IF_NONE_MATCH, UNHELD_TAG)
            .header(HttpHeaders.IF_MODIFIED_SINCE, lastModified)
            .exchange()
            .expectStatus()
            .isOk()
            .expectHeader()
            .valueEquals(HttpHeaders.CACHE_CONTROL, POLICY);
    }

    @Test
    void shouldForbidStoringTheReplyOfEveryWrite() {

        final String title = unique();
        final Map<String,
            Object> created = caller.post()
                .uri(PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of(TITLE, title))
                .exchange()
                .expectStatus()
                .isCreated()
                .expectHeader()
                .valueEquals(HttpHeaders.CACHE_CONTROL, NO_STORE)
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();
        final UUID id = UUID.fromString(String.valueOf(created.get(ID)));

        caller.put()
            .uri(BY_ID, id)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(TITLE, unique()))
            .exchange()
            .expectStatus()
            .isOk()
            .expectHeader()
            .valueEquals(HttpHeaders.CACHE_CONTROL, NO_STORE);
        caller.patch()
            .uri(BY_ID, id)
            .contentType(MediaType.valueOf("application/merge-patch+json"))
            .bodyValue(Map.of(TITLE, unique()))
            .exchange()
            .expectStatus()
            .isOk()
            .expectHeader()
            .valueEquals(HttpHeaders.CACHE_CONTROL, NO_STORE);
        caller.delete()
            .uri(BY_ID, id)
            .exchange()
            .expectStatus()
            .isNoContent()
            .expectHeader()
            .valueEquals(HttpHeaders.CACHE_CONTROL, NO_STORE);
    }

    private WebTestClient.ResponseSpec read(final UUID id) {

        return caller.get().uri(BY_ID, id).exchange();
    }

    private UUID create() {

        final Map<String,
            Object> created = caller.post()
                .uri(PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of(TITLE, unique()))
                .exchange()
                .expectStatus()
                .isCreated()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(created).as("a created folio answers its representation").isNotNull();
        return UUID.fromString(String.valueOf(created.get(ID)));
    }

    // Each case names its folios with a title of its own, so no case sees another case's rows.
    private static String unique() {

        return "folio-cache-" + UUID.randomUUID();
    }
}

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

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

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
 * End-to-end functional test of the conditional writes (RFC 9110 sections 13.1 and 13.2) of a versioned, audited
 * reactive entity, against a real PostgreSQL through the generated WebFlux controller, reactive service and R2DBC
 * adapter.
 *
 * <p>
 * {@code PUT}, {@code PATCH} and {@code DELETE} answer the same way to the same headers: a stale {@code If-Match} or a
 * stale {@code If-Unmodified-Since} answers {@code 412 Precondition Failed} and leaves the row alone, a header that is
 * not an HTTP-date fails closed with {@code 412}, an id that addresses no row answers {@code 404}, and when both
 * headers are present {@code If-Match} decides alone - a stale date next to a current tag does not refuse the write
 * (section 13.1.4), and a current date next to a stale tag does not rescue it.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.TooManyMethods")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
class FolioConditionalWriteFT {

    /** The base path the {@code Folio} entity is exposed at. */
    private static final String PATH = "/api/folios";

    /** The path template of a folio addressed by id. */
    private static final String BY_ID = PATH + "/{id}";

    /** The title property of the request and response bodies. */
    private static final String TITLE = "title";

    /** The identifier property of the response body. */
    private static final String ID = "id";

    /** The subject who writes the folios. */
    private static final String ALICE = "folio-conditional-alice";

    /** An If-Match tag naming a version this folio never held. */
    private static final String UNHELD_TAG = "\"999\"";

    /** An If-Unmodified-Since value that is not an HTTP-date. */
    private static final String NOT_A_DATE = "yesterday";

    /** The media type of a JSON merge patch. */
    private static final MediaType MERGE_PATCH = MediaType.valueOf("application/merge-patch+json");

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
    void shouldRefuseDeleteWhenIfUnmodifiedSinceIsStale() {

        final ReadFolio folio = create();

        delete(folio, null, folio.dateBeforeLastModification()).expectStatus()
            .isEqualTo(HttpStatus.PRECONDITION_FAILED);
        assertStillThere(folio);
    }

    @Test
    void shouldRefuseDeleteWhenIfMatchIsStale() {

        final ReadFolio folio = create();

        delete(folio, UNHELD_TAG, null).expectStatus().isEqualTo(HttpStatus.PRECONDITION_FAILED);
        assertStillThere(folio);
    }

    @Test
    void shouldDeleteWhenIfUnmodifiedSinceIsCurrent() {

        final ReadFolio folio = create();

        delete(folio, null, folio.lastModified()).expectStatus().isNoContent();
        read(folio.id()).expectStatus().isNotFound();
    }

    @Test
    void shouldDeleteWhenIfMatchNamesTheCurrentVersion() {

        final ReadFolio folio = create();

        delete(folio, folio.eTag(), null).expectStatus().isNoContent();
        read(folio.id()).expectStatus().isNotFound();
    }

    @Test
    void shouldLetIfMatchDecideDeleteWhenTheTagIsCurrentAndTheDateIsStale() {

        final ReadFolio folio = create();

        delete(folio, folio.eTag(), folio.dateBeforeLastModification()).expectStatus().isNoContent();
        read(folio.id()).expectStatus().isNotFound();
    }

    @Test
    void shouldLetIfMatchDecideDeleteWhenTheTagIsStaleAndTheDateIsCurrent() {

        final ReadFolio folio = create();

        delete(folio, UNHELD_TAG, folio.lastModified()).expectStatus().isEqualTo(HttpStatus.PRECONDITION_FAILED);
        assertStillThere(folio);
    }

    @Test
    void shouldRefuseDeleteWhenIfUnmodifiedSinceIsNotAnHttpDate() {

        final ReadFolio folio = create();

        delete(folio, null, NOT_A_DATE).expectStatus().isEqualTo(HttpStatus.PRECONDITION_FAILED);
        assertStillThere(folio);
    }

    @Test
    void shouldAnswerNotFoundToConditionalDeleteOfUnknownFolio() {

        caller.delete()
            .uri(BY_ID, UUID.randomUUID())
            .header(HttpHeaders.IF_UNMODIFIED_SINCE, httpDate(Instant.now()))
            .exchange()
            .expectStatus()
            .isNotFound();
        caller.delete()
            .uri(BY_ID, UUID.randomUUID())
            .header(HttpHeaders.IF_MATCH, UNHELD_TAG)
            .exchange()
            .expectStatus()
            .isNotFound();
    }

    @Test
    void shouldDeleteUnconditionallyWhenNoPreconditionIsNamed() {

        final ReadFolio folio = create();

        delete(folio, null, null).expectStatus().isNoContent();
        read(folio.id()).expectStatus().isNotFound();
    }

    @Test
    void shouldLetIfMatchDecidePutWhenTheTagIsCurrentAndTheDateIsStale() {

        final ReadFolio folio = create();

        put(folio, folio.eTag(), folio.dateBeforeLastModification()).expectStatus().isOk();
    }

    @Test
    void shouldLetIfMatchDecidePutWhenTheTagIsStaleAndTheDateIsCurrent() {

        final ReadFolio folio = create();

        put(folio, UNHELD_TAG, folio.lastModified()).expectStatus().isEqualTo(HttpStatus.PRECONDITION_FAILED);
    }

    @Test
    void shouldRefusePutWhenIfUnmodifiedSinceIsNotAnHttpDate() {

        final ReadFolio folio = create();

        put(folio, null, NOT_A_DATE).expectStatus().isEqualTo(HttpStatus.PRECONDITION_FAILED);
    }

    @Test
    void shouldLetIfMatchDecidePatchWhenTheTagIsCurrentAndTheDateIsStale() {

        final ReadFolio folio = create();

        patch(folio, folio.eTag(), folio.dateBeforeLastModification()).expectStatus().isOk();
    }

    @Test
    void shouldLetIfMatchDecidePatchWhenTheTagIsStaleAndTheDateIsCurrent() {

        final ReadFolio folio = create();

        patch(folio, UNHELD_TAG, folio.lastModified()).expectStatus().isEqualTo(HttpStatus.PRECONDITION_FAILED);
    }

    @Test
    void shouldRefusePatchWhenIfUnmodifiedSinceIsNotAnHttpDate() {

        final ReadFolio folio = create();

        patch(folio, null, NOT_A_DATE).expectStatus().isEqualTo(HttpStatus.PRECONDITION_FAILED);
    }

    private
        WebTestClient.ResponseSpec delete(final ReadFolio folio, final String ifMatch, final String ifUnmodifiedSince) {

        return caller.delete().uri(BY_ID, folio.id()).headers(preconditions(ifMatch, ifUnmodifiedSince)).exchange();
    }

    private
        WebTestClient.ResponseSpec put(final ReadFolio folio, final String ifMatch, final String ifUnmodifiedSince) {

        return caller.put()
            .uri(BY_ID, folio.id())
            .headers(preconditions(ifMatch, ifUnmodifiedSince))
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(TITLE, unique()))
            .exchange();
    }

    private
        WebTestClient.ResponseSpec patch(final ReadFolio folio, final String ifMatch, final String ifUnmodifiedSince) {

        return caller.patch()
            .uri(BY_ID, folio.id())
            .headers(preconditions(ifMatch, ifUnmodifiedSince))
            .contentType(MERGE_PATCH)
            .bodyValue(Map.of(TITLE, unique()))
            .exchange();
    }

    private static Consumer<HttpHeaders> preconditions(final String ifMatch, final String ifUnmodifiedSince) {

        return headers -> {

            if (ifMatch != null) {

                headers.set(HttpHeaders.IF_MATCH, ifMatch);
            }

            if (ifUnmodifiedSince != null) {

                headers.set(HttpHeaders.IF_UNMODIFIED_SINCE, ifUnmodifiedSince);
            }
        };
    }

    private void assertStillThere(final ReadFolio folio) {

        read(folio.id()).expectStatus()
            .isOk()
            .expectBody(JSON_OBJECT)
            .value(body -> assertThat(body.get(TITLE)).as("the refused request left the folio as it was")
                .isEqualTo(folio.title()));
    }

    private WebTestClient.ResponseSpec read(final UUID id) {

        return caller.get().uri(BY_ID, id).exchange();
    }

    private ReadFolio create() {

        final String title = unique();
        final Map<String,
            Object> created = caller.post()
                .uri(PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of(TITLE, title))
                .exchange()
                .expectStatus()
                .isCreated()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(created).as("a created folio answers its representation").isNotNull();
        final UUID id = UUID.fromString(String.valueOf(created.get(ID)));
        final HttpHeaders headers = read(id).expectStatus().isOk().returnResult(JSON_OBJECT).getResponseHeaders();

        assertThat(headers.getETag()).as("a versioned folio is read with its version as the ETag").isNotNull();
        assertThat(headers.getFirst(HttpHeaders.LAST_MODIFIED)).as("an audited folio is read with Last-Modified")
            .isNotNull();

        return new ReadFolio(id, title, headers.getETag(), headers.getFirst(HttpHeaders.LAST_MODIFIED));
    }

    // Each case names its folios with a title of its own, so no case sees another case's rows.
    private static String unique() {

        return "folio-" + UUID.randomUUID();
    }

    private static String httpDate(final Instant instant) {

        return DateTimeFormatter.RFC_1123_DATE_TIME.format(instant.atZone(ZoneOffset.UTC));
    }

    /**
     * A folio as the caller last read it, with the validators the read answered.
     *
     * @param id           the identifier.
     * @param title        the title it was created with.
     * @param eTag         the {@code ETag} the read answered.
     * @param lastModified the {@code Last-Modified} the read answered.
     */
    private record ReadFolio(UUID id, String title, String eTag, String lastModified) {

        /**
         * A date an hour before the folio was last modified: a copy read at it is stale.
         *
         * @return the HTTP-date.
         */
        String dateBeforeLastModification() {

            return httpDate(ZonedDateTime.parse(lastModified, DateTimeFormatter.RFC_1123_DATE_TIME)
                .toInstant()
                .minus(1, ChronoUnit.HOURS));
        }
    }
}

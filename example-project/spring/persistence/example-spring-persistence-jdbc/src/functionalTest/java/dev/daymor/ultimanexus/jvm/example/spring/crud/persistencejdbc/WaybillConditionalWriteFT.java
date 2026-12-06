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

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test of the conditional writes (RFC 9110 sections 13.1 and 13.2) of a versioned, audited
 * entity on the blocking stack, against a real PostgreSQL through the generated MVC controller, service and JDBC
 * adapter.
 *
 * <p>
 * {@code PUT}, {@code PATCH} and {@code DELETE} answer the same way to the same headers, and the same way as the
 * reactive stack: a stale {@code If-Match} or a stale {@code If-Unmodified-Since} answers {@code 412 Precondition
 * Failed} and leaves the row alone, a header that is not an HTTP-date fails closed with {@code 412}, an id that
 * addresses no row answers {@code 404}, and when both headers are present {@code If-Match} decides alone - a stale
 * date next to a current tag does not refuse the write (section 13.1.4), and a current date next to a stale tag does
 * not rescue it.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.TooManyMethods")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(PostgresContainerTestConfig.class)
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
class WaybillConditionalWriteFT {

    /** The base path the {@code Waybill} entity is exposed at. */
    private static final String PATH = "/api/waybills";

    /** The path template of a waybill addressed by id. */
    private static final String BY_ID = PATH + "/{id}";

    /** The number property of the request and response bodies. */
    private static final String NUMBER = "number";

    /** The identifier property of the response body. */
    private static final String ID = "id";

    /** An If-Match tag naming a version this waybill never held. */
    private static final String UNHELD_TAG = "\"999\"";

    /** An If-Unmodified-Since value that is not an HTTP-date. */
    private static final String NOT_A_DATE = "yesterday";

    /** The merge-patch media type. */
    private static final MediaType MERGE_PATCH = MediaType.valueOf("application/merge-patch+json");

    /** The body type of a JSON object. */
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT
        = new ParameterizedTypeReference<>() {

        };

    /** Drives the running application over HTTP. */
    @Autowired
    private RestTestClient client;

    @Test
    void shouldRefuseDeleteWhenIfUnmodifiedSinceIsStale() {

        final ReadWaybill waybill = create();

        delete(waybill.id(), null, waybill.dateBeforeLastModification()).expectStatus()
            .isEqualTo(HttpStatus.PRECONDITION_FAILED);
        assertStillThere(waybill);
    }

    @Test
    void shouldRefuseDeleteWhenIfMatchIsStale() {

        final ReadWaybill waybill = create();

        delete(waybill.id(), UNHELD_TAG, null).expectStatus().isEqualTo(HttpStatus.PRECONDITION_FAILED);
        assertStillThere(waybill);
    }

    @Test
    void shouldDeleteWhenIfUnmodifiedSinceIsCurrent() {

        final ReadWaybill waybill = create();

        delete(waybill.id(), null, waybill.lastModified()).expectStatus().isNoContent();
        read(waybill.id()).expectStatus().isNotFound();
    }

    @Test
    void shouldLetIfMatchDecideDeleteWhenTheTagIsCurrentAndTheDateIsStale() {

        final ReadWaybill waybill = create();

        delete(waybill.id(), waybill.eTag(), waybill.dateBeforeLastModification()).expectStatus().isNoContent();
        read(waybill.id()).expectStatus().isNotFound();
    }

    @Test
    void shouldLetIfMatchDecideDeleteWhenTheTagIsStaleAndTheDateIsCurrent() {

        final ReadWaybill waybill = create();

        delete(waybill.id(), UNHELD_TAG, waybill.lastModified()).expectStatus()
            .isEqualTo(HttpStatus.PRECONDITION_FAILED);
        assertStillThere(waybill);
    }

    @Test
    void shouldRefuseDeleteWhenIfUnmodifiedSinceIsNotAnHttpDate() {

        final ReadWaybill waybill = create();

        delete(waybill.id(), null, NOT_A_DATE).expectStatus().isEqualTo(HttpStatus.PRECONDITION_FAILED);
        assertStillThere(waybill);
    }

    @Test
    void shouldAnswerNotFoundToConditionalDeleteOfUnknownWaybill() {

        delete(UUID.randomUUID().toString(), null, httpDate(Instant.now())).expectStatus().isNotFound();
        delete(UUID.randomUUID().toString(), UNHELD_TAG, null).expectStatus().isNotFound();
    }

    @Test
    void shouldLetIfMatchDecidePutWhenTheTagIsCurrentAndTheDateIsStale() {

        final ReadWaybill waybill = create();

        put(waybill.id(), waybill.eTag(), waybill.dateBeforeLastModification()).expectStatus().isOk();
    }

    @Test
    void shouldLetIfMatchDecidePutWhenTheTagIsStaleAndTheDateIsCurrent() {

        final ReadWaybill waybill = create();

        put(waybill.id(), UNHELD_TAG, waybill.lastModified()).expectStatus().isEqualTo(HttpStatus.PRECONDITION_FAILED);
    }

    @Test
    void shouldRefusePutWhenIfUnmodifiedSinceIsStale() {

        final ReadWaybill waybill = create();

        put(waybill.id(), null, waybill.dateBeforeLastModification()).expectStatus()
            .isEqualTo(HttpStatus.PRECONDITION_FAILED);
        assertStillThere(waybill);
    }

    @Test
    void shouldRefusePutWhenIfUnmodifiedSinceIsNotAnHttpDate() {

        final ReadWaybill waybill = create();

        put(waybill.id(), null, NOT_A_DATE).expectStatus().isEqualTo(HttpStatus.PRECONDITION_FAILED);
    }

    @Test
    void shouldAnswerNotFoundToConditionalPutOfUnknownWaybill() {

        put(UUID.randomUUID().toString(), UNHELD_TAG, null).expectStatus().isNotFound();
        put(UUID.randomUUID().toString(), null, httpDate(Instant.now())).expectStatus().isNotFound();
    }

    @Test
    void shouldLetIfMatchDecidePatchWhenTheTagIsCurrentAndTheDateIsStale() {

        final ReadWaybill waybill = create();

        patch(waybill.id(), waybill.eTag(), waybill.dateBeforeLastModification()).expectStatus().isOk();
    }

    @Test
    void shouldLetIfMatchDecidePatchWhenTheTagIsStaleAndTheDateIsCurrent() {

        final ReadWaybill waybill = create();

        patch(waybill.id(), UNHELD_TAG, waybill.lastModified()).expectStatus()
            .isEqualTo(HttpStatus.PRECONDITION_FAILED);
    }

    @Test
    void shouldRefusePatchWhenIfUnmodifiedSinceIsNotAnHttpDate() {

        final ReadWaybill waybill = create();

        patch(waybill.id(), null, NOT_A_DATE).expectStatus().isEqualTo(HttpStatus.PRECONDITION_FAILED);
    }

    @Test
    void shouldAnswerNotFoundToConditionalPatchOfUnknownWaybill() {

        patch(UUID.randomUUID().toString(), UNHELD_TAG, null).expectStatus().isNotFound();
    }

    private RestTestClient.ResponseSpec delete(final String id, final String ifMatch, final String ifUnmodifiedSince) {

        return client.delete().uri(BY_ID, id).headers(preconditions(ifMatch, ifUnmodifiedSince)).exchange();
    }

    private RestTestClient.ResponseSpec put(final String id, final String ifMatch, final String ifUnmodifiedSince) {

        return client.put()
            .uri(BY_ID, id)
            .headers(preconditions(ifMatch, ifUnmodifiedSince))
            .contentType(MediaType.APPLICATION_JSON)
            .body(body(unique()))
            .exchange();
    }

    private RestTestClient.ResponseSpec patch(final String id, final String ifMatch, final String ifUnmodifiedSince) {

        return client.patch()
            .uri(BY_ID, id)
            .headers(preconditions(ifMatch, ifUnmodifiedSince))
            .contentType(MERGE_PATCH)
            .body(body(unique()))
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

    private void assertStillThere(final ReadWaybill waybill) {

        final Map<String, Object> body
            = read(waybill.id()).expectStatus().isOk().expectBody(JSON_OBJECT).returnResult().getResponseBody();

        assertThat(body).as("the refused request left the waybill as it was").containsEntry(NUMBER, waybill.number());
    }

    private RestTestClient.ResponseSpec read(final String id) {

        return client.get().uri(BY_ID, id).exchange();
    }

    private ReadWaybill create() {

        final String number = unique();
        final Map<String,
            Object> created = client.post()
                .uri(PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body(number))
                .exchange()
                .expectStatus()
                .isCreated()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(created).as("a created waybill answers its representation").isNotNull();
        final String id = String.valueOf(created.get(ID));
        final HttpHeaders headers
            = read(id).expectStatus().isOk().expectBody(JSON_OBJECT).returnResult().getResponseHeaders();

        assertThat(headers.getETag()).as("a versioned waybill is read with its version as the ETag").isNotNull();
        assertThat(headers.getFirst(HttpHeaders.LAST_MODIFIED)).as("an audited waybill is read with Last-Modified")
            .isNotNull();

        return new ReadWaybill(id, number, headers.getETag(), headers.getFirst(HttpHeaders.LAST_MODIFIED));
    }

    private static String body(final String number) {

        return "{\"number\":\"" + number + "\"}";
    }

    // Each case names its waybills with a number of its own, so no case sees another case's rows.
    private static String unique() {

        return "waybill-" + UUID.randomUUID();
    }

    private static String httpDate(final Instant instant) {

        return DateTimeFormatter.RFC_1123_DATE_TIME.format(instant.atZone(ZoneOffset.UTC));
    }

    /**
     * A waybill as the caller last read it, with the validators the read answered.
     *
     * @param id           the identifier.
     * @param number       the number it was created with.
     * @param eTag         the {@code ETag} the read answered.
     * @param lastModified the {@code Last-Modified} the read answered.
     */
    private record ReadWaybill(String id, String number, String eTag, String lastModified) {

        /**
         * A date an hour before the waybill was last modified: a copy read at it is stale.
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

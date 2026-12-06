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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.query.Query;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test of the audit columns of an auditable reactive entity, against a real PostgreSQL through
 * the generated WebFlux controller, reactive service and R2DBC adapter.
 *
 * <p>
 * The cases decide what {@code auditable = true} promises on this store: a created row records when and by whom it was
 * created and last modified, from the same mark, the author being the signed-in principal read from the Reactor context
 * of the request; a rewrite and a patch by someone else move the last-modification columns and leave the creation
 * columns where they were; the {@code Last-Modified} a read answers is the recorded last-modification instant, and
 * {@code If-Modified-Since} and {@code If-Unmodified-Since} are decided against it; and no member of the request can
 * set
 * an audit column.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
class FolioAuditFT {

    /** The base path the {@code Folio} entity is exposed at. */
    private static final String PATH = "/api/folios";

    /** The path template of a folio addressed by id. */
    private static final String BY_ID = PATH + "/{id}";

    /** The title property of the request and response bodies. */
    private static final String TITLE = "title";

    /** The identifier property of the response body. */
    private static final String ID = "id";

    /** The conditional-write request header. */
    private static final String IF_MATCH = "If-Match";

    /** The subject who creates the folios. */
    private static final String ALICE = "folio-alice";

    /** The subject who rewrites and patches the folios. */
    private static final String BOB = "folio-bob";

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

    /** Reads the audit columns the application stored. */
    @Autowired
    private R2dbcEntityTemplate template;

    /** The caller who creates. */
    private WebTestClient alice;

    /** The caller who modifies what the first one created. */
    private WebTestClient bob;

    @BeforeEach
    void bindClients() {

        alice = AuthenticatedWebTestClients.boundToSubject(port, jwtTestFactory, ALICE);
        bob = AuthenticatedWebTestClients.boundToSubject(port, jwtTestFactory, BOB);
    }

    @Test
    void shouldRecordWhenAndByWhomFolioWasCreatedAndLastModifiedFromOneMark() {

        final UUID id = create(unique());

        final FolioEntity stored = stored(id);

        assertThat(stored.getCreatedAt()).isNotNull();
        assertThat(stored.getLastModifiedAt()).as("a new row is created and last modified by the same write")
            .isEqualTo(stored.getCreatedAt());
        assertThat(stored.getCreatedBy()).as("the author is the signed-in principal").isEqualTo(ALICE);
        assertThat(stored.getLastModifiedBy()).isEqualTo(ALICE);
    }

    @Test
    void shouldMoveLastModifiedAndKeepCreatedWhenAnotherAuthorRewrites() {

        final UUID id = create(unique());
        final FolioEntity created = stored(id);

        bob.put()
            .uri(BY_ID, id)
            .header(IF_MATCH, eTagOf(bob, id))
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(TITLE, unique()))
            .exchange()
            .expectStatus()
            .isOk();
        final FolioEntity rewritten = stored(id);

        assertThat(rewritten.getCreatedAt()).as("the creation instant is written once")
            .isEqualTo(created.getCreatedAt());
        assertThat(rewritten.getCreatedBy()).isEqualTo(ALICE);
        assertThat(rewritten.getLastModifiedAt()).as("the rewrite moved the last-modification instant")
            .isAfter(created.getLastModifiedAt());
        assertThat(rewritten.getLastModifiedBy()).isEqualTo(BOB);
    }

    @Test
    void shouldMoveLastModifiedAndKeepCreatedWhenAnotherAuthorPatches() {

        final UUID id = create(unique());
        final FolioEntity created = stored(id);

        bob.patch()
            .uri(BY_ID, id)
            .contentType(MERGE_PATCH)
            .bodyValue(Map.of(TITLE, unique()))
            .exchange()
            .expectStatus()
            .isOk();
        final FolioEntity patched = stored(id);

        assertThat(patched.getCreatedAt()).isEqualTo(created.getCreatedAt());
        assertThat(patched.getCreatedBy()).isEqualTo(ALICE);
        assertThat(patched.getLastModifiedAt()).isAfter(created.getLastModifiedAt());
        assertThat(patched.getLastModifiedBy()).isEqualTo(BOB);
    }

    @Test
    void shouldAnswerTheRecordedLastModifiedInstantOnReadAndOnRewrite() {

        final UUID id = create(unique());

        final Instant read = lastModifiedOf(alice.get().uri(BY_ID, id).exchange().expectStatus().isOk());

        assertThat(read).as("the validator is the recorded instant, to the second HTTP dates keep")
            .isEqualTo(stored(id).getLastModifiedAt().truncatedTo(ChronoUnit.SECONDS));

        final Instant written = lastModifiedOf(bob.put()
            .uri(BY_ID, id)
            .header(IF_MATCH, eTagOf(bob, id))
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(TITLE, unique()))
            .exchange()
            .expectStatus()
            .isOk());

        assertThat(written).as("a rewrite answers the instant it stamped")
            .isEqualTo(stored(id).getLastModifiedAt().truncatedTo(ChronoUnit.SECONDS));
    }

    @Test
    void shouldAnswerNotModifiedWhenIfModifiedSinceIsTheRecordedInstant() {

        final UUID id = create(unique());
        final String lastModified = alice.get()
            .uri(BY_ID, id)
            .exchange()
            .expectStatus()
            .isOk()
            .returnResult(JSON_OBJECT)
            .getResponseHeaders()
            .getFirst(HttpHeaders.LAST_MODIFIED);

        alice.get()
            .uri(BY_ID, id)
            .header(HttpHeaders.IF_MODIFIED_SINCE, lastModified)
            .exchange()
            .expectStatus()
            .isNotModified();
    }

    @Test
    void shouldRefusePatchWhenIfUnmodifiedSinceIsOlderThanTheRecordedInstant() {

        final UUID id = create(unique());
        final String before = DateTimeFormatter.RFC_1123_DATE_TIME
            .format(stored(id).getLastModifiedAt().minus(1, ChronoUnit.HOURS).atZone(ZoneOffset.UTC));

        bob.patch()
            .uri(BY_ID, id)
            .header(HttpHeaders.IF_UNMODIFIED_SINCE, before)
            .contentType(MERGE_PATCH)
            .bodyValue(Map.of(TITLE, unique()))
            .exchange()
            .expectStatus()
            .isEqualTo(HttpStatus.PRECONDITION_FAILED);
        assertThat(stored(id).getLastModifiedBy()).as("the refused patch left the row alone").isEqualTo(ALICE);
    }

    @Test
    void shouldAcceptPatchWhenIfUnmodifiedSinceIsTheRecordedInstant() {

        final UUID id = create(unique());
        final String current = DateTimeFormatter.RFC_1123_DATE_TIME
            .format(stored(id).getLastModifiedAt().plus(1, ChronoUnit.SECONDS).atZone(ZoneOffset.UTC));

        bob.patch()
            .uri(BY_ID, id)
            .header(HttpHeaders.IF_UNMODIFIED_SINCE, current)
            .contentType(MERGE_PATCH)
            .bodyValue(Map.of(TITLE, unique()))
            .exchange()
            .expectStatus()
            .isOk();
        assertThat(stored(id).getLastModifiedBy()).isEqualTo(BOB);
    }

    @Test
    void shouldRefusePutWhenIfUnmodifiedSinceIsOlderThanTheRecordedInstant() {

        final UUID id = create(unique());
        final String before = DateTimeFormatter.RFC_1123_DATE_TIME
            .format(stored(id).getLastModifiedAt().minus(1, ChronoUnit.HOURS).atZone(ZoneOffset.UTC));

        bob.put()
            .uri(BY_ID, id)
            .header(HttpHeaders.IF_UNMODIFIED_SINCE, before)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(TITLE, unique()))
            .exchange()
            .expectStatus()
            .isEqualTo(HttpStatus.PRECONDITION_FAILED);
        assertThat(stored(id).getLastModifiedBy()).as("the refused rewrite left the row alone").isEqualTo(ALICE);
    }

    @Test
    void shouldAcceptPutWhenIfUnmodifiedSinceIsAfterTheRecordedInstant() {

        final UUID id = create(unique());
        final String current = DateTimeFormatter.RFC_1123_DATE_TIME
            .format(stored(id).getLastModifiedAt().plus(1, ChronoUnit.SECONDS).atZone(ZoneOffset.UTC));

        bob.put()
            .uri(BY_ID, id)
            .header(HttpHeaders.IF_UNMODIFIED_SINCE, current)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(TITLE, unique()))
            .exchange()
            .expectStatus()
            .isOk();
        assertThat(stored(id).getLastModifiedBy()).isEqualTo(BOB);
    }

    @Test
    void shouldRefusePutOfAnUnknownFolioWhenIfUnmodifiedSinceIsGiven() {

        bob.put()
            .uri(BY_ID, UUID.randomUUID())
            .header(HttpHeaders.IF_UNMODIFIED_SINCE,
                DateTimeFormatter.RFC_1123_DATE_TIME.format(Instant.now().atZone(ZoneOffset.UTC)))
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(TITLE, unique()))
            .exchange()
            .expectStatus()
            .isNotFound();
    }

    @Test
    void shouldRefuseRequestThatNamesAnAuditColumn() {

        alice.post()
            .uri(PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(TITLE, unique(), "createdBy", "mallory"))
            .exchange()
            .expectStatus()
            .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    private UUID create(final String title) {

        final Map<String,
            Object> created = alice.post()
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

        return UUID.fromString(String.valueOf(created.get(ID)));
    }

    private FolioEntity stored(final UUID id) {

        final FolioEntity row = template.selectOne(Query.query(Criteria.where(ID).is(id)), FolioEntity.class).block();

        assertThat(row).as("the folio is stored").isNotNull();

        return row;
    }

    private static String eTagOf(final WebTestClient caller, final UUID id) {

        final String eTag = caller.get()
            .uri(BY_ID, id)
            .exchange()
            .expectStatus()
            .isOk()
            .returnResult(JSON_OBJECT)
            .getResponseHeaders()
            .getETag();

        assertThat(eTag).as("a versioned folio is read with its version as the ETag").isNotNull();

        return eTag;
    }

    private static Instant lastModifiedOf(final WebTestClient.ResponseSpec response) {

        final String header
            = response.returnResult(JSON_OBJECT).getResponseHeaders().getFirst(HttpHeaders.LAST_MODIFIED);

        assertThat(header).as("the response answers the Last-Modified validator").isNotBlank();

        return ZonedDateTime.parse(header, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant();
    }

    // Each case names its folios with a title of its own, so no case sees another case's rows.
    private static String unique() {

        return "folio-" + UUID.randomUUID();
    }
}

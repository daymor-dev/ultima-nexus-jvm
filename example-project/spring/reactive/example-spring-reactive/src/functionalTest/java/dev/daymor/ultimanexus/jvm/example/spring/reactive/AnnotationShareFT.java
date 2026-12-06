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

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves, between three couriers holding the same role, that a read grant opens an annotation to the courier a share
 * names, that the second subject of the share drives only its own transitions, and that revoking removes the access
 * on the next request.
 *
 * <p>
 * Every case asserts both halves: the courier the declaration admits reads the row <em>and</em> a stranger still gets
 * {@code 404}, because a refusal alone is also what a stack that admits nobody answers.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class, CourierFixtures.class
})
@SuppressWarnings("PMD.TooManyMethods")
class AnnotationShareFT {

    /** The status of a request that found the row. */
    private static final int OK = 200;

    /** The status of a request that found nothing it may reach. */
    private static final int NOT_FOUND = 404;

    /** The text {@code annotation}, which several cases share. */
    private static final String ANNOTATION_KEY = "annotation";

    /** The text {@code accept}, which several cases share. */
    private static final String ACCEPT = "accept";

    /** The text {@code revoke}, which several cases share. */
    private static final String REVOKE = "revoke";

    /** The text {@code ACCEPTED}, which several cases share. */
    private static final String ACCEPTED_STATE = "ACCEPTED";

    /** The text {@code ?noteStartsWith=}, which several cases share. */
    private static final String BY_NOTE = "?noteStartsWith=";

    /** The text {@code ?inviteeStartsWith=}, which several cases share. */
    private static final String BY_INVITEE = "?inviteeStartsWith=";

    /** The text {@code inviter}, which several cases share. */
    private static final String INVITER_KEY = "inviter";

    /** The text {@code invitee}, which several cases share. */
    private static final String INVITEE_KEY = "invitee";

    /** The text {@code status}, which several cases share. */
    private static final String STATUS_KEY = "status";

    /** The text {@code owner}, a field the preview must not carry. */
    private static final String OWNER_KEY = "owner";

    /** The annotations' collection endpoint. */
    private static final String ANNOTATIONS = "/api/annotations";

    /** The path of the preview list. */
    private static final String PREVIEWS = "/previews";

    /** The path suffix of the preview of one row. */
    private static final String PREVIEW = "/preview";

    /** The annotations' by-id endpoint. */
    private static final String ANNOTATION = "/api/annotations/{id}";

    /** The shares' collection endpoint. */
    private static final String SHARES = "/api/annotation-shares";

    /** The shares' by-id endpoint. */
    private static final String SHARE = "/api/annotation-shares/{id}";

    /** A transition endpoint of one share. */
    private static final String TRANSITION_PATH = "/api/annotation-shares/{id}/{event}";

    /** The inviter, who owns the annotation. */
    private static final String ALICE = "share-alice";

    /** The invitee. */
    private static final String BOB = "share-bob";

    /** A courier nobody invited. */
    private static final String CAROL = "share-carol";

    /** The JSON path of a response's status. */
    private static final String STATUS = "$.status";

    /** The JSON path of a response's note. */
    private static final String NOTE = "$.note";

    /** A courier who owns nothing and must never be able to open an annotation to anybody. */
    private static final String MALLORY = "share-mallory";

    /** The callers every case drives the application as. */
    @Autowired
    private CourierFixtures couriers;

    /** Writes share rows the way an old release or a script would, around the generated surface. */
    @Autowired
    private DatabaseClient database;

    @Test
    void shouldNotShowTheAnnotationToTheInviteeUntilTheyAccept() {

        final String annotation = couriers.createAnnotationAs(ALICE, false);
        final String share = invite(annotation, BOB);

        assertThat(statusOf(ALICE, ANNOTATION, annotation)).isEqualTo(OK);
        assertThat(statusOf(BOB, ANNOTATION, annotation)).isEqualTo(NOT_FOUND);

        transition(BOB, share, ACCEPT).expectStatus().isOk().expectBody().jsonPath(STATUS).isEqualTo(ACCEPTED_STATE);

        assertThat(statusOf(BOB, ANNOTATION, annotation)).isEqualTo(OK);
        assertThat(statusOf(CAROL, ANNOTATION, annotation)).isEqualTo(NOT_FOUND);
    }

    @Test
    void shouldListAndCountTheGrantedAnnotationForTheInviteeOnly() {

        final String annotation = couriers.createAnnotationAs(ALICE, false);
        transition(BOB, invite(annotation, BOB), ACCEPT).expectStatus().isOk();

        final String note = noteOf(annotation);

        assertThat(bodyOf(BOB, ANNOTATIONS + BY_NOTE + note)).contains(annotation);
        assertThat(bodyOf(CAROL, ANNOTATIONS + BY_NOTE + note)).doesNotContain(annotation);
        assertThat(bodyOf(ALICE, ANNOTATIONS + BY_NOTE + note)).contains(annotation);
        assertThat(countOf(BOB, note)).isEqualTo(1);
        assertThat(countOf(CAROL, note)).isZero();
    }

    @Test
    void shouldKeepTheGrantReadOnly() {

        final String annotation = couriers.createAnnotationAs(ALICE, false);
        transition(BOB, invite(annotation, BOB), ACCEPT).expectStatus().isOk();

        couriers.clientFor(BOB)
            .put()
            .uri(ANNOTATION, annotation)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of("note", "taken over", OWNER_KEY, BOB))
            .exchange()
            .expectStatus()
            .isNotFound();
        couriers.clientFor(BOB).delete().uri(ANNOTATION, annotation).exchange().expectStatus().isNotFound();
        couriers.clientFor(ALICE)
            .get()
            .uri(ANNOTATION, annotation)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(NOTE)
            .value(note -> assertThat(String.valueOf(note)).startsWith("Annotation"));
    }

    @Test
    void shouldRemoveTheAccessAtOnceWhenTheInviterRevokes() {

        final String annotation = couriers.createAnnotationAs(ALICE, false);
        final String share = invite(annotation, BOB);
        transition(BOB, share, ACCEPT).expectStatus().isOk();
        assertThat(statusOf(BOB, ANNOTATION, annotation)).isEqualTo(OK);

        transition(ALICE, share, REVOKE).expectStatus().isOk().expectBody().jsonPath(STATUS).isEqualTo("REVOKED");

        assertThat(statusOf(BOB, ANNOTATION, annotation)).isEqualTo(NOT_FOUND);
        assertThat(statusOf(ALICE, ANNOTATION, annotation)).isEqualTo(OK);
    }

    @Test
    void shouldNotOpenTheAnnotationWhenTheInviteeDeclines() {

        final String annotation = couriers.createAnnotationAs(ALICE, false);
        final String share = invite(annotation, BOB);

        transition(BOB, share, "decline").expectStatus().isOk().expectBody().jsonPath(STATUS).isEqualTo("DECLINED");

        assertThat(statusOf(BOB, ANNOTATION, annotation)).isEqualTo(NOT_FOUND);
    }

    @Test
    void shouldLetTheInviteeReadTheirInvitationAndNobodyElse() {

        final String share = invite(couriers.createAnnotationAs(ALICE, false), BOB);

        assertThat(statusOf(BOB, SHARE, share)).isEqualTo(OK);
        assertThat(statusOf(ALICE, SHARE, share)).isEqualTo(OK);
        assertThat(statusOf(CAROL, SHARE, share)).isEqualTo(NOT_FOUND);
        assertThat(bodyOf(BOB, SHARES + BY_INVITEE + BOB)).contains(share);
        assertThat(bodyOf(CAROL, SHARES + BY_INVITEE + BOB)).doesNotContain(share);
    }

    @Test
    void shouldLetOnlyTheInviteeAcceptAndOnlyTheInviterRevoke() {

        final String annotation = couriers.createAnnotationAs(ALICE, false);
        final String share = invite(annotation, BOB);

        transition(ALICE, share, ACCEPT).expectStatus().isNotFound();
        transition(CAROL, share, ACCEPT).expectStatus().isNotFound();
        transition(BOB, share, ACCEPT).expectStatus().isOk();
        transition(BOB, share, REVOKE).expectStatus().isNotFound();
        transition(CAROL, share, REVOKE).expectStatus().isNotFound();

        assertThat(statusOf(BOB, ANNOTATION, annotation)).isEqualTo(OK);
    }

    @Test
    void shouldKeepTheInviteeFromChangingOrDeletingTheirInvitation() {

        final String share = invite(couriers.createAnnotationAs(ALICE, false), BOB);

        couriers.clientFor(BOB).delete().uri(SHARE, share).exchange().expectStatus().isNotFound();
        couriers.clientFor(BOB)
            .put()
            .uri(SHARE, share)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(INVITER_KEY, BOB, INVITEE_KEY, BOB, STATUS_KEY, ACCEPTED_STATE))
            .exchange()
            .expectStatus()
            .isNotFound();
        assertThat(statusOf(ALICE, SHARE, share)).isEqualTo(OK);
    }

    @Test
    void shouldShowOnlyThePreviewFieldsToTheInviteeBeforeTheyAccept() {

        final String annotation = couriers.createAnnotationAs(ALICE, false);
        invite(annotation, BOB);

        final String detail = bodyOf(BOB, ANNOTATIONS + '/' + annotation + PREVIEW);

        assertThat(detail).contains(annotation)
            .contains(noteOf(annotation))
            .doesNotContain(ALICE)
            .doesNotContain(OWNER_KEY)
            .doesNotContain("published");
        assertThat(bodyOf(BOB, ANNOTATIONS + PREVIEWS)).contains(annotation).doesNotContain(ALICE);
        assertThat(statusOf(BOB, ANNOTATION, annotation)).isEqualTo(NOT_FOUND);
    }

    @Test
    void shouldShowThePreviewToNobodyButTheInvitee() {

        final String annotation = couriers.createAnnotationAs(ALICE, false);
        invite(annotation, BOB);

        assertThat(statusOf(CAROL, ANNOTATION + PREVIEW, annotation)).isEqualTo(NOT_FOUND);
        assertThat(statusOf(ALICE, ANNOTATION + PREVIEW, annotation)).isEqualTo(NOT_FOUND);
        assertThat(bodyOf(CAROL, ANNOTATIONS + PREVIEWS)).doesNotContain(annotation);
    }

    @Test
    void shouldReplaceThePreviewByTheWholeRowOnceTheInviteeAccepts() {

        final String annotation = couriers.createAnnotationAs(ALICE, false);
        final String share = invite(annotation, BOB);
        assertThat(statusOf(BOB, ANNOTATION + PREVIEW, annotation)).isEqualTo(OK);

        transition(BOB, share, ACCEPT).expectStatus().isOk();

        assertThat(statusOf(BOB, ANNOTATION, annotation)).isEqualTo(OK);
        assertThat(statusOf(BOB, ANNOTATION + PREVIEW, annotation)).isEqualTo(NOT_FOUND);
        assertThat(bodyOf(BOB, ANNOTATIONS + PREVIEWS)).doesNotContain(annotation);
    }

    @Test
    void shouldEndThePreviewWhenTheInviterWithdraws() {

        final String annotation = couriers.createAnnotationAs(ALICE, false);
        final String share = invite(annotation, BOB);

        transition(ALICE, share, "withdraw").expectStatus().isOk();

        assertThat(statusOf(BOB, ANNOTATION + PREVIEW, annotation)).isEqualTo(NOT_FOUND);
    }

    private String invite(final String annotation, final String invitee) {

        return CourierFixtures.idOf(inviteAs(ALICE, annotation, invitee));
    }

    private WebTestClient.ResponseSpec transition(final String subject, final String share, final String event) {

        return couriers.clientFor(subject).post().uri(TRANSITION_PATH, share, event).exchange();
    }

    private int statusOf(final String subject, final String template, final String id) {

        return couriers.clientFor(subject)
            .get()
            .uri(template, id)
            .exchange()
            .returnResult(String.class)
            .getStatus()
            .value();
    }

    private String noteOf(final String annotation) {

        final StringBuilder note = new StringBuilder();

        couriers.clientFor(ALICE)
            .get()
            .uri(ANNOTATION, annotation)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(NOTE)
            .value(note::append);
        return note.toString();
    }

    private long countOf(final String subject, final String note) {

        return Long.parseLong(CourierFixtures.textOf(couriers.clientFor(subject)
            .get()
            .uri(ANNOTATIONS + "/count?noteStartsWith=" + note)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .returnResult()
            .getResponseBody()).trim());
    }

    private String bodyOf(final String subject, final String path) {

        return CourierFixtures.textOf(couriers.clientFor(subject)
            .get()
            .uri(path)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .returnResult()
            .getResponseBody());
    }

    @Test
    void shouldRefuseOneGranteeCreatingOneShareNamingTheAnnotationTheyWereGranted() {

        final String annotation = couriers.createAnnotationAs(ALICE, false);
        transition(BOB, invite(annotation, BOB), ACCEPT).expectStatus().isOk();

        inviteAs(BOB, annotation, CAROL).expectStatus().isNotFound();

        assertThat(statusOf(CAROL, ANNOTATION, annotation)).isEqualTo(NOT_FOUND);
        assertThat(statusOf(BOB, ANNOTATION, annotation)).isEqualTo(OK);
    }

    @Test
    void shouldRefuseOneReaderOfOnePublishedAnnotationCreatingOneShareForIt() {

        final String annotation = couriers.createAnnotationAs(ALICE, true);

        assertThat(statusOf(BOB, ANNOTATION, annotation)).isEqualTo(OK);
        inviteAs(BOB, annotation, CAROL).expectStatus().isNotFound();
        assertThat(bodyOf(CAROL, SHARES + BY_INVITEE + CAROL)).doesNotContain(annotation);
    }

    @Test
    void shouldStillLetTheOwnerOfOnePublishedAnnotationCreateOneShareForIt() {

        final String annotation = couriers.createAnnotationAs(ALICE, true);

        transition(BOB, invite(annotation, BOB), ACCEPT).expectStatus().isOk();
        assertThat(statusOf(BOB, ANNOTATION, annotation)).isEqualTo(OK);
    }

    @Test
    void shouldGrantNothingForOneShareRowWrittenByWhoeverDoesNotOwnTheAnnotation() {

        final String annotation = couriers.createAnnotationAs(ALICE, false);

        insertAcceptedShare(annotation, MALLORY, BOB);

        assertThat(statusOf(BOB, ANNOTATION, annotation)).isEqualTo(NOT_FOUND);
    }

    @Test
    void shouldHonourOneShareRowWrittenDirectlyByTheOwnerOfTheAnnotation() {

        final String annotation = couriers.createAnnotationAs(ALICE, false);

        insertAcceptedShare(annotation, ALICE, BOB);

        assertThat(statusOf(BOB, ANNOTATION, annotation)).isEqualTo(OK);
    }

    private void insertAcceptedShare(final String annotation, final String issuer, final String invitee) {

        database
            .sql("INSERT INTO annotation_share (id, annotation_id, inviter, invitee, status) "
                + "VALUES (:id, :annotation, :inviter, :invitee, 'ACCEPTED')")
            .bind("id", UUID.randomUUID())
            .bind(ANNOTATION_KEY, UUID.fromString(annotation))
            .bind(INVITER_KEY, issuer)
            .bind(INVITEE_KEY, invitee)
            .fetch()
            .rowsUpdated()
            .block();
    }

    private WebTestClient.ResponseSpec inviteAs(final String subject, final String annotation, final String invitee) {

        return couriers.clientFor(subject)
            .post()
            .uri(SHARES)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(ANNOTATION_KEY, Map.of("id", annotation), INVITER_KEY, subject, INVITEE_KEY, invitee,
                STATUS_KEY, "INVITED"))
            .exchange();
    }
}

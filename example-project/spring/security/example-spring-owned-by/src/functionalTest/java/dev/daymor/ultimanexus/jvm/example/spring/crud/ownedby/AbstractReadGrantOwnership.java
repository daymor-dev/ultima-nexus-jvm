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

package dev.daymor.ultimanexus.jvm.example.spring.crud.ownedby;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves, between three subjects holding the same role, that a read grant opens a row to the person a share names,
 * that the second subject of the share drives only its own transitions, that revoking removes the access on the
 * next request and that a grantee cannot hand the row on.
 *
 * <p>
 * Every case asserts both halves: the subject the declaration admits reads the row <em>and</em> a stranger still
 * gets {@code 404}, because a refusal alone is also what a store that admits nobody answers. The same cases run on
 * each store: a subclass names the collections of the row and of its share.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=true")
@ActiveProfiles("test")
@SuppressWarnings({
    "PMD.TooManyMethods", "checkstyle:MethodCount"
})
abstract class AbstractReadGrantOwnership {

    /** The status of a request that found the row. */
    private static final int OK = 200;

    /** The status of a request that found nothing it may reach. */
    private static final int NOT_FOUND = 404;

    /** The text {@code accept}, which several cases share. */
    private static final String ACCEPT = "accept";

    /** The text {@code decline}, which several cases share. */
    private static final String DECLINE = "decline";

    /** The text {@code revoke}, which several cases share. */
    private static final String REVOKE = "revoke";

    /** The text {@code ?titleStartsWith=}, which several cases share. */
    private static final String BY_TITLE = "?titleStartsWith=";

    /** The path of the preview list. */
    private static final String PREVIEWS = "/previews";

    /** The path suffix of the preview of one row. */
    private static final String PREVIEW = "/preview";

    /** The path suffix of a collection's count. */
    private static final String COUNT = "/count";

    /** The state an accepted share holds. */
    private static final String ACCEPTED_STATE = "ACCEPTED";

    /** The filter selecting the shares of one invitee. */
    private static final String BY_INVITEE = "?inviteeStartsWith=";

    /** The filter selecting rows by their text. */
    private static final String BY_TEXT = "?textStartsWith=";

    /** The text {@code inviter}, which several cases share. */
    private static final String INVITER_KEY = "inviter";

    /** The text {@code invitee}, which several cases share. */
    private static final String INVITEE_KEY = "invitee";

    /** The JSON path of a response's status. */
    private static final String STATUS = "$.status";

    /** The role every caller holds, so only ownership and grants can separate them. */
    private static final String USER = "USER";

    /** The inviter, who owns the row. */
    private static final String ALICE = "grant-alice";

    /** The invitee. */
    private static final String BOB = "grant-bob";

    /** A subject nobody invited. */
    private static final String CAROL = "grant-carol";

    /** The HTTP {@code Authorization} header name. */
    private static final String AUTHORIZATION = "Authorization";

    /** The bearer-token scheme prefix. */
    private static final String BEARER = "Bearer ";

    /** How many characters of a random UUID make a title unique to one test run. */
    private static final int UNIQUE_LENGTH = 8;

    /** Types a JSON object body. */
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT
        = new ParameterizedTypeReference<>() {

        };

    /** Drives the running application over HTTP. */
    @Autowired
    private RestTestClient client;

    /** Mints a bearer token for any subject and roles. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /**
     * The collection endpoint of the owned rows.
     *
     * @return the path.
     */
    abstract String rows();

    /**
     * The collection endpoint of the shares.
     *
     * @return the path.
     */
    abstract String shares();

    /**
     * The name of the share's property pointing at the owned row.
     *
     * @return the property.
     */
    abstract String property();

    /**
     * The collection endpoint of the rows owned through the owned row.
     *
     * @return the path.
     */
    abstract String children();

    @Test
    void shouldNotShowTheRowToTheInviteeUntilTheyAccept() {

        final String row = createRowAs(ALICE);
        final String share = invite(ALICE, row, BOB);

        assertThat(statusOf(ALICE, rows() + '/' + row)).isEqualTo(OK);
        assertThat(statusOf(BOB, rows() + '/' + row)).isEqualTo(NOT_FOUND);

        transition(BOB, share, ACCEPT).expectStatus().isOk().expectBody().jsonPath(STATUS).isEqualTo(ACCEPTED_STATE);

        assertThat(statusOf(BOB, rows() + '/' + row)).isEqualTo(OK);
        assertThat(statusOf(CAROL, rows() + '/' + row)).isEqualTo(NOT_FOUND);
    }

    @Test
    void shouldListAndCountTheGrantedRowForTheInviteeOnly() {

        final String row = createRowAs(ALICE);
        transition(BOB, invite(ALICE, row, BOB), ACCEPT).expectStatus().isOk();
        final String title = titleOf(row);

        assertThat(bodyOf(BOB, rows() + BY_TITLE + title)).contains(row);
        assertThat(bodyOf(CAROL, rows() + BY_TITLE + title)).doesNotContain(row);
        assertThat(bodyOf(ALICE, rows() + BY_TITLE + title)).contains(row);
        assertThat(countOf(BOB, title)).isEqualTo(1);
        assertThat(countOf(CAROL, title)).isZero();
    }

    @Test
    void shouldKeepTheGrantReadOnly() {

        final String row = createRowAs(ALICE);
        transition(BOB, invite(ALICE, row, BOB), ACCEPT).expectStatus().isOk();

        clientFor(BOB).put()
            .uri(rows() + '/' + row)
            .contentType(MediaType.APPLICATION_JSON)
            .body(replacementOfRow(row))
            .exchange()
            .expectStatus()
            .isNotFound();
        clientFor(BOB).delete().uri(rows() + '/' + row).exchange().expectStatus().isNotFound();
        assertThat(titleOf(row)).startsWith("Row");
    }

    @Test
    void shouldRemoveTheAccessAtOnceWhenTheInviterRevokes() {

        final String row = createRowAs(ALICE);
        final String share = invite(ALICE, row, BOB);
        transition(BOB, share, ACCEPT).expectStatus().isOk();
        assertThat(statusOf(BOB, rows() + '/' + row)).isEqualTo(OK);

        transition(ALICE, share, REVOKE).expectStatus().isOk().expectBody().jsonPath(STATUS).isEqualTo("REVOKED");

        assertThat(statusOf(BOB, rows() + '/' + row)).isEqualTo(NOT_FOUND);
        assertThat(statusOf(ALICE, rows() + '/' + row)).isEqualTo(OK);
        assertThat(countOf(BOB, titleOf(row))).isZero();
    }

    @Test
    void shouldNotOpenTheRowWhenTheInviteeDeclines() {

        final String row = createRowAs(ALICE);
        final String share = invite(ALICE, row, BOB);

        transition(BOB, share, DECLINE).expectStatus().isOk().expectBody().jsonPath(STATUS).isEqualTo("DECLINED");

        assertThat(statusOf(BOB, rows() + '/' + row)).isEqualTo(NOT_FOUND);
    }

    @Test
    void shouldLetTheInviteeReadTheirInvitationAndNobodyElse() {

        final String share = invite(ALICE, createRowAs(ALICE), BOB);

        assertThat(statusOf(BOB, shares() + '/' + share)).isEqualTo(OK);
        assertThat(statusOf(ALICE, shares() + '/' + share)).isEqualTo(OK);
        assertThat(statusOf(CAROL, shares() + '/' + share)).isEqualTo(NOT_FOUND);
        assertThat(bodyOf(BOB, shares() + BY_INVITEE + BOB)).contains(share);
        assertThat(bodyOf(CAROL, shares() + BY_INVITEE + BOB)).doesNotContain(share);
    }

    @Test
    void shouldLetOnlyTheInviteeAcceptAndOnlyTheInviterRevoke() {

        final String row = createRowAs(ALICE);
        final String share = invite(ALICE, row, BOB);

        transition(ALICE, share, ACCEPT).expectStatus().isNotFound();
        transition(CAROL, share, ACCEPT).expectStatus().isNotFound();
        transition(BOB, share, ACCEPT).expectStatus().isOk();
        transition(BOB, share, REVOKE).expectStatus().isNotFound();
        transition(CAROL, share, REVOKE).expectStatus().isNotFound();

        assertThat(statusOf(BOB, rows() + '/' + row)).isEqualTo(OK);
    }

    @Test
    void shouldKeepTheInviteeFromChangingOrDeletingTheirInvitation() {

        final String row = createRowAs(ALICE);
        final String share = invite(ALICE, row, BOB);

        clientFor(BOB).delete().uri(shares() + '/' + share).exchange().expectStatus().isNotFound();
        clientFor(BOB).put()
            .uri(shares() + '/' + share)
            .contentType(MediaType.APPLICATION_JSON)
            .body(replacementOfShare(share, row))
            .exchange()
            .expectStatus()
            .isNotFound();
        assertThat(statusOf(ALICE, shares() + '/' + share)).isEqualTo(OK);
    }

    @Test
    void shouldNotLetOneGranteeHandTheRowOnToSomebodyElse() {

        final String row = createRowAs(ALICE);
        transition(BOB, invite(ALICE, row, BOB), ACCEPT).expectStatus().isOk();

        post(BOB, shares(), shareBody(row, BOB, CAROL)).expectStatus().isNotFound();

        assertThat(statusOf(CAROL, rows() + '/' + row)).isEqualTo(NOT_FOUND);
        assertThat(bodyOf(CAROL, shares() + BY_INVITEE + CAROL)).doesNotContain(row);
    }

    @Test
    void shouldNotLetOneStrangerShareRowTheyCannotRead() {

        final String row = createRowAs(ALICE);

        post(CAROL, shares(), shareBody(row, CAROL, CAROL)).expectStatus().isNotFound();
        post(CAROL, shares(), shareBody(row, CAROL, BOB)).expectStatus().isNotFound();

        assertThat(statusOf(CAROL, rows() + '/' + row)).isEqualTo(NOT_FOUND);
        assertThat(statusOf(BOB, rows() + '/' + row)).isEqualTo(NOT_FOUND);
    }

    @Test
    void shouldNotLetOneShareNameSomebodyElseAsTheInviter() {

        final String row = createRowAs(ALICE);

        post(BOB, shares(), shareBody(row, ALICE, BOB)).expectStatus().is4xxClientError();

        assertThat(statusOf(BOB, rows() + '/' + row)).isEqualTo(NOT_FOUND);
    }

    @Test
    void shouldOpenOnlyTheSharedRowAndNotTheOthersOfTheInviter() {

        final String shared = createRowAs(ALICE);
        final String other = createRowAs(ALICE);
        transition(BOB, invite(ALICE, shared, BOB), ACCEPT).expectStatus().isOk();

        assertThat(statusOf(BOB, rows() + '/' + shared)).isEqualTo(OK);
        assertThat(statusOf(BOB, rows() + '/' + other)).isEqualTo(NOT_FOUND);
        assertThat(countOf(BOB, titleOf(other))).isZero();
    }

    @Test
    void shouldOpenTheRowToSeveralGranteesIndependently() {

        final String row = createRowAs(ALICE);
        final String bobs = invite(ALICE, row, BOB);
        final String carols = invite(ALICE, row, CAROL);
        transition(BOB, bobs, ACCEPT).expectStatus().isOk();
        transition(CAROL, carols, ACCEPT).expectStatus().isOk();

        transition(ALICE, bobs, REVOKE).expectStatus().isOk();

        assertThat(statusOf(BOB, rows() + '/' + row)).isEqualTo(NOT_FOUND);
        assertThat(statusOf(CAROL, rows() + '/' + row)).isEqualTo(OK);
    }

    @Test
    void shouldLetChildrenInheritTheParentsGrantForReadingOnly() {

        final String row = createRowAs(ALICE);
        final String child = createChildAs(ALICE, row);
        final String text = childText(child);
        assertThat(statusOf(BOB, children() + '/' + child)).isEqualTo(NOT_FOUND);

        transition(BOB, invite(ALICE, row, BOB), ACCEPT).expectStatus().isOk();

        assertThat(statusOf(BOB, children() + '/' + child)).isEqualTo(OK);
        assertThat(statusOf(CAROL, children() + '/' + child)).isEqualTo(NOT_FOUND);
        assertThat(bodyOf(BOB, children() + BY_TEXT + text)).contains(child);
        assertThat(bodyOf(CAROL, children() + BY_TEXT + text)).doesNotContain(child);
        assertThat(countOfChildren(BOB, text)).isEqualTo(1);
        assertThat(countOfChildren(CAROL, text)).isZero();
    }

    @Test
    void shouldKeepOneGranteeFromWritingTheChildrenOfTheRowTheyRead() {

        final String row = createRowAs(ALICE);
        final String child = createChildAs(ALICE, row);
        transition(BOB, invite(ALICE, row, BOB), ACCEPT).expectStatus().isOk();

        post(BOB, children(), childBody(unique("Planted"), row)).expectStatus().isNotFound();
        clientFor(BOB).delete().uri(children() + '/' + child).exchange().expectStatus().isNotFound();
        assertThat(statusOf(ALICE, children() + '/' + child)).isEqualTo(OK);
    }

    @Test
    void shouldCloseTheChildrenAgainWhenTheGrantIsRevoked() {

        final String row = createRowAs(ALICE);
        final String child = createChildAs(ALICE, row);
        final String share = invite(ALICE, row, BOB);
        transition(BOB, share, ACCEPT).expectStatus().isOk();
        assertThat(statusOf(BOB, children() + '/' + child)).isEqualTo(OK);

        transition(ALICE, share, REVOKE).expectStatus().isOk();

        assertThat(statusOf(BOB, children() + '/' + child)).isEqualTo(NOT_FOUND);
    }

    @Test
    void shouldShowOnlyThePreviewFieldsToTheInviteeBeforeTheyAccept() {

        final String row = createRowAs(ALICE);
        invite(ALICE, row, BOB);

        final String detail = bodyOf(BOB, rows() + '/' + row + PREVIEW);

        assertThat(detail).contains(row).contains(titleOf(row)).doesNotContain(ALICE).doesNotContain("owner");
        assertThat(bodyOf(BOB, rows() + PREVIEWS)).contains(row).contains(titleOf(row)).doesNotContain(ALICE);
        assertThat(statusOf(BOB, rows() + '/' + row)).isEqualTo(NOT_FOUND);
        assertThat(bodyOf(BOB, rows() + BY_TITLE + titleOf(row))).doesNotContain(row);
        assertThat(countOf(BOB, titleOf(row))).isZero();
    }

    @Test
    void shouldShowThePreviewToNobodyButTheInvitee() {

        final String row = createRowAs(ALICE);
        invite(ALICE, row, BOB);

        assertThat(statusOf(CAROL, rows() + '/' + row + PREVIEW)).isEqualTo(NOT_FOUND);
        assertThat(statusOf(ALICE, rows() + '/' + row + PREVIEW)).isEqualTo(NOT_FOUND);
        assertThat(bodyOf(CAROL, rows() + PREVIEWS)).doesNotContain(row);
        assertThat(bodyOf(ALICE, rows() + PREVIEWS)).doesNotContain(row);
    }

    @Test
    void shouldReplaceThePreviewByTheWholeRowOnceTheInviteeAccepts() {

        final String row = createRowAs(ALICE);
        final String share = invite(ALICE, row, BOB);
        assertThat(statusOf(BOB, rows() + '/' + row + PREVIEW)).isEqualTo(OK);

        transition(BOB, share, ACCEPT).expectStatus().isOk();

        assertThat(statusOf(BOB, rows() + '/' + row)).isEqualTo(OK);
        assertThat(bodyOf(BOB, rows() + '/' + row)).contains(ALICE);
        assertThat(statusOf(BOB, rows() + '/' + row + PREVIEW)).isEqualTo(NOT_FOUND);
        assertThat(bodyOf(BOB, rows() + PREVIEWS)).doesNotContain(row);
    }

    @Test
    void shouldEndThePreviewWhenTheInviteeDeclinesOrTheInviterWithdraws() {

        final String declined = createRowAs(ALICE);
        final String declinedShare = invite(ALICE, declined, BOB);
        final String revoked = createRowAs(ALICE);
        final String revokedShare = invite(ALICE, revoked, BOB);

        transition(BOB, declinedShare, DECLINE).expectStatus().isOk();
        transition(ALICE, revokedShare, "withdraw").expectStatus().isOk();

        assertThat(statusOf(BOB, rows() + '/' + declined + PREVIEW)).isEqualTo(NOT_FOUND);
        assertThat(statusOf(BOB, rows() + '/' + revoked + PREVIEW)).isEqualTo(NOT_FOUND);
        assertThat(bodyOf(BOB, rows() + PREVIEWS)).doesNotContain(declined).doesNotContain(revoked);
    }

    private String createChildAs(final String subject, final String row) {

        return create(subject, children(), childBody(unique("Entry"), row));
    }

    private String childBody(final String text, final String row) {

        return "{\"text\":\"%s\",\"%s\":{\"id\":\"%s\"}}".formatted(text, property(), row);
    }

    private String childText(final String child) {

        final StringBuilder text = new StringBuilder();

        clientFor(ALICE).get()
            .uri(children() + '/' + child)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.text")
            .value(text::append);
        return text.toString();
    }

    private long countOfChildren(final String subject, final String text) {

        return Long.parseLong(bodyOf(subject, children() + COUNT + BY_TEXT + text).trim());
    }

    private String invite(final String inviter, final String row, final String invitee) {

        return create(inviter, shares(), shareBody(row, inviter, invitee));
    }

    /**
     * Whether the store generates request DTOs, which carry neither the identifier nor the owner.
     *
     * @return {@code true} for a store whose bodies hold the writable properties only.
     */
    boolean separateDto() {

        return false;
    }

    private String replacementOfRow(final String row) {

        if (separateDto()) {

            return "{\"title\":\"taken over\"}";
        }
        return "{\"id\":\"%s\",\"title\":\"taken over\",\"owner\":\"%s\"}".formatted(row, BOB);
    }

    private String replacementOfShare(final String share, final String row) {

        if (separateDto()) {

            return shareBody(row, BOB, BOB);
        }
        return shareBody(row, BOB, BOB).replace("{", "{\"id\":\"" + share + "\",");
    }

    // The state is server-owned: the share starts INVITED whatever the body says, so the body does not carry it.
    private String shareBody(final String row, final String inviter, final String invitee) {

        return "{\"%s\":{\"id\":\"%s\"},\"%s\":\"%s\",\"%s\":\"%s\"}".formatted(property(), row, INVITER_KEY, inviter,
            INVITEE_KEY, invitee);
    }

    private String createRowAs(final String subject) {

        return create(subject, rows(), "{\"title\":\"%s\"}".formatted(unique("Row")));
    }

    private String create(final String subject, final String collection, final String body) {

        final Map<String,
            Object> created = post(subject, collection, body).expectStatus()
                .is2xxSuccessful()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(created).as("a created row answers its own representation").isNotNull();

        return String.valueOf(created.get("id"));
    }

    private RestTestClient.ResponseSpec post(final String subject, final String collection, final String body) {

        return clientFor(subject).post().uri(collection).contentType(MediaType.APPLICATION_JSON).body(body).exchange();
    }

    private RestTestClient.ResponseSpec transition(final String subject, final String share, final String event) {

        return clientFor(subject).post().uri(shares() + '/' + share + '/' + event).exchange();
    }

    private int statusOf(final String subject, final String path) {

        final int[] status = new int[1];

        clientFor(subject).get().uri(path).exchange().expectStatus().value(code -> status[0] = code);
        return status[0];
    }

    private String titleOf(final String row) {

        final StringBuilder title = new StringBuilder();

        clientFor(ALICE).get()
            .uri(rows() + '/' + row)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.title")
            .value(title::append);
        return title.toString();
    }

    private long countOf(final String subject, final String title) {

        return Long.parseLong(bodyOf(subject, rows() + COUNT + BY_TITLE + title).trim());
    }

    private String bodyOf(final String subject, final String path) {

        final String body = clientFor(subject).get()
            .uri(path)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();

        assertThat(body).as("a read answers a body").isNotNull();
        return body;
    }

    private RestTestClient clientFor(final String subject) {

        return client.mutate()
            .defaultHeader(AUTHORIZATION, BEARER + jwtTestFactory.mintForSubject(subject, USER))
            .build();
    }

    private static String unique(final String stem) {

        return stem + UUID.randomUUID().toString().substring(0, UNIQUE_LENGTH);
    }
}

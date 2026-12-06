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

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves {@code @OwnedThrough} narrows the rows of an entity owned through its
 * parent on the reactive stack, end to end over HTTP, between callers holding the
 * same role.
 *
 * <p>
 * A reply has no owner of its own, so a courier who knows an annotation's
 * identifier could list, add to and delete its replies unless the annotation's
 * ownership decides. Every case asserts both halves — the other courier is refused
 * <em>and</em> the owner still reaches the row — because a refusal alone is also
 * what a stack that denies everybody would answer. A refusal is a {@code 404}, the
 * answer an absent row gives, so it confirms nothing about another courier's rows.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class, CourierFixtures.class
})
class AnnotationReplyOwnershipFT {

    /** The text {@code Withdrawn}, which several cases share. */
    private static final String WITHDRAWN = "Withdrawn";

    /** The text {@code Planted}, which several cases share. */
    private static final String PLANTED = "Planted";

    /** The text {@code Patched by owner}, which several cases share. */
    private static final String PATCHED_BY_OWNER = "Patched by owner";

    /** The text {@code Taken over}, which several cases share. */
    private static final String TAKEN_OVER = "Taken over";

    /** The text {@code -bob}, which several cases share. */
    private static final String SUFFIX_BOB = "-bob";

    /** The text {@code -alice}, which several cases share. */
    private static final String SUFFIX_ALICE = "-alice";

    /** The annotations' collection endpoint. */
    private static final String ANNOTATIONS = "/api/annotations";

    /** The replies' collection endpoint. */
    private static final String REPLIES = "/api/annotation-replies";

    /** The replies' by-id endpoint. */
    private static final String REPLY_BY_ID = "/api/annotation-replies/{id}";

    /** The replies nested under one annotation. */
    private static final String NESTED = "/api/annotations/{id}/annotation-replies";

    /** The role both couriers hold, so only ownership can separate them. */
    private static final String COURIER = "COURIER";

    /** The role permitted to write the shared annotations. */
    private static final String DISPATCHER = "DISPATCHER";

    /** The first caller's subject. */
    private static final String ALICE = "reply-courier-alice";

    /** The second caller's subject, whose rows must never reach the first. */
    private static final String BOB = "reply-courier-bob";

    /** The JSON field holding the reply text. */
    private static final String TEXT = "text";

    /** The JSON field naming the annotation a reply answers. */
    private static final String ANNOTATION = "annotation";

    /** The id field every response carries. */
    private static final String ID = "id";

    /** JSONPath selecting every reply text in a response, whatever its nesting. */
    private static final String EVERY_TEXT = "$..text";

    /** JSON path reading one reply's text. */
    private static final String TEXT_PATH = "$.text";

    /** The callers every case drives the application as. */
    @Autowired
    private CourierFixtures couriers;

    @Test
    void shouldServeTheReplyToItsAnnotationsOwnerAndAnswerNotFoundToAnotherCourier() {

        final String text = CourierFixtures.unique("Mine");
        final String reply = createReplyAs(ALICE, text, couriers.createAnnotationAs(ALICE, false));

        couriers.clientFor(ALICE)
            .get()
            .uri(REPLY_BY_ID, reply)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(TEXT_PATH)
            .isEqualTo(text);
        couriers.clientFor(BOB).get().uri(REPLY_BY_ID, reply).exchange().expectStatus().isNotFound();
    }

    @Test
    void shouldListOnlyTheRepliesOfAnnotationsTheCallerMayRead() {

        final String prefix = CourierFixtures.unique("List");
        createReplyAs(ALICE, prefix + SUFFIX_ALICE, couriers.createAnnotationAs(ALICE, false));
        createReplyAs(BOB, prefix + SUFFIX_BOB, couriers.createAnnotationAs(BOB, false));

        assertThat(listedFor(ALICE, prefix)).contains(prefix + SUFFIX_ALICE).doesNotContain(prefix + SUFFIX_BOB);
        assertThat(listedFor(BOB, prefix)).contains(prefix + SUFFIX_BOB).doesNotContain(prefix + SUFFIX_ALICE);
    }

    @Test
    void shouldAnswerAnEmptyNestedListForAnAnnotationTheCallerMayNotRead() {

        final String annotation = couriers.createAnnotationAs(ALICE, false);
        final String text = CourierFixtures.unique("Nested");
        createReplyAs(ALICE, text, annotation);

        assertThat(nestedFor(ALICE, annotation)).contains(text);
        assertThat(nestedFor(BOB, annotation)).doesNotContain(text);
    }

    @Test
    void shouldCountOnlyTheRepliesOfAnnotationsTheCallerMayRead() {

        final String prefix = CourierFixtures.unique("Count");
        createReplyAs(ALICE, prefix + SUFFIX_ALICE, couriers.createAnnotationAs(ALICE, false));

        assertThat(countFor(ALICE, prefix)).isEqualTo(1);
        assertThat(countFor(BOB, prefix)).isZero();
    }

    @Test
    void shouldRefuseReplacingAnotherCouriersReplyWhileItsOwnerMay() {

        final String annotation = couriers.createAnnotationAs(ALICE, false);
        final String text = CourierFixtures.unique("Kept");
        final String reply = createReplyAs(ALICE, text, annotation);

        couriers.clientFor(BOB)
            .put()
            .uri(REPLY_BY_ID, reply)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(replyBody(TAKEN_OVER, annotation))
            .exchange()
            .expectStatus()
            .isNotFound();
        couriers.clientFor(ALICE)
            .get()
            .uri(REPLY_BY_ID, reply)
            .exchange()
            .expectBody()
            .jsonPath(TEXT_PATH)
            .isEqualTo(text);

        final String renamed = CourierFixtures.unique("Renamed");
        couriers.clientFor(ALICE)
            .put()
            .uri(REPLY_BY_ID, reply)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(replyBody(renamed, annotation))
            .exchange()
            .expectStatus()
            .is2xxSuccessful();
        couriers.clientFor(ALICE)
            .get()
            .uri(REPLY_BY_ID, reply)
            .exchange()
            .expectBody()
            .jsonPath(TEXT_PATH)
            .isEqualTo(renamed);
    }

    @Test
    void shouldRefusePatchingAnotherCouriersReplyWhileItsOwnerMay() {

        final String text = CourierFixtures.unique("Patched");
        final String reply = createReplyAs(ALICE, text, couriers.createAnnotationAs(ALICE, false));

        couriers.clientFor(BOB)
            .patch()
            .uri(REPLY_BY_ID, reply)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(TEXT, TAKEN_OVER))
            .exchange()
            .expectStatus()
            .isNotFound();
        couriers.clientFor(ALICE)
            .get()
            .uri(REPLY_BY_ID, reply)
            .exchange()
            .expectBody()
            .jsonPath(TEXT_PATH)
            .isEqualTo(text);

        couriers.clientFor(ALICE)
            .patch()
            .uri(REPLY_BY_ID, reply)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(TEXT, PATCHED_BY_OWNER))
            .exchange()
            .expectStatus()
            .is2xxSuccessful();
        couriers.clientFor(ALICE)
            .get()
            .uri(REPLY_BY_ID, reply)
            .exchange()
            .expectBody()
            .jsonPath(TEXT_PATH)
            .isEqualTo(PATCHED_BY_OWNER);
    }

    @Test
    void shouldRefuseDeletingAnotherCouriersReplyWhileItsOwnerMay() {

        final String reply
            = createReplyAs(ALICE, CourierFixtures.unique("Doomed"), couriers.createAnnotationAs(ALICE, false));

        couriers.clientFor(BOB).delete().uri(REPLY_BY_ID, reply).exchange().expectStatus().isNotFound();
        couriers.clientFor(ALICE).get().uri(REPLY_BY_ID, reply).exchange().expectStatus().isOk();

        couriers.clientFor(ALICE).delete().uri(REPLY_BY_ID, reply).exchange().expectStatus().is2xxSuccessful();
        couriers.clientFor(ALICE).get().uri(REPLY_BY_ID, reply).exchange().expectStatus().isNotFound();
    }

    @Test
    void shouldRefuseCreatingReplyUnderAnAnnotationTheCallerDoesNotOwn() {

        final String alices = couriers.createAnnotationAs(ALICE, false);
        final String text = CourierFixtures.unique(PLANTED);

        couriers.clientFor(BOB)
            .post()
            .uri(REPLIES)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(replyBody(text, alices))
            .exchange()
            .expectStatus()
            .isNotFound();
        couriers.clientFor(BOB)
            .post()
            .uri(NESTED, alices)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(TEXT, text))
            .exchange()
            .expectStatus()
            .isNotFound();

        assertThat(listedFor(ALICE, text)).doesNotContain(text);
        createReplyAs(ALICE, CourierFixtures.unique("Own"), alices);
    }

    @Test
    void shouldRefuseCreatingReplyUnderAnAnnotationTheCallerMayOnlyRead() {

        final String published = couriers.createAnnotationAs(ALICE, true);
        final String text = CourierFixtures.unique(PLANTED);

        couriers.clientFor(BOB)
            .post()
            .uri(REPLIES)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(replyBody(text, published))
            .exchange()
            .expectStatus()
            .isNotFound();
        assertThat(listedFor(ALICE, text)).doesNotContain(text);
    }

    @Test
    void shouldRefuseMovingReplyToAnAnnotationTheCallerDoesNotOwn() {

        final String alices = couriers.createAnnotationAs(ALICE, false);
        final String text = CourierFixtures.unique("Moved");
        final String bobsReply = createReplyAs(BOB, text, couriers.createAnnotationAs(BOB, false));

        couriers.clientFor(BOB)
            .put()
            .uri(REPLY_BY_ID, bobsReply)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(replyBody(text, alices))
            .exchange()
            .expectStatus()
            .isNotFound();
        couriers.clientFor(BOB).get().uri(REPLY_BY_ID, bobsReply).exchange().expectStatus().isOk();
        assertThat(nestedFor(ALICE, alices)).doesNotContain(text);
    }

    @Test
    void shouldRefuseReplyNamingNoAnnotation() {

        couriers.clientFor(ALICE)
            .post()
            .uri(REPLIES)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(TEXT, "Orphan"))
            .exchange()
            .expectStatus()
            .is4xxClientError();
    }

    @Test
    void shouldShowReplyOfPublishedAnnotationReadOnly() {

        final String annotation = couriers.createAnnotationAs(ALICE, true);
        final String text = CourierFixtures.unique("Shown");
        final String reply = createReplyAs(ALICE, text, annotation);

        couriers.clientFor(BOB)
            .get()
            .uri(REPLY_BY_ID, reply)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(TEXT_PATH)
            .isEqualTo(text);
        assertThat(listedFor(BOB, text)).contains(text);
        assertThat(nestedFor(BOB, annotation)).contains(text);

        couriers.clientFor(BOB)
            .put()
            .uri(REPLY_BY_ID, reply)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(replyBody(TAKEN_OVER, annotation))
            .exchange()
            .expectStatus()
            .isNotFound();
        couriers.clientFor(BOB)
            .patch()
            .uri(REPLY_BY_ID, reply)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(TEXT, TAKEN_OVER))
            .exchange()
            .expectStatus()
            .isNotFound();
        couriers.clientFor(BOB).delete().uri(REPLY_BY_ID, reply).exchange().expectStatus().isNotFound();
        couriers.clientFor(ALICE)
            .get()
            .uri(REPLY_BY_ID, reply)
            .exchange()
            .expectBody()
            .jsonPath(TEXT_PATH)
            .isEqualTo(text);
    }

    @Test
    void shouldHideTheReplyAgainWhenItsAnnotationIsWithdrawn() {

        final String annotation = couriers.createAnnotationAs(ALICE, true);
        final String text = CourierFixtures.unique(WITHDRAWN);
        final String reply = createReplyAs(ALICE, text, annotation);
        couriers.clientFor(BOB).get().uri(REPLY_BY_ID, reply).exchange().expectStatus().isOk();

        couriers.clientFor(ALICE)
            .put()
            .uri(ANNOTATIONS + "/{id}", annotation)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of("note", WITHDRAWN, "owner", ALICE, "published", false))
            .exchange()
            .expectStatus()
            .is2xxSuccessful();

        couriers.clientFor(BOB).get().uri(REPLY_BY_ID, reply).exchange().expectStatus().isNotFound();
        assertThat(listedFor(BOB, text)).doesNotContain(text);
        couriers.clientFor(ALICE).get().uri(REPLY_BY_ID, reply).exchange().expectStatus().isOk();
    }

    // A shared annotation (no owner) is the dispatchers' common set: every courier reads its replies, only a
    // dispatcher writes them -- the same split sharedRoles draws on the annotation itself.
    @Test
    void shouldLetOnlyDispatcherReplyOnSharedAnnotation() {

        final String shared = couriers.createSharedAnnotation();
        final String text = CourierFixtures.unique("Shared");

        couriers.clientFor(ALICE)
            .post()
            .uri(REPLIES)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(replyBody(text, shared))
            .exchange()
            .expectStatus()
            .isNotFound();

        final String reply = CourierFixtures.idOf(couriers.dispatcherClient()
            .post()
            .uri(REPLIES)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(replyBody(text, shared))
            .exchange());

        couriers.clientFor(BOB).get().uri(REPLY_BY_ID, reply).exchange().expectStatus().isOk();
        couriers.clientFor(BOB).delete().uri(REPLY_BY_ID, reply).exchange().expectStatus().isNotFound();
    }

    private String listedFor(final String subject, final String prefix) {

        return textsOf(couriers.clientFor(subject).get().uri(REPLIES + "?textStartsWith=" + prefix));
    }

    private String nestedFor(final String subject, final String annotation) {

        return textsOf(couriers.clientFor(subject).get().uri(NESTED, annotation));
    }

    private static String textsOf(final WebTestClient.RequestHeadersSpec<?> request) {

        final StringBuilder texts = new StringBuilder();

        request.exchange().expectStatus().isOk().expectBody().jsonPath(EVERY_TEXT).value(texts::append);
        return texts.toString();
    }

    private long countFor(final String subject, final String prefix) {

        final byte[] body = couriers.clientFor(subject)
            .get()
            .uri(REPLIES + "/count?textStartsWith=" + prefix)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .returnResult()
            .getResponseBodyContent();

        return Long.parseLong(CourierFixtures.textOf(body).trim());
    }

    private String createReplyAs(final String subject, final String text, final String annotation) {

        return CourierFixtures.idOf(couriers.clientFor(subject)
            .post()
            .uri(REPLIES)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(replyBody(text, annotation))
            .exchange());
    }

    private static Map<String, Object> replyBody(final String text, final String annotation) {

        return Map.of(TEXT, text, ANNOTATION, Map.of(ID, annotation));
    }
}

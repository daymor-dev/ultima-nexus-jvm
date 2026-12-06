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
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves an owned entity that points at another owned entity stores only
 * references the caller may read, on the reactive stack, over HTTP.
 *
 * <p>
 * A pin stores the annotation it points at by identifier, so a body could name any
 * annotation. It is checked against the annotations the caller may read on a
 * create, a replacement and a patch alike; a refusal is a {@code 404}, nothing is
 * stored or changed, and the owner of the pin cannot be named by a body.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class, CourierFixtures.class
})
class AnnotationPinOwnershipFT {

    /** The pins' collection endpoint. */
    private static final String PINS = "/api/annotation-pins";

    /** The pins' by-id endpoint. */
    private static final String PIN_BY_ID = "/api/annotation-pins/{id}";

    /** The role both couriers hold, so only ownership can separate them. */
    private static final String COURIER = "COURIER";

    /** The first caller's subject. */
    private static final String ALICE = "pin-courier-alice";

    /** The second caller's subject. */
    private static final String BOB = "pin-courier-bob";

    /** The JSON field naming the annotation a pin points at. */
    private static final String ANNOTATION = "annotation";

    /** The JSON field holding the pin's note. */
    private static final String NOTE = "note";

    /** The id field every response carries. */
    private static final String ID = "id";

    /** The callers every case drives the application as. */
    @Autowired
    private CourierFixtures couriers;

    @Test
    void shouldPinAnAnnotationTheCallerOwnsOrAnotherCourierPublished() {

        final String own = couriers.createAnnotationAs(BOB, false);
        final String published = couriers.createAnnotationAs(ALICE, true);

        final String ownPin = createPinAs(BOB, CourierFixtures.unique("Own"), own);
        final String publishedPin = createPinAs(BOB, CourierFixtures.unique("Published"), published);

        couriers.clientFor(BOB).get().uri(PIN_BY_ID, ownPin).exchange().expectStatus().isOk();
        couriers.clientFor(BOB).get().uri(PIN_BY_ID, publishedPin).exchange().expectStatus().isOk();
        couriers.clientFor(ALICE).get().uri(PIN_BY_ID, ownPin).exchange().expectStatus().isNotFound();
    }

    @Test
    void shouldRefusePinningPrivateAnnotationOfAnotherCourier() {

        final String alices = couriers.createAnnotationAs(ALICE, false);
        final String note = CourierFixtures.unique("Planted");

        couriers.clientFor(BOB)
            .post()
            .uri(PINS)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(pinBody(note, alices))
            .exchange()
            .expectStatus()
            .isNotFound();

        assertThat(countFor(BOB, note)).isZero();
    }

    @Test
    void shouldRefuseReplacingPinOntoPrivateAnnotationOfAnotherCourier() {

        final String own = couriers.createAnnotationAs(BOB, false);
        final String alices = couriers.createAnnotationAs(ALICE, false);
        final String note = CourierFixtures.unique("Replaced");
        final String pin = createPinAs(BOB, note, own);

        couriers.clientFor(BOB)
            .put()
            .uri(PIN_BY_ID, pin)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(ID, pin, NOTE, note, ANNOTATION, Map.of(ID, alices)))
            .exchange()
            .expectStatus()
            .isNotFound();

        assertThat(annotationOf(BOB, pin)).isEqualTo(own);
    }

    @Test
    void shouldRefusePatchingPinOntoPrivateAnnotationOfAnotherCourierAndAllowPublishedOne() {

        final String own = couriers.createAnnotationAs(BOB, false);
        final String alices = couriers.createAnnotationAs(ALICE, false);
        final String published = couriers.createAnnotationAs(ALICE, true);
        final String pin = createPinAs(BOB, CourierFixtures.unique("Patched"), own);

        couriers.clientFor(BOB)
            .patch()
            .uri(PIN_BY_ID, pin)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(ANNOTATION, Map.of(ID, alices)))
            .exchange()
            .expectStatus()
            .isNotFound();
        assertThat(annotationOf(BOB, pin)).isEqualTo(own);

        couriers.clientFor(BOB)
            .patch()
            .uri(PIN_BY_ID, pin)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(ANNOTATION, Map.of(ID, published)))
            .exchange()
            .expectStatus()
            .is2xxSuccessful();
        assertThat(annotationOf(BOB, pin)).isEqualTo(published);
    }

    @Test
    void shouldNotLetBodyNameAnotherCourierAsTheOwnerOfPin() {

        final String own = couriers.createAnnotationAs(BOB, false);
        final String note = CourierFixtures.unique("Injected");

        couriers.clientFor(BOB)
            .post()
            .uri(PINS)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(NOTE, note, "owner", ALICE, ANNOTATION, Map.of(ID, own)))
            .exchange()
            .expectStatus()
            .isForbidden();

        assertThat(countFor(ALICE, note)).isZero();
        assertThat(countFor(BOB, note)).isZero();
    }

    private String annotationOf(final String subject, final String pin) {

        final AtomicReference<String> annotation = new AtomicReference<>();

        couriers.clientFor(subject)
            .get()
            .uri(PIN_BY_ID, pin)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.annotation.id")
            .value(String.class, annotation::set);
        return String.valueOf(annotation.get());
    }

    private long countFor(final String subject, final String note) {

        final AtomicReference<String> count = new AtomicReference<>();

        couriers.clientFor(subject)
            .get()
            .uri(PINS + "/count?noteStartsWith=" + note)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(String.class)
            .value(count::set);
        return Long.parseLong(count.get().trim());
    }

    private String createPinAs(final String subject, final String note, final String annotation) {

        return CourierFixtures.idOf(couriers.clientFor(subject)
            .post()
            .uri(PINS)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(pinBody(note, annotation))
            .exchange());
    }

    private static Map<String, Object> pinBody(final String note, final String annotation) {

        return Map.of(NOTE, note, ANNOTATION, Map.of(ID, annotation));
    }
}

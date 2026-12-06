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

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The writes of a pin over HTTP, for a store whose request bodies can name the
 * row the pin points at.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
abstract class AbstractReferenceScopeBodyOwnership extends AbstractReferenceScopeOwnership {

    /** The merge-patch body naming the row a pin points at. */
    private static final String REFERENCE_PATCH = "{\"%s\":{\"id\":\"%s\"}}";

    /** The text {@code Patched}, which several cases share. */
    private static final String PATCHED = "Patched";

    @Test
    void shouldPinRowTheCallerOwnsOrAnotherSubjectPublished() {

        final String own = createTargetAs(BOB, false);
        final String published = createTargetAs(ALICE, true);

        final String ownPin = createPinAs(BOB, unique("Own"), own);
        final String publishedPin = createPinAs(BOB, unique("Published"), published);

        clientFor(BOB).get().uri(pins() + '/' + ownPin).exchange().expectStatus().isOk();
        clientFor(BOB).get().uri(pins() + '/' + publishedPin).exchange().expectStatus().isOk();
        clientFor(ALICE).get().uri(pins() + '/' + ownPin).exchange().expectStatus().isNotFound();
    }

    @Test
    void shouldRefusePinningPrivateRowOfAnotherSubject() {

        final String alices = createTargetAs(ALICE, false);
        final String note = unique("Planted");

        clientFor(BOB).post()
            .uri(pins())
            .contentType(MediaType.APPLICATION_JSON)
            .body(pinBody(note, alices))
            .exchange()
            .expectStatus()
            .isNotFound();

        assertThat(countOf(BOB, note)).isZero();
    }

    @Test
    void shouldRefuseReplacingPinOntoPrivateRowOfAnotherSubject() {

        final String own = createTargetAs(BOB, false);
        final String alices = createTargetAs(ALICE, false);
        final String note = unique("Replaced");
        final String pin = createPinAs(BOB, note, own);

        clientFor(BOB).put()
            .uri(pins() + '/' + pin)
            .contentType(MediaType.APPLICATION_JSON)
            .body(replacement(pin, note, alices))
            .exchange()
            .expectStatus()
            .isNotFound();

        assertThat(referenceOf(BOB, pin)).isEqualTo(own);
    }

    @Test
    void shouldRefusePatchingPinOntoPrivateRowOfAnotherSubject() {

        final String own = createTargetAs(BOB, false);
        final String alices = createTargetAs(ALICE, false);
        final String pin = createPinAs(BOB, unique(PATCHED), own);

        clientFor(BOB).patch()
            .uri(pins() + '/' + pin)
            .contentType(MediaType.APPLICATION_JSON)
            .body(REFERENCE_PATCH.formatted(property(), alices))
            .exchange()
            .expectStatus()
            .isNotFound();

        assertThat(referenceOf(BOB, pin)).isEqualTo(own);
    }

    @Test
    void shouldPatchPinOntoPublishedRowOfAnotherSubject() {

        final String own = createTargetAs(BOB, false);
        final String published = createTargetAs(ALICE, true);
        final String pin = createPinAs(BOB, unique(PATCHED), own);

        clientFor(BOB).patch()
            .uri(pins() + '/' + pin)
            .contentType(MediaType.APPLICATION_JSON)
            .body(REFERENCE_PATCH.formatted(property(), published))
            .exchange()
            .expectStatus()
            .is2xxSuccessful();

        assertThat(referenceOf(BOB, pin)).isEqualTo(published);
    }

    @Test
    void shouldNotLetBodyNameAnotherSubjectAsTheOwnerOfPin() {

        final String own = createTargetAs(BOB, false);
        final String note = unique("Injected");

        clientFor(BOB).post()
            .uri(pins())
            .contentType(MediaType.APPLICATION_JSON)
            .body("{\"note\":\"%s\",\"owner\":\"%s\",\"%s\":{\"id\":\"%s\"}}".formatted(note, ALICE, property(), own))
            .exchange()
            .expectStatus()
            .isForbidden();

        assertThat(countOf(ALICE, note)).isZero();
        assertThat(countOf(BOB, note)).isZero();
    }

    @Test
    void shouldNotLetPatchMovePinToAnotherSubject() {

        final String own = createTargetAs(BOB, false);
        final String note = unique("Kept");
        final String pin = createPinAs(BOB, note, own);

        clientFor(BOB).patch()
            .uri(pins() + '/' + pin)
            .contentType(MediaType.APPLICATION_JSON)
            .body("{\"owner\":\"%s\"}".formatted(ALICE))
            .exchange();

        clientFor(BOB).get().uri(pins() + '/' + pin).exchange().expectStatus().isOk();
        clientFor(ALICE).get().uri(pins() + '/' + pin).exchange().expectStatus().isNotFound();
    }

    @Test
    void shouldKeepPinReadableToItsOwnerAfterTheRowItPointsAtIsWithdrawn() {

        final String published = createTargetAs(ALICE, true);
        final String note = unique("Withdrawn");
        final String pin = createPinAs(BOB, note, published);

        clientFor(ALICE).put()
            .uri(targets() + '/' + published)
            .contentType(MediaType.APPLICATION_JSON)
            .body("{\"id\":\"%s\",\"title\":\"Withdrawn\",\"published\":false}".formatted(published))
            .exchange()
            .expectStatus()
            .is2xxSuccessful();

        clientFor(BOB).get().uri(pins() + '/' + pin).exchange().expectStatus().isOk();
    }
}

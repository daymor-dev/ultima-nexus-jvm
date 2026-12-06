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
 * The two-subject contract of an entity owned through its parent for a store
 * whose bodies can name the parent, adding the writes that carry it.
 *
 * <p>
 * A create, a replacement and a patch name their parent in the body, and the body
 * can name any parent at all: it is checked against the parents the caller may
 * write, never taken at its word. A refusal is a {@code 404}, the answer an
 * absent parent gives, so it confirms nothing about another subject's parent.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
abstract class AbstractThroughBodyOwnership extends AbstractThroughOwnership {

    /** The text {@code Moved}, which several cases share. */
    private static final String MOVED = "Moved";

    /** The text {@code Planted}, which several cases share. */
    private static final String PLANTED = "Planted";

    /** The text {@code Taken over}, which several cases share. */
    private static final String TAKEN_OVER = "Taken over";

    /**
     * Returns the JSON body of a child.
     *
     * @param  text     the child's text.
     * @param  parentId the parent the body names.
     * @return          the request body.
     */
    abstract String childBody(String text, String parentId);

    /**
     * Returns the JSON body replacing a child, which a store whose entity is its own representation
     * requires to name the row it replaces.
     *
     * @param  id       the child being replaced.
     * @param  text     the child's new text.
     * @param  parentId the parent the body names.
     * @return          the request body.
     */
    String replacement(final String id, final String text, final String parentId) {

        return childBody(text, parentId);
    }

    @Override
    String createChildAs(final String subject, final String text, final String parentId) {

        return create(subject, children(), childBody(text, parentId));
    }

    @Test
    void shouldRefuseReplacingAnotherSubjectsChildWhileItsOwnerMay() {

        final String parent = createParentAs(ALICE, false);
        final String text = OwnershipFtHttp.unique("Kept");
        final String child = createChildAs(ALICE, text, parent);

        clientFor(BOB).put()
            .uri(row(child))
            .contentType(MediaType.APPLICATION_JSON)
            .body(replacement(child, TAKEN_OVER, parent))
            .exchange()
            .expectStatus()
            .isNotFound();
        clientFor(ALICE).get().uri(row(child)).exchange().expectBody().jsonPath(TEXT_PATH).isEqualTo(text);

        final String renamed = OwnershipFtHttp.unique("Renamed");
        clientFor(ALICE).put()
            .uri(row(child))
            .contentType(MediaType.APPLICATION_JSON)
            .body(replacement(child, renamed, parent))
            .exchange()
            .expectStatus()
            .is2xxSuccessful();
        clientFor(ALICE).get().uri(row(child)).exchange().expectBody().jsonPath(TEXT_PATH).isEqualTo(renamed);
    }

    @Test
    void shouldRefuseCreatingChildUnderParentTheCallerDoesNotOwn() {

        final String alices = createParentAs(ALICE, false);
        final String text = OwnershipFtHttp.unique(PLANTED);

        clientFor(BOB).post()
            .uri(children())
            .contentType(MediaType.APPLICATION_JSON)
            .body(childBody(text, alices))
            .exchange()
            .expectStatus()
            .isNotFound();

        assertThat(textsListedFor(ALICE, text)).isEmpty();
        createChildAs(ALICE, OwnershipFtHttp.unique("Own"), alices);
    }

    @Test
    void shouldRefuseCreatingChildUnderParentTheCallerMayOnlyRead() {

        final String published = createParentAs(ALICE, true);
        final String text = OwnershipFtHttp.unique(PLANTED);

        clientFor(BOB).post()
            .uri(children())
            .contentType(MediaType.APPLICATION_JSON)
            .body(childBody(text, published))
            .exchange()
            .expectStatus()
            .isNotFound();
        assertThat(textsListedFor(ALICE, text)).isEmpty();
    }

    @Test
    void shouldRefuseMovingChildToParentTheCallerDoesNotOwn() {

        final String alices = createParentAs(ALICE, false);
        final String bobs = createParentAs(BOB, false);
        final String text = OwnershipFtHttp.unique(MOVED);
        final String bobsChild = createChildAs(BOB, text, bobs);

        clientFor(BOB).put()
            .uri(row(bobsChild))
            .contentType(MediaType.APPLICATION_JSON)
            .body(replacement(bobsChild, text, alices))
            .exchange()
            .expectStatus()
            .isNotFound();
        clientFor(BOB).get().uri(row(bobsChild)).exchange().expectStatus().isOk();
        assertThat(textsListedFor(ALICE, text)).doesNotContain(text);
    }

    @Test
    void shouldRefuseCreateWithoutParent() {

        clientFor(ALICE).post()
            .uri(children())
            .contentType(MediaType.APPLICATION_JSON)
            .body("{\"text\":\"Orphan\"}")
            .exchange()
            .expectStatus()
            .is4xxClientError();
    }

    @Test
    void shouldRefuseReplacingChildOfParentTheCallerMayOnlyRead() {

        final String parent = createParentAs(ALICE, true);
        final String text = OwnershipFtHttp.unique("Shown");
        final String child = createChildAs(ALICE, text, parent);

        clientFor(BOB).put()
            .uri(children() + '/' + child)
            .contentType(MediaType.APPLICATION_JSON)
            .body(replacement(child, TAKEN_OVER, parent))
            .exchange()
            .expectStatus()
            .isNotFound();
        assertThat(textsListedFor(ALICE, text)).contains(text);
    }

    @Test
    void shouldRefusePatchingChildOntoParentTheCallerMayNotWrite() {

        final String bobs = createParentAs(BOB, false);
        final String text = OwnershipFtHttp.unique("Patched");
        final String bobsChild = createChildAs(BOB, text, bobs);

        for (final String parent: new String[] {
            createParentAs(ALICE, false), createParentAs(ALICE, true)
        }) {

            clientFor(BOB).patch()
                .uri(row(bobsChild))
                .contentType(MediaType.APPLICATION_JSON)
                .body(childBody(text, parent))
                .exchange()
                .expectStatus()
                .isNotFound();
        }
        clientFor(BOB).get().uri(row(bobsChild)).exchange().expectStatus().isOk();
        assertThat(textsListedFor(ALICE, text)).doesNotContain(text);
    }

    @Test
    void shouldMoveChildBetweenTheCallersOwnParentsByPatch() {

        final String text = OwnershipFtHttp.unique(MOVED);
        final String child = createChildAs(BOB, text, createParentAs(BOB, false));

        clientFor(BOB).patch()
            .uri(row(child))
            .contentType(MediaType.APPLICATION_JSON)
            .body(childBody(text, createParentAs(BOB, false)))
            .exchange()
            .expectStatus()
            .is2xxSuccessful();
        clientFor(BOB).get().uri(row(child)).exchange().expectBody().jsonPath(TEXT_PATH).isEqualTo(text);
    }
}

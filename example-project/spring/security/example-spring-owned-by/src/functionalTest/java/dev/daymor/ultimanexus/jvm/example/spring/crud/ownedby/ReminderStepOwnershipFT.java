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
 * Runs the two-subject contract of an entity owned through its parent against
 * {@link ReminderStep}, stored with JPA beneath a {@link Reminder}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReminderStepOwnershipFT extends AbstractThroughBodyOwnership {

    /** The text {@code Nested}, which several cases share. */
    private static final String NESTED_TEXT = "Nested";

    @Override
    String parents() {

        return "/api/reminders";
    }

    @Override
    String children() {

        return "/api/reminder-steps";
    }

    private static String nested(final String parentId) {

        return "/api/reminders/" + parentId + "/reminder-steps";
    }

    @Override
    String parentBody(final String title, final boolean published) {

        return "{\"title\":\"%s\",\"published\":%s}".formatted(title, published);
    }

    @Override
    String childBody(final String text, final String parentId) {

        return "{\"text\":\"%s\",\"reminder\":{\"id\":\"%s\"}}".formatted(text, parentId);
    }

    @Test
    void shouldAnswerAnEmptyNestedListForParentTheCallerMayNotRead() {

        final String parent = createParentAs(ALICE, false);
        final String text = OwnershipFtHttp.unique(NESTED_TEXT);
        createChildAs(ALICE, text, parent);

        assertThat(OwnershipFtHttp.textsOf(clientFor(ALICE).get().uri(nested(parent)))).contains(text);
        assertThat(OwnershipFtHttp.textsOf(clientFor(BOB).get().uri(nested(parent)))).doesNotContain(text);
    }

    @Test
    void shouldListTheNestedChildrenOfPublishedParentToAnotherSubject() {

        final String parent = createParentAs(ALICE, true);
        final String text = OwnershipFtHttp.unique(NESTED_TEXT);
        createChildAs(ALICE, text, parent);

        assertThat(OwnershipFtHttp.textsOf(clientFor(BOB).get().uri(nested(parent)))).contains(text);
    }

    @Test
    void shouldRefuseCreatingThroughTheNestedEndpointUnderParentTheCallerDoesNotOwn() {

        final String alices = createParentAs(ALICE, false);
        final String published = createParentAs(ALICE, true);
        final String text = OwnershipFtHttp.unique("Planted");

        for (final String parent: new String[] {
            alices, published
        }) {

            clientFor(BOB).post()
                .uri(nested(parent))
                .contentType(MediaType.APPLICATION_JSON)
                .body(childBody(text, parent))
                .exchange()
                .expectStatus()
                .isNotFound();
        }
        assertThat(textsListedFor(ALICE, text)).doesNotContain(text);
    }
}

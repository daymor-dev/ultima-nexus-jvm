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

package dev.daymor.ultimanexus.jvm.infrastructure.frontend.vaadin;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import com.vaadin.flow.component.radiobutton.RadioButtonGroup;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiOwnership;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiSharing;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiViewer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link OwnerChoice}.
 *
 * <p>
 * The update cases are the reason the class exists: a form that left the owner out
 * would submit none, and to a shared-role holder no owner means "shared" — so saving
 * their own row would publish it.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OwnerChoiceTest {

    /** The owner field name. */
    private static final String OWNER = "owner";

    /** The viewer's subject. */
    private static final String ALICE = "alice";

    /** The shared-write role. */
    private static final String ADMIN = "ADMIN";

    /** The ordinary role. */
    private static final String USER = "USER";

    /** An entity whose owner is the principal's name. */
    private static final UiOwnership OWNERSHIP = new UiOwnership(Set.of(ADMIN), true);

    private static OwnerChoice<Memo> choiceFor(final UiViewer viewer) {

        return new OwnerChoice<>(OWNERSHIP, viewer, OWNER, Memo::owner);
    }

    private static Map<String, @Nullable String> submitted(final OwnerChoice<Memo> choice) {

        final Map<String, @Nullable String> values = new LinkedHashMap<>();
        choice.contribute(values);

        return values;
    }

    @Test
    void shouldShowNoChoiceToViewerWithoutSharedRole() {

        assertThat(choiceFor(UiViewer.signedIn(ALICE, Set.of(USER))).component()).isEmpty();
    }

    @Test
    void shouldKeepTheStoredOwnerWhenNoChoiceIsShown() {

        final OwnerChoice<Memo> choice = choiceFor(UiViewer.signedIn(ALICE, Set.of(USER)));
        choice.loadStored(new Memo(ALICE));

        assertThat(submitted(choice)).containsEntry(OWNER, ALICE);
    }

    @Test
    void shouldLeaveTheOwnerToTheServerOnCreateWhenNoChoiceIsShown() {

        final OwnerChoice<Memo> choice = choiceFor(UiViewer.signedIn(ALICE, Set.of(USER)));
        choice.loadNew();

        assertThat(submitted(choice)).containsEntry(OWNER, null);
    }

    @Test
    void shouldStartHoldersNewRowOnJustMe() {

        final OwnerChoice<Memo> choice = choiceFor(UiViewer.signedIn(ALICE, Set.of(ADMIN)));
        choice.loadNew();

        assertThat(choice.component()).get().extracting(RadioButtonGroup::getValue).isEqualTo(UiSharing.PRIVATE);
        assertThat(submitted(choice)).containsEntry(OWNER, ALICE);
    }

    @Test
    void shouldKeepHoldersOwnRowTheirsOnUpdate() {

        final OwnerChoice<Memo> choice = choiceFor(UiViewer.signedIn(ALICE, Set.of(ADMIN)));
        choice.loadStored(new Memo(ALICE));

        assertThat(submitted(choice)).containsEntry(OWNER, ALICE);
    }

    @Test
    void shouldKeepSharedRowSharedAndHonourTheChoice() {

        final OwnerChoice<Memo> choice = choiceFor(UiViewer.signedIn(ALICE, Set.of(ADMIN)));
        choice.loadStored(new Memo(null));

        assertThat(submitted(choice)).containsEntry(OWNER, null);

        choice.component().orElseThrow().setValue(UiSharing.PRIVATE);

        assertThat(submitted(choice)).containsEntry(OWNER, ALICE);
    }

    /**
     * Minimal owned row.
     *
     * @param owner the owner, {@code null} for a shared row
     */
    private record Memo(@Nullable String owner) {}
}

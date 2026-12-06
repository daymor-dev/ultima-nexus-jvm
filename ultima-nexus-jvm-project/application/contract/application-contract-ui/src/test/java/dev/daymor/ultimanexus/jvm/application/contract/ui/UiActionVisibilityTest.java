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

package dev.daymor.ultimanexus.jvm.application.contract.ui;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link UiActionVisibility}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class UiActionVisibilityTest {

    /** A flag that is currently on. */
    private static final String OPEN_FLAG = "new-checkout";

    /** A flag that is currently off. */
    private static final String CLOSED_FLAG = "beta-search";

    /** The flags the evaluation reports as on. */
    private static final Set<String> ENABLED = Set.of(OPEN_FLAG);

    /** An ungated action's label. */
    private static final String CREATE = "Create";

    /** A gated action's label. */
    private static final String CHECKOUT = "Checkout";

    /** The first label in the ordering fixture. */
    private static final String FIRST = "First";

    /** The second label in the ordering fixture. */
    private static final String SECOND = "Second";

    /** The third label in the ordering fixture. */
    private static final String THIRD = "Third";

    @Test
    void shouldKeepAnUngatedAction() {

        final List<UiAction> actions = List.of(action(CREATE, null));

        assertThat(UiActionVisibility.visible(actions, ENABLED::contains)).hasSize(1);
    }

    @Test
    void shouldKeepGatedActionWhoseFlagIsOn() {

        final List<UiAction> actions = List.of(action(CHECKOUT, OPEN_FLAG));

        assertThat(UiActionVisibility.visible(actions, ENABLED::contains)).hasSize(1);
    }

    @Test
    void shouldDropGatedActionWhoseFlagIsOff() {

        final List<UiAction> actions = List.of(action("Search", CLOSED_FLAG));

        assertThat(UiActionVisibility.visible(actions, ENABLED::contains)).isEmpty();
    }

    @Test
    void shouldPreserveDeclarationOrderOfTheOfferedActions() {

        final List<UiAction> actions = List.of(action(FIRST, null), action("Hidden", CLOSED_FLAG),
            action(SECOND, OPEN_FLAG), action(THIRD, null));

        assertThat(UiActionVisibility.visible(actions, ENABLED::contains)).extracting(UiAction::label)
            .containsExactly(FIRST, SECOND, THIRD);
    }

    @Test
    void shouldReportWhetherAnActionIsGated() {

        assertThat(action(CHECKOUT, OPEN_FLAG).isGated()).isTrue();
        assertThat(action(CREATE, null).isGated()).isFalse();
    }

    @Test
    void shouldLeaveAnActionUngatedWhenBuiltWithTheShortConstructor() {

        final UiAction created = new UiAction(CREATE, UiActionKind.CREATE, "/orders/new", null, false);

        assertThat(created.featureFlag()).isNull();
        assertThat(created.isGated()).isFalse();
    }

    private static UiAction action(final String label, final String flag) {

        return new UiAction(label, UiActionKind.SUBMIT, null, "submit", false, flag);
    }
}

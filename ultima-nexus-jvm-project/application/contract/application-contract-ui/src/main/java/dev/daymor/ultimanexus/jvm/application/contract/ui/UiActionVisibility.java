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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * Drops the actions whose gating flag is currently off.
 *
 * <p>
 * Lives in the neutral model rather than in either renderer because both
 * must reach the same verdict: a control the API would answer
 * {@code 404} for must not be rendered by Vaadin and left out by htmx,
 * or the two frontends would disagree with each other and with the
 * backend. One filter, applied by both, is what keeps the UI honest
 * about what the server will actually accept.
 * </p>
 *
 * <p>
 * The evaluation itself is supplied as a predicate, so this stays free
 * of the feature-flag port and the neutral UI model keeps its zero
 * dependencies.
 * </p>
 *
 * {@snippet :
 *
 * List<UiAction> offered = UiActionVisibility.visible(actions, flag -> featureFlags.isEnabled(flag, subject));
 * }
 *
 * @author Malcolm Rozé
 * @see    UiAction
 * @since  0.9.0
 */
public final class UiActionVisibility {

    private UiActionVisibility() {

        // Not instantiable
    }

    /**
     * Returns the actions a caller may currently be offered.
     *
     * <p>
     * Iteration order is preserved so a toolbar keeps the order the
     * generator emitted rather than re-shuffling when a flag flips.
     * </p>
     *
     * @param  actions   the declared actions.
     * @param  isEnabled resolves whether a named flag is currently on.
     * @return           the actions whose gate is open, in declaration
     *                   order.
     */
    public static List<UiAction> visible(final List<UiAction> actions, final Predicate<String> isEnabled) {

        Objects.requireNonNull(actions, "actions");
        Objects.requireNonNull(isEnabled, "isEnabled");
        final List<UiAction> offered = new ArrayList<>(actions.size());

        for (final UiAction action: actions) {

            if (isOffered(action, isEnabled)) {

                offered.add(action);
            }
        }
        return Collections.unmodifiableList(offered);
    }

    private static boolean isOffered(final UiAction action, final Predicate<String> isEnabled) {

        final String flag = action.featureFlag();

        return flag == null || isEnabled.test(flag);
    }
}

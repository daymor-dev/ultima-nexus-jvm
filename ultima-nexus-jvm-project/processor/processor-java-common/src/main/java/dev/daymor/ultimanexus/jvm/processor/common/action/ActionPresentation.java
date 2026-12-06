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

package dev.daymor.ultimanexus.jvm.processor.common.action;

import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * The neutral reading of a business action's {@code @UiAction}.
 *
 * <p>
 * An action renders in the generated views whether or not it declares one, so
 * every member here has a meaning when unstated: an empty label derives one
 * from the method name, an empty feature flag always shows the control, and an
 * action that declares nothing is rendered without confirmation. That is what
 * lets {@code @UiAction} stay a refinement rather than a prerequisite.
 * </p>
 *
 * {@snippet :
 *
 * ActionPresentation presentation = descriptor.presentation();
 *
 * String label = presentation.labelOr(descriptor.methodName());
 * }
 *
 * @param  label       the wording the control shows, empty to derive it.
 * @param  confirm     whether the control asks for confirmation first.
 * @param  featureFlag the flag the control is shown behind, empty to always
 *                     show it.
 * @param  rendered    whether the frontend offers the action at all.
 * @author             Malcolm Rozé
 * @see                ActionDescriptor
 * @since              0.9.0
 */
public record ActionPresentation(String label, boolean confirm, String featureFlag, boolean rendered) {

    /** The presentation an action that declares no {@code @UiAction} gets. */
    public static final ActionPresentation DERIVED = new ActionPresentation("", false, "", true);

    /**
     * Canonical constructor enforcing non-null components.
     *
     * @param label       the wording the control shows.
     * @param confirm     whether the control confirms first.
     * @param featureFlag the flag the control is shown behind.
     * @param rendered    whether the frontend offers the action.
     */
    public ActionPresentation {

        Objects.requireNonNull(label, "label");
        Objects.requireNonNull(featureFlag, "featureFlag");
    }

    /**
     * The declared label, or the given fallback when none was declared.
     *
     * @param  derived the label derived from the method name.
     * @return         the wording the control shows.
     */
    public String labelOr(final String derived) {

        if (label.isEmpty()) {

            return derived;
        }

        return label;
    }

    /**
     * The declared feature flag, or {@code null} when the control is always
     * shown.
     *
     * @return the gating flag, or {@code null}.
     */
    public @Nullable String flagOrNull() {

        if (featureFlag.isEmpty()) {

            return null;
        }

        return featureFlag;
    }
}

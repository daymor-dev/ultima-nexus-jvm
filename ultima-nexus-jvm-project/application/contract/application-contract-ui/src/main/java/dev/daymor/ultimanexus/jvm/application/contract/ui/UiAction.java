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

import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * A button or link in the generated UI, carrying its intent and target.
 *
 * <p>
 * An action is neutral: a backend maps its {@link UiActionKind} onto a control
 * and, for write kinds, a data operation resolved through the owning page's
 * {@code UiDataBinding}. {@link #targetRoute()} names the page to navigate to
 * (for {@link UiActionKind#CREATE}, {@link UiActionKind#EDIT},
 * {@link UiActionKind#NAVIGATE}); {@link #operationId()} names the data
 * operation to invoke (for {@link UiActionKind#SUBMIT},
 * {@link dev.daymor.ultimanexus.jvm.application.contract.ui.UiActionKind#DELETE}) — for a {@code ClientBinding} it
 * matches a
 * generated typed-client method name, for a {@code ServiceBinding} it selects
 * the input-port call.
 * </p>
 *
 * {@snippet :
 *
 * UiAction delete = new UiAction("Delete", UiActionKind.DELETE, null, "deleteById", true);
 * }
 *
 * @param  label       the human-readable label shown on the control
 * @param  kind        the neutral action intent
 * @param  targetRoute the route to navigate to, or {@code null} if the action
 *                     performs a data operation in place
 * @param  operationId the data-operation identifier, or {@code null} if the
 *                     action only navigates
 * @param  confirm     whether the UI must confirm before performing the action
 * @param  featureFlag the flag gating this action's visibility, or {@code null}
 *                     when the action is always offered
 * @author             Malcolm Rozé
 * @since              0.9.0
 */
public record UiAction(
    String label, UiActionKind kind, @Nullable String targetRoute, @Nullable String operationId, boolean confirm,
    @Nullable String featureFlag) {

    /**
     * Canonical constructor validating the non-null components.
     *
     * @param label       the human-readable label
     * @param kind        the neutral action intent
     * @param targetRoute the route to navigate to, or {@code null}
     * @param operationId the data-operation identifier, or {@code null}
     * @param confirm     whether to confirm before performing the action
     * @param featureFlag the gating flag, or {@code null}
     */
    public UiAction {

        Objects.requireNonNull(label, "label");
        Objects.requireNonNull(kind, "kind");
    }

    /**
     * Creates an action that is always offered.
     *
     * <p>
     * The common case: most actions are unconditional, so this keeps the
     * gating component out of sight everywhere a flag is not involved.
     * </p>
     *
     * @param label       the human-readable label
     * @param kind        the neutral action intent
     * @param targetRoute the route to navigate to, or {@code null}
     * @param operationId the data-operation identifier, or {@code null}
     * @param confirm     whether to confirm before performing the action
     */
    public UiAction(
        final String label, final UiActionKind kind, final @Nullable String targetRoute,
        final @Nullable String operationId, final boolean confirm) {

        this(label, kind, targetRoute, operationId, confirm, null);
    }

    /**
     * Indicates whether this action's visibility depends on a flag.
     *
     * @return {@code true} when a gating flag applies.
     */
    public boolean isGated() {

        return featureFlag != null;
    }
}

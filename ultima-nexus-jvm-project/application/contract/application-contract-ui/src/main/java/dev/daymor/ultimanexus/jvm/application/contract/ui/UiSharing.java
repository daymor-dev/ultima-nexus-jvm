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

import org.jspecify.annotations.Nullable;

/**
 * Who a row of an owned entity is for, as a shared-role holder chooses it on a form.
 *
 * <p>
 * The choice replaces the owner input: nobody types an owner the server would
 * overrule. {@link #PRIVATE} stores the row as the viewer's own and
 * {@link #EVERYONE} stores it shared — with no owner — which only a shared-role
 * holder may do.
 * </p>
 *
 * {@snippet :
 *
 * UiSharing chosen = UiSharing.fromParameter(request.getParameter("sharing"));
 * }
 *
 * @author Malcolm Rozé
 * @see    UiOwnership
 * @since  0.9.0
 */
public enum UiSharing {

    /** The row is the viewer's own. */
    PRIVATE(UiText.SHARING_PRIVATE),

    /** The row is shared, owned by nobody. */
    EVERYONE(UiText.SHARING_EVERYONE);

    /** The word a screen shows for this choice. */
    private final UiText word;

    UiSharing(final UiText word) {

        this.word = word;
    }

    /**
     * The word a screen shows for this choice.
     *
     * {@snippet :
     *
     * String text = resolver.resolve(UiSharing.EVERYONE.label());
     * }
     *
     * @return the translatable label.
     */
    public UiText label() {

        return word;
    }

    /**
     * Reads a submitted choice, falling back to {@link #PRIVATE}.
     *
     * <p>
     * A missing or unrecognised value keeps the row private: sharing is the choice
     * that discloses, so it is only ever made on purpose.
     * </p>
     *
     * {@snippet :
     *
     * UiSharing chosen = UiSharing.fromParameter("EVERYONE");
     * }
     *
     * @param  value the submitted constant name, or {@code null} when none was sent.
     * @return       the choice.
     */
    public static UiSharing fromParameter(final @Nullable String value) {

        if (EVERYONE.name().equals(value)) {

            return EVERYONE;
        }
        return PRIVATE;
    }
}

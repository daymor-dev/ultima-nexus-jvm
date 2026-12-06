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

import java.io.Serializable;

/**
 * Which appearance the person being rendered to chose.
 *
 * <p>
 * A named type rather than a {@code Supplier<UiAppearance>} for the reason
 * {@link UiLocaleSource} is one: the value is held by a Vaadin listener, and a
 * Vaadin listener is serialized whenever a session is persisted or moved between
 * nodes — a plain lambda type carries no such guarantee, so session replication
 * would fail at runtime rather than at compile time.
 * </p>
 *
 * <p>
 * It exists because the appearance must be known BEFORE the first byte is
 * rendered. A choice read from browser storage arrives after the page does, which
 * is the flash of the wrong theme that every hand-rolled switcher starts with; a
 * choice the server can read from the request does not.
 * </p>
 *
 * {@snippet :
 *
 * final UiAppearanceSource appearances = UiAppearanceSource.ofSystem();
 *
 * final UiAppearance appearance = appearances.currentAppearance();
 * }
 *
 * @author Malcolm Rozé
 * @see    UiAppearance
 * @since  0.9.0
 */
@FunctionalInterface
public interface UiAppearanceSource extends Serializable {

    /**
     * A source answering that no choice was made, so the device decides.
     *
     * <p>
     * The fallback for a render that happens with no person to have a preference,
     * and the default for an application that offers no switch at all.
     * </p>
     *
     * @return a source answering {@link UiAppearance#SYSTEM}.
     */
    static UiAppearanceSource ofSystem() {

        return () -> UiAppearance.SYSTEM;
    }

    /**
     * The appearance to render in.
     *
     * @return the choice, never {@code null}.
     */
    UiAppearance currentAppearance();
}

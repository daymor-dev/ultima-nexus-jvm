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

import java.util.Locale;

/**
 * Which appearance a person chose, as distinct from the one they end up seeing.
 *
 * <p>
 * The peer of {@link UiColorScheme} for a per-person choice: that enum says what an
 * application renders by default, this one what somebody picked on top of it.
 * {@link #SYSTEM} is a real third state rather than the absence of a choice —
 * somebody whose device switches at sunset expects the app to follow, and a
 * two-valued preference cannot say so once either side has been picked.
 * </p>
 *
 * <p>
 * The distinction matters when the choice is persisted. What is stored must be the
 * PREFERENCE and never the RESOLUTION: writing the resolved light-or-dark back
 * silently converts "follow my device" into a frozen "light" on the first render, so
 * the device's evening switch stops working and nothing reports an error.
 * </p>
 *
 * {@snippet :
 *
 * final UiColorScheme scheme = UiAppearance.DARK.resolve(UiColorScheme.LIGHT_DARK);
 * }
 *
 * @author Malcolm Rozé
 * @see    UiColorScheme
 * @since  0.9.0
 */
public enum UiAppearance {

    /** Follow the device, switching whenever it does. */
    SYSTEM,

    /** Always render light, whatever the device says. */
    LIGHT,

    /** Always render dark, whatever the device says. */
    DARK;

    /**
     * The color scheme this choice renders as, given the application's default.
     *
     * <p>
     * {@link #SYSTEM} answers the application default unchanged, which is what keeps
     * the device's own preference in play — the default is itself allowed to be one of
     * the OS-following pair.
     * </p>
     *
     * @param  applicationDefault the scheme the application ships.
     * @return                    the scheme to render with, never {@code null}.
     */
    public UiColorScheme resolve(final UiColorScheme applicationDefault) {

        return switch (this) {

            case SYSTEM -> applicationDefault;
            case LIGHT -> UiColorScheme.LIGHT;
            case DARK -> UiColorScheme.DARK;
        };
    }

    /**
     * How this choice is persisted and sent over the wire.
     *
     * @return the lower-case token naming this choice.
     */
    public String token() {

        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * The choice a stored token names.
     *
     * <p>
     * An unknown or absent token answers {@link #SYSTEM}: a preference that cannot be
     * understood is not a reason to override the device, and a value written by a newer
     * version must not break an older one.
     * </p>
     *
     * @param  token the persisted token, or {@code null} when none was stored.
     * @return       the choice it names, or {@link #SYSTEM}.
     */
    public static UiAppearance of(final String token) {

        if (token == null) {

            return SYSTEM;
        }
        final String trimmed = token.trim();

        for (final UiAppearance appearance: values()) {

            if (appearance.token().equalsIgnoreCase(trimmed)) {

                return appearance;
            }
        }

        return SYSTEM;
    }
}

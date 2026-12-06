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

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The built-in default {@link UiTheme} applied when a generated app declares no
 * theme of its own — the convention-over-configuration baseline.
 *
 * <p>
 * The default theme carries a neutral, professional token set every backend can
 * honor, so a generated app looks styled out of the box with no hand-written
 * CSS. Users override it by supplying their own {@link UiTheme}; the logic layer
 * is unaffected by the swap.
 * </p>
 *
 * {@snippet :
 *
 * UiTheme theme = DefaultTheme.get();
 *
 * String primary = theme.tokens().get("color.primary");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class DefaultTheme {

    /** The reserved name of the built-in default theme. */
    public static final String NAME = "default";

    /** Shared small-radius / small-space token value. */
    private static final String SMALL = "0.5rem";

    private DefaultTheme() {

        // Not instantiable
    }

    /**
     * Returns the built-in default theme.
     *
     * {@snippet :
     *
     * UiTheme theme = DefaultTheme.get();
     * }
     *
     * @return the built-in default {@link UiTheme}
     */
    public static UiTheme get() {

        final Map<String, String> tokens = new LinkedHashMap<>();
        tokens.put("color.primary", "#3b5bdb");
        tokens.put("color.surface", "#ffffff");
        tokens.put("color.text", "#1a1a1a");
        tokens.put("space.sm", SMALL);
        tokens.put("space.md", "1rem");
        tokens.put("space.lg", "2rem");
        tokens.put("radius", SMALL);
        tokens.put("font.body", "system-ui, sans-serif");
        tokens.put("density", "comfortable");
        return new UiTheme(NAME, tokens);
    }
}

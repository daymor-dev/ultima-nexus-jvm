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

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * The UI/UX layer of the neutral model — a named set of design tokens.
 *
 * <p>
 * A theme is deliberately separate from the frontend-logic layer so the two
 * evolve independently: swapping a theme needs no logic regeneration, and a
 * logic change needs no theme rewrite. The tokens are a neutral vocabulary each
 * backend maps onto its own theming mechanism (Vaadin Lumo CSS custom
 * properties, an htmx stylesheet, ...). Recognised keys include
 * {@code color.primary}, {@code color.surface}, {@code color.text},
 * {@code space.sm} / {@code space.md} / {@code space.lg}, {@code radius},
 * {@code font.body}, and {@code density}; a backend tolerates and ignores keys
 * it does not recognise.
 * </p>
 *
 * <p>
 * The token map preserves insertion order so generated stylesheets are
 * deterministic across builds.
 * </p>
 *
 * {@snippet :
 *
 * UiTheme theme = new UiTheme("default", Map.of("color.primary", "#3b5bdb", "radius", "0.5rem"));
 * }
 *
 * @param  name   the theme name
 * @param  tokens the ordered design-token key-value pairs
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
public record UiTheme(String name, Map<String, String> tokens) {

    /**
     * Canonical constructor validating the non-null components and defensively
     * copying the token map while preserving its insertion order.
     *
     * @param name   the theme name
     * @param tokens the ordered design-token key-value pairs
     */
    public UiTheme {

        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(tokens, "tokens");
        tokens = Collections.unmodifiableMap(new LinkedHashMap<>(tokens));
    }
}

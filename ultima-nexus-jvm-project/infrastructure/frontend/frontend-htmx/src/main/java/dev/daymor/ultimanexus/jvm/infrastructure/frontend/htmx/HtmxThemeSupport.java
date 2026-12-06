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

package dev.daymor.ultimanexus.jvm.infrastructure.frontend.htmx;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiAppearance;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiColorScheme;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiTheme;

/**
 * Maps a neutral {@link UiTheme} onto CSS custom properties for the htmx
 * fragments.
 *
 * <p>
 * This is the htmx realisation of the UI/UX layer: it emits the neutral design
 * tokens as {@code --un-*} CSS variables the shared templates read, so a theme
 * swap restyles the generated pages without touching the frontend-logic layer.
 * Unlike the Vaadin backend, which maps onto Lumo, htmx uses plain CSS variables,
 * keeping its footprint minimal while honouring the same neutral tokens. The
 * rendered block is served at runtime by the theme-css endpoint the shared layout
 * links, so a runtime-resolved theme restyles the pages with no static file to
 * edit.
 * </p>
 *
 * {@snippet :
 *
 * String css = HtmxThemeSupport.toCssVariables(DefaultTheme.get(), UiColorScheme.LIGHT);
 * // :root { color-scheme: light; --un-color-primary: #3b5bdb; --un-radius: 0.5rem; ... }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class HtmxThemeSupport {

    /**
     * The document attribute a per-person appearance choice is carried in.
     *
     * <p>
     * Public because the layout writes it and this class defines what it means; the two
     * would otherwise agree only by coincidence.
     * </p>
     */
    public static final String APPEARANCE_ATTRIBUTE = "data-un-appearance";

    /** The opening of the attribute selector each appearance override is keyed on. */
    private static final String ROOT_ATTRIBUTE_SELECTOR = ":root[";

    /**
     * The appearances that force a scheme, so each gets an attribute-narrowed rule.
     *
     * <p>
     * {@link UiAppearance#SYSTEM} is deliberately absent: following the device is the
     * unnarrowed {@code :root} rule, so an absent attribute needs no override at all. The
     * tokens come from the enum rather than being written here, which keeps the CSS selector
     * and the attribute the server writes from drifting apart.
     * </p>
     */
    private static final List<UiAppearance> APPEARANCE_OVERRIDES = List.of(UiAppearance.LIGHT, UiAppearance.DARK);

    /** Neutral-token to CSS-variable mapping, in a stable order. */
    private static final Map<String, String> CSS_VARIABLES = cssVariables();

    private HtmxThemeSupport() {

        // Not instantiable
    }

    /**
     * Renders the theme's recognised tokens and the color scheme as a
     * {@code :root} custom-property block.
     *
     * {@snippet :
     *
     * String css = HtmxThemeSupport.toCssVariables(theme, UiColorScheme.DARK);
     * }
     *
     * @param  theme  the neutral theme to map
     * @param  scheme the light/dark scheme to apply
     * @return        a {@code :root { ... }} CSS block setting the color scheme and
     *                the variables
     */
    public static String toCssVariables(final UiTheme theme, final UiColorScheme scheme) {

        final StringBuilder css = new StringBuilder(256);
        css.append(":root {\n  color-scheme: ").append(cssColorScheme(scheme)).append(";\n");

        for (final Map.Entry<String, String> token: theme.tokens().entrySet()) {

            final String cssVariable = CSS_VARIABLES.get(token.getKey());

            if (cssVariable != null) {

                css.append("  ").append(cssVariable).append(": ").append(token.getValue()).append(";\n");
            }
        }
        css.append("}\n");
        appendAppearanceOverrides(css);

        return css.toString();
    }

    /**
     * Emits the per-person appearance overrides the document attribute selects.
     *
     * <p>
     * Both overrides are in the ONE cacheable stylesheet rather than the scheme being
     * baked per person, because this sheet is served with a public cache header and a
     * shared ETag — a per-person scheme in here would be handed to the next person out
     * of a shared cache. The choice therefore travels as an attribute on the document,
     * which the server writes per request, and the sheet stays identical for everyone.
     * </p>
     *
     * <p>
     * {@code only light} / {@code only dark} rather than plain {@code light} /
     * {@code dark}: the {@code only} keyword forbids the browser from applying its own
     * automatic darkening on top, which would otherwise override a choice somebody made
     * explicitly.
     * </p>
     *
     * @param css the stylesheet being built
     */
    private static void appendAppearanceOverrides(final StringBuilder css) {

        for (final UiAppearance appearance: APPEARANCE_OVERRIDES) {

            // `only` forbids the browser from applying its own automatic darkening on top of a
            // choice somebody made explicitly, which plain `light`/`dark` would allow.
            css.append(ROOT_ATTRIBUTE_SELECTOR)
                .append(APPEARANCE_ATTRIBUTE)
                .append("=\"")
                .append(appearance.token())
                .append("\"] { color-scheme: only ")
                .append(cssColorScheme(appearance.resolve(UiColorScheme.LIGHT)))
                .append("; }\n");
        }
    }

    private static String cssColorScheme(final UiColorScheme scheme) {

        return switch (scheme) {

            case LIGHT -> "light";
            case DARK -> "dark";
            case LIGHT_DARK -> "light dark";
            case DARK_LIGHT -> "dark light";
        };
    }

    private static Map<String, String> cssVariables() {

        final Map<String, String> variables = new LinkedHashMap<>();
        variables.put("color.primary", "--un-color-primary");
        variables.put("color.surface", "--un-color-surface");
        variables.put("color.text", "--un-color-text");
        variables.put("space.sm", "--un-space-sm");
        variables.put("space.md", "--un-space-md");
        variables.put("space.lg", "--un-space-lg");
        variables.put("radius", "--un-radius");
        variables.put("font.body", "--un-font-body");
        return variables;
    }
}

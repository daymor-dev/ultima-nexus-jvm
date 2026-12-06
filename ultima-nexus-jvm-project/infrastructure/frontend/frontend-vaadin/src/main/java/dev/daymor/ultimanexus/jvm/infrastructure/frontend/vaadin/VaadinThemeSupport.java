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

package dev.daymor.ultimanexus.jvm.infrastructure.frontend.vaadin;

import java.util.LinkedHashMap;
import java.util.Map;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiBaseTheme;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiColorScheme;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiTheme;

/**
 * Maps a neutral {@link UiTheme} onto the CSS custom properties of the configured
 * Vaadin base theme.
 *
 * <p>
 * This is the Vaadin realisation of the UI/UX layer: it translates the neutral
 * design tokens a theme carries into the variables the active base theme reads, so
 * a theme swap restyles the generated app without touching the frontend-logic
 * layer. Lumo and Aura expose different, non-interchangeable custom-property
 * vocabularies — Lumo reads {@code --lumo-*}, Aura reads {@code --aura-*}, and a
 * variable of the wrong prefix has no effect — so the token set emitted depends on
 * the base theme. Only the tokens a base theme is meant to be re-branded through
 * are emitted, at the {@code html} root the base theme reads: for Aura that is the
 * accent color (both schemes) and, when it differs from Aura's own, the light
 * surface color; the rest of the design system — its typography, dark-scheme
 * palette, spacing and gradients — is left to the base theme's own well-tuned
 * scale rather than flattened by a generic default. The rendered block is injected
 * into the served document at startup by {@code VaadinThemeInjector}, so a
 * runtime-resolved theme restyles the app with no static theme file.
 * </p>
 *
 * {@snippet :
 *
 * String css = VaadinThemeSupport.toStyles(DefaultTheme.get(), UiColorScheme.LIGHT, UiBaseTheme.AURA);
 * // html { color-scheme: light; --aura-accent-color-light: #3b5bdb; --aura-accent-color-dark: #3b5bdb; }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class VaadinThemeSupport {

    /** The neutral primary-color token key. */
    private static final String COLOR_PRIMARY = "color.primary";

    /** The neutral surface-color token key. */
    private static final String COLOR_SURFACE = "color.surface";

    /** The neutral body-font token key. */
    private static final String FONT_BODY = "font.body";

    /** Neutral-token to Lumo-variable mapping, in a stable order. */
    private static final Map<String, String> LUMO_VARIABLES = lumoVariables();

    /** Aura's own default surface color; a matching neutral surface adds no override. */
    private static final String AURA_DEFAULT_SURFACE = "#ffffff";

    /** Suffix for the light-scheme variant of an Aura scheme variable. */
    private static final String LIGHT_SUFFIX = "-light";

    /** Suffix for the dark-scheme variant of an Aura scheme variable. */
    private static final String DARK_SUFFIX = "-dark";

    /**
     * Neutral tokens that map to an {@code -light}/{@code -dark}-suffixed pair of
     * Aura variables (Aura computes its palette from these accent/background seeds).
     */
    private static final Map<String, String> AURA_SCHEME_VARIABLES = auraSchemeVariables();

    private VaadinThemeSupport() {

        // Not instantiable
    }

    /**
     * Renders the theme's recognised tokens and the color scheme as a
     * custom-property block, in the vocabulary of the active base theme, applied to
     * the document root.
     *
     * {@snippet :
     *
     * String css = VaadinThemeSupport.toStyles(theme, UiColorScheme.DARK, UiBaseTheme.LUMO);
     * }
     *
     * @param  theme     the neutral theme to map
     * @param  scheme    the light/dark scheme to apply
     * @param  baseTheme the active base theme whose variable vocabulary to emit
     * @return           a {@code html { ... }} CSS block setting the color scheme
     *                   and the base theme's variables
     */
    public static String toStyles(final UiTheme theme, final UiColorScheme scheme, final UiBaseTheme baseTheme) {

        final StringBuilder css = new StringBuilder(256);
        css.append("html {\n  color-scheme: ").append(cssColorScheme(scheme)).append(";\n");

        if (baseTheme == UiBaseTheme.AURA) {

            appendAuraVariables(css, theme);
        } else {

            appendLumoVariables(css, theme);
        }
        return css.append("}\n").toString();
    }

    private static void appendLumoVariables(final StringBuilder css, final UiTheme theme) {

        for (final Map.Entry<String, String> token: theme.tokens().entrySet()) {

            final String lumoVariable = LUMO_VARIABLES.get(token.getKey());

            if (lumoVariable != null) {

                appendVariable(css, lumoVariable, token.getValue());
            }
        }
    }

    private static void appendAuraVariables(final StringBuilder css, final UiTheme theme) {

        final Map<String, String> tokens = theme.tokens();

        appendAuraAccent(css, tokens.get(COLOR_PRIMARY));
        appendAuraSurface(css, tokens.get(COLOR_SURFACE));
    }

    private static void appendAuraAccent(final StringBuilder css, final String primary) {

        if (primary == null) {

            return;
        }
        final String accent = AURA_SCHEME_VARIABLES.get(COLOR_PRIMARY);
        appendVariable(css, accent + LIGHT_SUFFIX, primary);
        appendVariable(css, accent + DARK_SUFFIX, primary);
    }

    private static void appendAuraSurface(final StringBuilder css, final String surface) {

        if (surface == null || AURA_DEFAULT_SURFACE.equalsIgnoreCase(surface)) {

            return;
        }
        appendVariable(css, AURA_SCHEME_VARIABLES.get(COLOR_SURFACE) + LIGHT_SUFFIX, surface);
    }

    private static void appendVariable(final StringBuilder css, final String variable, final String value) {

        css.append("  ").append(variable).append(": ").append(value).append(";\n");
    }

    private static String cssColorScheme(final UiColorScheme scheme) {

        return switch (scheme) {

            case LIGHT -> "light";
            case DARK -> "dark";
            case LIGHT_DARK -> "light dark";
            case DARK_LIGHT -> "dark light";
        };
    }

    /**
     * Returns the served stylesheet URL of the given base theme, or the empty
     * string for {@link UiBaseTheme#NONE}.
     *
     * <p>
     * The Lumo and Aura theme stylesheets ship on the classpath under
     * {@code META-INF/resources}, so the returned URL is served as an ordinary
     * static resource — linking it needs no build-time theme annotation, which is
     * what lets the base theme be switched from configuration.
     * </p>
     *
     * <p>
     * The URL is context-path-relative (no leading slash) so the {@code <link>}
     * resolves against the served page's {@code <base href=".">} and stays valid
     * whether the application runs at the servlet root or under a context path such
     * as {@code /api} — the same way the framework's own generated resource links
     * behave.
     * </p>
     *
     * {@snippet :
     *
     * String url = VaadinThemeSupport.baseThemeUrl(UiBaseTheme.AURA); // "aura/aura.css"
     * }
     *
     * @param  baseTheme the base theme to resolve
     * @return           the stylesheet URL, or the empty string when none
     */
    public static String baseThemeUrl(final UiBaseTheme baseTheme) {

        return switch (baseTheme) {

            case LUMO -> "lumo/lumo.css";
            case AURA -> "aura/aura.css";
            case NONE -> "";
        };
    }

    private static Map<String, String> lumoVariables() {

        final Map<String, String> variables = new LinkedHashMap<>();
        variables.put(COLOR_PRIMARY, "--lumo-primary-color");
        variables.put(COLOR_SURFACE, "--lumo-base-color");
        variables.put("color.text", "--lumo-body-text-color");
        variables.put("space.md", "--lumo-space-m");
        variables.put("radius", "--lumo-border-radius-m");
        variables.put(FONT_BODY, "--lumo-font-family");
        return variables;
    }

    private static Map<String, String> auraSchemeVariables() {

        final Map<String, String> variables = new LinkedHashMap<>();
        variables.put(COLOR_PRIMARY, "--aura-accent-color");
        variables.put(COLOR_SURFACE, "--aura-background-color");
        return variables;
    }
}

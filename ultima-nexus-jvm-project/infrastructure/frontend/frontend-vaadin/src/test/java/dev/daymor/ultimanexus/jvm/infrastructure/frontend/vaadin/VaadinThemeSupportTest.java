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

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.ui.DefaultTheme;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiBaseTheme;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiColorScheme;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiTheme;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link VaadinThemeSupport} covering the per-base-theme token
 * vocabulary and the served stylesheet URLs.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class VaadinThemeSupportTest {

    /** The default theme's primary color value. */
    private static final String PRIMARY_COLOR = "#3b5bdb";

    /** The Aura dark-background variable, which the default theme must never override. */
    private static final String AURA_BACKGROUND_DARK = "--aura-background-color-dark";

    @Test
    void shouldEmitLumoVariablesForLumoBaseTheme() {

        final String css = VaadinThemeSupport.toStyles(DefaultTheme.get(), UiColorScheme.DARK, UiBaseTheme.LUMO);

        assertThat(css).contains("color-scheme: dark;")
            .contains("--lumo-primary-color: " + PRIMARY_COLOR + ";")
            .doesNotContain("--aura-");
    }

    @Test
    void shouldEmitAuraVariablesForAuraBaseTheme() {

        final String css = VaadinThemeSupport.toStyles(DefaultTheme.get(), UiColorScheme.LIGHT, UiBaseTheme.AURA);

        assertThat(css).contains("color-scheme: light;")
            .contains("--aura-accent-color-light: " + PRIMARY_COLOR + ";")
            .contains("--aura-accent-color-dark: " + PRIMARY_COLOR + ";")
            .doesNotContain("--lumo-");
    }

    @Test
    void shouldNotOverrideAuraTypographyOrDarkBackgroundWhenSurfaceIsAuraDefault() {

        final String css = VaadinThemeSupport.toStyles(DefaultTheme.get(), UiColorScheme.LIGHT_DARK, UiBaseTheme.AURA);

        assertThat(css).doesNotContain("--aura-font-family")
            .doesNotContain(AURA_BACKGROUND_DARK)
            .doesNotContain("--aura-background-color-light");
    }

    @Test
    void shouldOverrideOnlyLightBackgroundWhenSurfaceDiffersFromAuraDefault() {

        final Map<String, String> tokens = new LinkedHashMap<>();
        tokens.put("color.primary", PRIMARY_COLOR);
        tokens.put("color.surface", "#101418");
        final UiTheme theme = new UiTheme("branded", tokens);

        final String css = VaadinThemeSupport.toStyles(theme, UiColorScheme.LIGHT_DARK, UiBaseTheme.AURA);

        assertThat(css).contains("--aura-background-color-light: #101418;").doesNotContain(AURA_BACKGROUND_DARK);
    }

    @Test
    void shouldResolveBaseThemeStylesheetUrls() {

        assertThat(VaadinThemeSupport.baseThemeUrl(UiBaseTheme.LUMO)).isEqualTo("lumo/lumo.css");
        assertThat(VaadinThemeSupport.baseThemeUrl(UiBaseTheme.AURA)).isEqualTo("aura/aura.css");
        assertThat(VaadinThemeSupport.baseThemeUrl(UiBaseTheme.NONE)).isEmpty();
    }
}

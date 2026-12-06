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

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import dev.daymor.ultimanexus.jvm.application.contract.ui.DefaultTheme;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiColorScheme;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiTheme;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link HtmxThemeController}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HtmxThemeControllerTest {

    /** The expected content type of the served stylesheet. */
    private static final String TEXT_CSS = "text/css";

    /** HTTP 200 OK. */
    private static final int HTTP_OK = 200;

    /** The design-token key varied across the two themes. */
    private static final String PRIMARY_TOKEN = "color.primary";

    /** The rule an explicit light choice narrows on. */
    private static final String LIGHT_OVERRIDE = "[data-un-appearance=\"light\"] { color-scheme: only light; }";

    /** The rule an explicit dark choice narrows on. */
    private static final String DARK_OVERRIDE = "[data-un-appearance=\"dark\"] { color-scheme: only dark; }";

    @Test
    void shouldServeResolvedThemeTokensAsCss() {

        final HtmxThemeController controller = new HtmxThemeController(DefaultTheme.get(), UiColorScheme.LIGHT);

        final ResponseEntity<String> response = controller.themeCss();

        assertThat(response.getStatusCode().value()).isEqualTo(HTTP_OK);
        assertThat(response.getBody()).contains("--un-color-primary: #3b5bdb;").contains("color-scheme: light;");
        assertThat(response.getHeaders().getContentType()).isNotNull();
        assertThat(response.getHeaders().getContentType().toString()).isEqualTo(TEXT_CSS);
        assertThat(response.getHeaders().getETag()).isNotBlank();
        assertThat(response.getHeaders().getCacheControl()).contains("max-age");
    }

    // The sheet is served with a PUBLIC cache header and a shared ETag, so it must be identical for
    // everyone: a per-person scheme baked in here would be handed to the next person out of a shared
    // cache. Both overrides therefore ship in the one sheet and the choice travels as an attribute.
    @Test
    void shouldCarryBothAppearanceOverridesSoTheSheetStaysTheSameForEveryone() {

        final String light = new HtmxThemeController(DefaultTheme.get(), UiColorScheme.LIGHT_DARK).themeCss().getBody();
        final String dark = new HtmxThemeController(DefaultTheme.get(), UiColorScheme.DARK_LIGHT).themeCss().getBody();

        assertThat(light).contains(LIGHT_OVERRIDE).contains(DARK_OVERRIDE);
        assertThat(dark).as("the overrides do not depend on the application's own default")
            .contains(LIGHT_OVERRIDE)
            .contains(DARK_OVERRIDE);
    }

    // `only` forbids the browser applying its own automatic darkening over an explicit choice.
    @Test
    void shouldForbidTheBrowserOverridingAnExplicitChoice() {

        final String css = new HtmxThemeController(DefaultTheme.get(), UiColorScheme.LIGHT_DARK).themeCss().getBody();

        assertThat(css).doesNotContain("[data-un-appearance=\"light\"] { color-scheme: light; }");
    }

    // Following the device is the unnarrowed :root rule, so it needs no override of its own.
    @Test
    void shouldNotNarrowOnFollowingTheDeviceBecauseThatIsTheDefaultRule() {

        final String css = new HtmxThemeController(DefaultTheme.get(), UiColorScheme.LIGHT_DARK).themeCss().getBody();

        assertThat(css).doesNotContain("data-un-appearance=\"system\"");
    }

    @Test
    void shouldTagDifferentThemesWithDifferentEtags() {

        final HtmxThemeController light
            = new HtmxThemeController(new UiTheme("t", Map.of(PRIMARY_TOKEN, "#111111")), UiColorScheme.LIGHT);
        final HtmxThemeController dark
            = new HtmxThemeController(new UiTheme("t", Map.of(PRIMARY_TOKEN, "#222222")), UiColorScheme.DARK);

        final String lightEtag = light.themeCss().getHeaders().getETag();
        final String darkEtag = dark.themeCss().getHeaders().getETag();

        assertThat(lightEtag).isNotEqualTo(darkEtag);
    }
}

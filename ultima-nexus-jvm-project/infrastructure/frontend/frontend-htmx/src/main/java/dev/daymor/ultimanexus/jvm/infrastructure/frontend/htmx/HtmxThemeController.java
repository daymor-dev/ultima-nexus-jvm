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

import java.time.Duration;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiColorScheme;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiTheme;

/**
 * Serves the resolved neutral theme as a CSS stylesheet the shared htmx layout
 * links.
 *
 * <p>
 * The generated htmx pages carry no static theme file, so the resolved theme —
 * which a monorepo application supplies from {@code ultima-nexus.frontend.*} or a
 * custom {@code UiTheme} bean — reaches the pages through this endpoint. The shared
 * layout links {@code /ultima-nexus-frontend/theme.css} once, and this controller
 * renders the theme's tokens as {@code --un-*} custom properties through
 * {@link HtmxThemeSupport}. The response carries a cache header and an entity tag
 * derived from the theme, so an unchanged theme short-circuits to a
 * {@code 304 Not Modified} and a theme change busts the cached stylesheet
 * automatically — a config change restyles every page with no regeneration.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * HtmxThemeController htmxThemeController(final UiTheme theme) {
 *
 *     return new HtmxThemeController(theme, UiColorScheme.LIGHT_DARK);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    HtmxThemeSupport
 * @since  0.9.0
 */
@RestController
public class HtmxThemeController {

    /** The path the shared layout links the theme stylesheet from. */
    public static final String THEME_CSS_PATH = "/ultima-nexus-frontend/theme.css";

    /** How long a client may cache the theme stylesheet before revalidating. */
    private static final Duration CACHE_MAX_AGE = Duration.ofHours(1);

    /** The pre-rendered theme stylesheet, computed once from the resolved theme. */
    private final String css;

    /** The entity tag identifying this theme, so an unchanged theme returns 304. */
    private final String eTag;

    /**
     * Builds the controller for the given resolved theme and color scheme.
     *
     * @param theme  the resolved neutral theme to serve
     * @param scheme the light/dark scheme to apply
     */
    public HtmxThemeController(final UiTheme theme, final UiColorScheme scheme) {

        this.css = HtmxThemeSupport.toCssVariables(theme, scheme);
        this.eTag = "\"" + Integer.toHexString(css.hashCode()) + "\"";
    }

    /**
     * Serves the theme stylesheet with a cache header and an entity tag.
     *
     * @return the theme CSS as a cacheable {@code text/css} response
     */
    @GetMapping(value = THEME_CSS_PATH, produces = "text/css")
    public ResponseEntity<String> themeCss() {

        return ResponseEntity.ok()
            .cacheControl(CacheControl.maxAge(CACHE_MAX_AGE).cachePublic())
            .eTag(eTag)
            .contentType(MediaType.valueOf("text/css"))
            .body(css);
    }
}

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

import java.io.Serial;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

import com.vaadin.flow.server.ServiceInitEvent;
import com.vaadin.flow.server.VaadinServiceInitListener;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiAppearance;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiAppearanceSource;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiBaseTheme;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiColorScheme;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiTheme;

/**
 * Applies the resolved neutral {@link UiTheme} to every served Vaadin page.
 *
 * <p>
 * A generated Vaadin frontend has no static theme file, so the base theme, the
 * design tokens, and the color scheme — which a monorepo application supplies from
 * {@code ultima-nexus.frontend.*} or a custom {@code UiTheme} bean — must reach the
 * page at runtime. This listener registers an {@code IndexHtmlRequestListener}
 * that, on every served page, adds a stylesheet {@code <link>} for the configured
 * base theme (Aura by default, Lumo or none by configuration) and appends a single
 * {@code <style>} block mapping the theme's tokens onto that base theme's custom
 * properties through {@link VaadinThemeSupport} and declaring the light/dark
 * {@code color-scheme}. Because it modifies the bootstrap document, the styling is
 * present before first paint — no flash of an unthemed page — and it reads live
 * from the injected theme, so switching the base theme or a token restyles the
 * whole app from configuration with no regeneration.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * VaadinThemeInjector vaadinThemeInjector(final UiTheme theme) {
 *
 *     return new VaadinThemeInjector(theme, UiColorScheme.LIGHT_DARK, UiBaseTheme.AURA);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    VaadinThemeSupport
 * @since  0.9.0
 */
public final class VaadinThemeInjector implements VaadinServiceInitListener {

    /** Serialization version. */
    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * The style block for each appearance, pre-rendered.
     *
     * <p>
     * Strings rather than the {@link UiTheme} they came from, because this listener is
     * serialized whenever a Vaadin session is persisted or moved between nodes and
     * {@code UiTheme} is not serializable — holding it would fail session replication at
     * runtime. Pre-rendering also keeps the per-page cost a map lookup.
     * </p>
     */
    private final Map<UiAppearance, String> themeStyles;

    /** Where a person's own appearance choice is read from. */
    private final UiAppearanceSource appearances;

    /** The URL of the base-theme stylesheet to link, or blank to link none. */
    private final String baseThemeUrl;

    /**
     * Builds the injector for the given resolved theme, color scheme, and base
     * theme.
     *
     * @param theme     the resolved neutral theme to apply
     * @param scheme    the light/dark scheme to apply
     * @param baseTheme the base design system to link and whose variable vocabulary
     *                  to emit
     */
    public VaadinThemeInjector(final UiTheme theme, final UiColorScheme scheme, final UiBaseTheme baseTheme) {

        this(theme, scheme, baseTheme, UiAppearanceSource.ofSystem());
    }

    /**
     * Builds the injector for a theme a person can choose the appearance of.
     *
     * <p>
     * One style block is pre-rendered per appearance, and the served page picks the one
     * the person chose. That is what buys the choice being right in the first byte — the
     * alternative is a page that renders one appearance and then corrects itself, which
     * is the flash this exists to avoid.
     * </p>
     *
     * @param theme       the resolved neutral theme to apply
     * @param scheme      the light/dark scheme the application ships as its default
     * @param baseTheme   the base design system to link and whose variable vocabulary
     *                    to emit
     * @param appearances where a person's own choice is read from
     */
    public VaadinThemeInjector(
        final UiTheme theme, final UiColorScheme scheme, final UiBaseTheme baseTheme,
        final UiAppearanceSource appearances) {

        final Map<UiAppearance, String> styles = new EnumMap<>(UiAppearance.class);

        for (final UiAppearance appearance: UiAppearance.values()) {

            styles.put(appearance, VaadinThemeSupport.toStyles(theme, appearance.resolve(scheme), baseTheme));
        }
        this.themeStyles = Collections.unmodifiableMap(styles);
        this.appearances = appearances;
        this.baseThemeUrl = VaadinThemeSupport.baseThemeUrl(baseTheme);
    }

    /**
     * The style block an appearance renders with.
     *
     * <p>
     * Exposed so the mapping from a choice to a scheme can be asserted without standing up a
     * Vaadin service: reading the served document is the only other way to see it, and a test
     * that cannot see it is a test that cannot tell a working override from a frozen one.
     * </p>
     *
     * @param  appearance the choice to render for
     * @return            the CSS block that appearance is served
     */
    public String stylesFor(final UiAppearance appearance) {

        return themeStyles.get(appearance);
    }

    @Override
    public void serviceInit(final ServiceInitEvent event) {

        event.addIndexHtmlRequestListener(response -> applyTheme(response.getDocument()));
    }

    private void applyTheme(final Document document) {

        if (!baseThemeUrl.isBlank()) {

            final Element baseThemeLink = document.createElement("link");
            baseThemeLink.attr("rel", "stylesheet");
            baseThemeLink.attr("href", baseThemeUrl);
            document.head().appendChild(baseThemeLink);
        }
        final Element style = document.createElement("style");
        style.attr("id", "un-theme");
        style.appendText(themeStyles.get(appearances.currentAppearance()));
        document.head().appendChild(style);
    }
}

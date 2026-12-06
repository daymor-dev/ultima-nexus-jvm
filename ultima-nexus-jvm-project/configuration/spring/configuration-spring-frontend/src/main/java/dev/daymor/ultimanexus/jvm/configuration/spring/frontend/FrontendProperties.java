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

package dev.daymor.ultimanexus.jvm.configuration.spring.frontend;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

import dev.daymor.ultimanexus.jvm.application.contract.ui.DefaultTheme;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiBaseTheme;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiColorScheme;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiTheme;

/**
 * Runtime configuration for the framework's generated frontend, bound from
 * {@code ultima-nexus.frontend.*}.
 *
 * <p>
 * Which views are generated for an entity is decided by the
 * {@code @GenerateFrontend} annotation on its source record; these properties
 * govern only how the generated Vaadin and htmx views are styled. A blank
 * {@code theme.name} keeps the framework default palette; any {@code theme.tokens}
 * entry overrides one design token by key (for example {@code color.primary});
 * {@code base-theme} chooses the Vaadin base design system (Aura by default, Lumo
 * or none); and {@code color-scheme} selects light, dark, or an OS-following
 * scheme. So a monorepo application restyles its whole generated frontend from
 * configuration without touching generated code, and an application that declares
 * its own {@link UiTheme} bean takes the tokens over wholesale.
 * </p>
 *
 * {@snippet lang=properties :
 * # application.properties
 * ultima-nexus.frontend.theme.name=corporate
 * ultima-nexus.frontend.theme.tokens.color.primary=#0057b8
 * ultima-nexus.frontend.base-theme=aura
 * ultima-nexus.frontend.color-scheme=dark
 * }
 *
 * @param  theme           the theme overrides applied over the framework default.
 * @param  baseTheme       the Vaadin base design system, or {@code null} for Aura.
 * @param  colorScheme     the light/dark scheme, or {@code null} for the
 *                         OS-following default.
 * @param  serviceRegistry the service-registry admin-page settings; never
 *                         {@code null} after construction.
 * @param  languages       the language tags the application ships translations
 *                         for, as {@code ultima-nexus.frontend.languages}; empty
 *                         when it ships none.
 * @author                 Malcolm Rozé
 * @since                  0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.frontend")
public record FrontendProperties(
    @Nullable Theme theme, @Nullable UiBaseTheme baseTheme, @Nullable UiColorScheme colorScheme,
    ServiceRegistry serviceRegistry, List<String> languages) {

    /**
     * Canonical constructor substituting empty registry settings when the
     * service-registry page is not configured, so callers never null-check
     * before reading the service list.
     *
     * @param theme           the theme overrides.
     * @param baseTheme       the base design system.
     * @param colorScheme     the light/dark scheme.
     * @param serviceRegistry the registry-page settings, or {@code null} when
     *                        the page is not configured.
     * @param languages       the language tags the application ships translations
     *                        for, or {@code null} when it ships none.
     */
    public FrontendProperties {

        if (languages == null) {

            languages = List.of();
        } else {

            languages = List.copyOf(languages);
        }

        if (serviceRegistry == null) {

            serviceRegistry = new ServiceRegistry(List.of());
        }
    }

    /**
     * Resolves the effective theme: the framework default when nothing is
     * configured, otherwise the default palette with the configured name and any
     * token overrides applied.
     *
     * @return the resolved theme, never {@code null}.
     */
    public UiTheme resolveTheme() {

        final UiTheme base = DefaultTheme.get();

        if (theme == null) {

            return base;
        }
        final Map<String, String> tokens = new LinkedHashMap<>(base.tokens());
        tokens.putAll(theme.tokens());
        String name = theme.name();

        if (name == null) {

            name = base.name();
        }
        return new UiTheme(name, tokens);
    }

    /**
     * The languages a Vaadin frontend reports supporting.
     *
     * <p>
     * Declared as {@code ultima-nexus.frontend.languages}, e.g.
     * {@code en,fr,ja}. Vaadin asks its provider which languages exist so it can
     * negotiate against the browser's {@code Accept-Language}; Spring's
     * {@code MessageSource} has no such list, so the application states it once
     * here and both renderers honour it.
     * </p>
     *
     * <p>
     * An empty list is the correct answer for an application that ships no
     * translations: Vaadin then keeps the server default, which is exactly what
     * the un-translated case should render.
     * </p>
     *
     * @return the locales, in the order declared.
     */
    public List<Locale> resolveLocales() {

        return languages().stream().map(Locale::forLanguageTag).toList();
    }

    /**
     * Resolves the base design system, defaulting to Aura — Vaadin's own
     * out-of-the-box default design system — when unconfigured.
     *
     * @return the resolved base theme, never {@code null}.
     */
    public UiBaseTheme resolveBaseTheme() {

        if (baseTheme == null) {

            return UiBaseTheme.AURA;
        }
        return baseTheme;
    }

    /**
     * Resolves the color scheme, defaulting to the OS-following light scheme when
     * unconfigured.
     *
     * @return the resolved color scheme, never {@code null}.
     */
    public UiColorScheme resolveColorScheme() {

        if (colorScheme == null) {

            return UiColorScheme.LIGHT_DARK;
        }
        return colorScheme;
    }

    /**
     * The theme overrides applied over the framework default palette.
     *
     * @param  name   the theme name, or {@code null} to keep the default name.
     * @param  tokens the design-token overrides, keyed by token name.
     * @author        Malcolm Rozé
     * @since         0.9.0
     */
    public record Theme(@Nullable String name, Map<String, String> tokens) {

        /**
         * Canonical constructor applying an empty override map when none is
         * configured and copying it defensively, preserving iteration order.
         *
         * @param name   the theme name override.
         * @param tokens the token overrides, or {@code null} for none.
         */
        public Theme {

            if (tokens == null) {

                tokens = Map.of();
            } else {

                tokens = Collections.unmodifiableMap(new LinkedHashMap<>(tokens));
            }
        }

        /**
         * Returns a fresh copy of the token overrides, so the record never leaks
         * its internal collection reference.
         *
         * @return the token overrides, order-preserving and detached.
         */
        @Override
        public Map<String, String> tokens() {

            return Collections.unmodifiableMap(new LinkedHashMap<>(tokens));
        }
    }

    /**
     * Settings for the read-only service-registry admin page.
     *
     * <p>
     * The page reports on the services named here. It cannot discover the set
     * itself: a resolver answers about names it is given, and neither static
     * configuration nor a registry offers a reliable "every service this
     * application might call" listing. Leaving the list empty keeps the page
     * off, which is the right default for a surface that exposes internal
     * addresses.
     * </p>
     *
     * @param  services the logical service names the page reports on.
     * @author          Malcolm Rozé
     * @since           0.9.0
     */
    public record ServiceRegistry(List<String> services) {

        /**
         * Canonical constructor applying an empty list when no services are
         * configured and copying it defensively.
         *
         * @param services the configured service names, or {@code null} for
         *                 none.
         */
        public ServiceRegistry {

            if (services == null) {

                services = List.of();
            } else {

                services = List.copyOf(services);
            }
        }
    }
}

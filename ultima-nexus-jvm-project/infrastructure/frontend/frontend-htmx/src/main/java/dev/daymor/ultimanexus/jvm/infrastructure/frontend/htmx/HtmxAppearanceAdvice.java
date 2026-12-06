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

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiAppearance;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiColorScheme;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiLocaleSource;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiPreferenceText;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiTextResolver;

/**
 * Supplies the appearance and language of the person being rendered to, so the
 * shared layout is correct in its first byte.
 *
 * <p>
 * On the server rather than in a script, because a choice read from browser storage
 * arrives after the page does: the page renders one appearance and then corrects
 * itself, which is the flash every hand-rolled switcher starts with. The choice
 * travels in a cookie, which arrives WITH the request, so the document can carry it
 * from the start and no pre-paint script is needed.
 * </p>
 *
 * <p>
 * The language is supplied here too because the document's {@code lang} is what
 * assistive technology picks its pronunciation from, and a page whose text is
 * translated while its {@code lang} still says English is read aloud in the wrong
 * accent.
 * </p>
 *
 * {@snippet :
 *
 * // Registered automatically; the shared layout reads ${unAppearance} and ${unLanguage}.
 * }
 *
 * @author Malcolm Rozé
 * @see    CookieAppearanceSource
 * @since  0.9.0
 */
@ControllerAdvice(annotations = HtmxView.class)
public class HtmxAppearanceAdvice {

    /** The scheme the application ships, which a person's own choice overrides. */
    private final UiColorScheme applicationScheme;

    /** Where the rendered language is read from. */
    private final UiLocaleSource locales;

    /** Resolves each option's name into the rendered language. */
    private final UiTextResolver textResolver;

    /**
     * Builds the advice over the application's default scheme.
     *
     * @param applicationScheme the light/dark scheme the application ships
     * @param locales           where the rendered language is read from
     * @param textResolver      resolves each option's name for the rendered language
     */
    public HtmxAppearanceAdvice(
        final UiColorScheme applicationScheme, final UiLocaleSource locales, final UiTextResolver textResolver) {

        this.applicationScheme = applicationScheme;
        this.locales = locales;
        this.textResolver = textResolver;
    }

    /**
     * Exposes the appearances a person can pick between.
     *
     * @return every appearance, in declaration order so the device-following one is first
     */
    @ModelAttribute("unAppearanceOptions")
    public List<UiAppearance> appearanceOptions() {

        return List.of(UiAppearance.values());
    }

    /**
     * Exposes the group's own name, which a radio group needs in addition to each option's.
     *
     * @return the translated word naming the choice
     */
    @ModelAttribute("unAppearanceLabel")
    public String appearanceLabel() {

        return textResolver.resolve(UiPreferenceText.APPEARANCE);
    }

    /**
     * Exposes each appearance's translated name.
     *
     * @return the name for every appearance
     */
    @ModelAttribute("unAppearanceNames")
    public Map<UiAppearance, String> appearanceNames() {

        final Map<UiAppearance, String> names = new EnumMap<>(UiAppearance.class);
        names.put(UiAppearance.SYSTEM, textResolver.resolve(UiPreferenceText.APPEARANCE_SYSTEM));
        names.put(UiAppearance.LIGHT, textResolver.resolve(UiPreferenceText.APPEARANCE_LIGHT));
        names.put(UiAppearance.DARK, textResolver.resolve(UiPreferenceText.APPEARANCE_DARK));

        return Collections.unmodifiableMap(names);
    }

    /**
     * Exposes the chosen appearance as the token the stylesheet's override selects.
     *
     * @param  request the request whose cookie carries the choice
     * @return         the token naming the choice
     */
    @ModelAttribute("unAppearance")
    public String appearance(final HttpServletRequest request) {

        return CookieAppearanceSource.readFrom(request).token();
    }

    /**
     * Exposes the scheme for the document's {@code color-scheme} meta tag.
     *
     * <p>
     * The meta tag carries the RESOLVED scheme rather than the choice, because it is
     * read by the browser and not by this framework's own CSS — and it is what paints
     * the canvas before any stylesheet has loaded.
     * </p>
     *
     * @param  request the request whose cookie carries the choice
     * @return         the CSS {@code color-scheme} value
     */
    @ModelAttribute("unColorScheme")
    public String colorScheme(final HttpServletRequest request) {

        final UiAppearance appearance = CookieAppearanceSource.readFrom(request);

        return switch (appearance.resolve(applicationScheme)) {

            case LIGHT -> "light";
            case DARK -> "dark";
            case LIGHT_DARK -> "light dark";
            case DARK_LIGHT -> "dark light";
        };
    }

    /**
     * Exposes the rendered language as a BCP 47 tag for the document's {@code lang}.
     *
     * @return the language tag
     */
    @ModelAttribute("unLanguage")
    public String language() {

        final Locale locale = locales.currentLocale();

        return locale.toLanguageTag();
    }
}

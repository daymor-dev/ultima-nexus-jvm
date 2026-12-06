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

import java.util.Locale;

import com.vaadin.flow.i18n.I18NProvider;
import com.vaadin.flow.server.VaadinService;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiWord;

/**
 * The framework's own words, in the language the current UI is reading.
 *
 * <p>
 * A static lookup rather than an injected collaborator, because the views that
 * need it are constructed by generated subclasses: threading a resolver through
 * every constructor would change the signature of every generated view for a
 * cross-cutting concern, and a consumer's hand-written subclass would have to
 * thread it too.
 * </p>
 *
 * <p>
 * Falls back to the word baked into {@link UiWord} whenever no provider is
 * registered or the key is absent — so a Vaadin application that ships no
 * translations renders exactly what it rendered before this existed.
 * </p>
 *
 * {@snippet :
 *
 * final Button save = new Button(VaadinText.of(UiText.SAVE));
 * }
 *
 * @author Malcolm Rozé
 * @see    "MessageSourceI18NProvider"
 * @since  0.9.0
 */
public final class VaadinText {

    private VaadinText() {

        // Not instantiable
    }

    /**
     * The translated word, or the framework's own English.
     *
     * @param  text the word to show.
     * @return      the text to render, never {@code null}.
     */
    public static String of(final UiWord text) {

        return resolve(text.messageKey(), text.text());
    }

    /**
     * The translation for a key, or {@code fallback} when there is none.
     *
     * <p>
     * The overload for an application's own words — an entity name or a field
     * label — whose keys come from
     * {@link dev.daymor.ultimanexus.jvm.application.contract.ui.UiEntityText}.
     * </p>
     *
     * @param  key      the bundle key.
     * @param  fallback the text to show when the key resolves to nothing.
     * @return          the text to render, never {@code null}.
     */
    public static String resolve(final String key, final String fallback) {

        final I18NProvider provider = provider();

        if (provider == null) {

            return fallback;
        }
        final String translated = provider.getTranslation(key, locale());

        // A provider reports a miss as null, as blank, or — by Vaadin's own convention — as the
        // key itself. All three mean "untranslated", and all three must render as the fallback
        // rather than putting a key on someone's screen.
        if (translated == null || translated.isBlank() || translated.equals(key)) {

            return fallback;
        }

        return translated;
    }

    private static I18NProvider provider() {

        final VaadinService service = VaadinService.getCurrent();

        if (service == null) {

            return null;
        }

        return service.getInstantiator().getI18NProvider();
    }

    private static Locale locale() {

        final Locale current = VaadinLocaleSupport.currentLocale();

        if (current == null) {

            return Locale.getDefault();
        }

        return current;
    }
}

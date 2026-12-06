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

import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiLocaleSource;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiTextResolver;

/**
 * Resolves rendered text through Spring's own message bundles.
 *
 * <p>
 * The server-rendered half of localisation, and the one backend both renderers
 * share: an application keeps its translations in {@code messages.properties}
 * whichever frontend it generated, and a framework that read them from two
 * places would make the same key answer differently on each page.
 * </p>
 *
 * <p>
 * Where the locale comes from is the part that differs, which is why it arrives
 * as a {@link UiLocaleSource} rather than being read here. Spring publishes a request's
 * locale on {@link LocaleContextHolder}, but that is a thread-local bound to a
 * request — and a Vaadin view runs outside one, so reading it there would
 * silently answer with the server default no matter what the user chose. Each
 * renderer supplies the lookup that is correct for it.
 * </p>
 *
 * <p>
 * Falls back rather than throwing on a missing key, which is why the framework's
 * own keys need no bundle to exist: an application that ships no
 * {@code messages.properties} renders the sentence baked into
 * {@code UiFailure}, and one that translates half of them renders the other
 * half in English rather than showing a key.
 * </p>
 *
 * {@snippet :
 *
 * final UiTextResolver resolver = MessageSourceUiTextResolver.ofRequestLocale(() -> messageSource);
 *
 * final String shown = resolver.resolve(UiFailure.CONFLICT);
 * }
 *
 * @author Malcolm Rozé
 * @see    UiTextResolver
 * @since  0.9.0
 */
public final class MessageSourceUiTextResolver implements UiTextResolver {

    /** Serialization version. */
    private static final long serialVersionUID = 1L;

    /**
     * Where the bundles come from, asked once per lookup.
     * A supplier rather than the {@link MessageSource} itself, because a Vaadin
     * session holding this resolver is serialized when it is persisted or moved
     * between nodes and a live Spring bean cannot travel in one. The supplier is
     * a serializable reference to the bean's own lookup, so a replicated session
     * finds the bundles again rather than deserializing a null.
     */
    private final UiTextBundles bundles;

    /** Where the locale for a lookup comes from. */
    private final UiLocaleSource locales;

    /**
     * Wires the resolver to the application's bundles and a locale source.
     *
     * @param bundleSource supplies the bundles each lookup reads.
     * @param localeSource supplies the locale each lookup uses;
     *                     {@link #ofRequestLocale(UiTextBundles)} is the
     *                     servlet-request default.
     */
    public MessageSourceUiTextResolver(final UiTextBundles bundleSource, final UiLocaleSource localeSource) {

        this.bundles = bundleSource;
        this.locales = localeSource;
    }

    /**
     * A resolver taking its locale from the current servlet request.
     *
     * <p>
     * The right choice for a rendered page: Spring has already resolved the
     * request's locale — from {@code Accept-Language}, a cookie, or the session,
     * per the application's {@code LocaleResolver} — before a controller runs.
     * </p>
     *
     * @param  bundleSource supplies the bundles each lookup reads.
     * @return              a resolver bound to the request locale.
     */
    public static MessageSourceUiTextResolver ofRequestLocale(final UiTextBundles bundleSource) {

        return new MessageSourceUiTextResolver(bundleSource, LocaleContextHolder::getLocale);
    }

    @Override
    public String resolve(final String key, final String fallback) {

        final MessageSource messages = bundles.messageSource();

        if (messages == null) {

            return fallback;
        }

        return messages.getMessage(key, null, fallback, locales.currentLocale());
    }
}

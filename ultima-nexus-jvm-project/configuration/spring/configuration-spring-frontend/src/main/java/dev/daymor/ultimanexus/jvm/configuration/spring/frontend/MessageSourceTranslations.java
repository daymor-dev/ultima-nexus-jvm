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

import java.io.Serializable;
import java.util.List;
import java.util.Locale;

import com.vaadin.flow.i18n.I18NProvider;
import org.jspecify.annotations.Nullable;
import org.springframework.context.MessageSource;
import org.springframework.context.NoSuchMessageException;

/**
 * Lets Vaadin's own {@code getTranslation} read Spring's message bundles.
 *
 * <p>
 * Vaadin translates through an {@link I18NProvider} and Spring through a
 * {@link MessageSource}; without a bridge an application would keep two copies of
 * every translation, and the same key could answer differently on a Vaadin view
 * and an htmx page. Bridging means a consumer writes one
 * {@code messages_fr.properties} and both renderers read it.
 * </p>
 *
 * <p>
 * Registered only when the application has not supplied an {@code I18NProvider}
 * of its own, so declaring one still takes precedence.
 * </p>
 *
 * {@snippet :
 * // Registered automatically; a view calls getTranslation(key) as usual.
 * }
 *
 * @author Malcolm Rozé
 * @see    FrontendAutoConfig
 * @since  0.9.0
 */
public final class MessageSourceTranslations implements I18NProvider {

    /** Serialization version. */
    private static final long serialVersionUID = 1L;

    /**
     * Where the bundles come from, asked once per lookup.
     * The same indirection the rendered frontend's resolver uses, and for the same
     * reason: Vaadin serializes this provider with a session, and a live Spring bean
     * cannot travel in one. Holding the lookup rather than the bean means a
     * replicated session finds the bundles again instead of deserializing a null.
     */
    private final Bundles bundles;

    /** The languages this provider reports supporting. */
    private final List<Locale> locales;

    /**
     * Bridges Vaadin's translation lookup onto Spring's bundles.
     *
     * @param bundleSource    supplies the bundles each lookup reads.
     * @param providedLocales the languages the application ships translations for.
     */
    public MessageSourceTranslations(final Bundles bundleSource, final List<Locale> providedLocales) {

        this.bundles = bundleSource;
        this.locales = List.copyOf(providedLocales);
    }

    @Override
    public List<Locale> getProvidedLocales() {

        return locales;
    }

    @Override
    public String getTranslation(final String key, final Locale locale, final Object... params) {

        // Vaadin's own convention is to return a decorated key for a missing one, which is
        // developer-facing text on a user's screen. Returning the key alone instead lets the
        // caller — VaadinText — recognise the miss and substitute the framework's wording.
        final MessageSource messages = bundles.messageSource();

        if (messages == null) {

            return key;
        }

        try {

            return messages.getMessage(key, params, locale);
        } catch (final NoSuchMessageException absent) {

            return key;
        }
    }

    /**
     * Where this provider finds the application's bundles.
     *
     * <p>
     * Declared here rather than shared with the rendered frontend's own equivalent
     * because the two modules are independent: a Vaadin-only application does not
     * have the htmx module on its classpath, and a type it cannot load is not a
     * seam it can use.
     * </p>
     */
    @FunctionalInterface
    public interface Bundles extends Serializable {

        /**
         * The bundles to resolve against, or {@code null} when none are reachable.
         *
         * @return the message source, or {@code null}.
         */
        @Nullable
        MessageSource messageSource();
    }
}

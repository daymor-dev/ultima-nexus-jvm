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

import com.vaadin.flow.component.UI;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiLocaleSource;

/**
 * The locale of the Vaadin UI handling the current thread, when there is one.
 *
 * <p>
 * Reading {@link UI#getCurrent()} is a static lookup against thread-local state,
 * so it answers {@code null} on any thread Vaadin is not driving — a scheduled
 * task, an event listener, a test. Isolating the read here keeps every caller
 * from repeating that null check and from depending on the static directly.
 * </p>
 *
 * {@snippet :
 *
 * final Locale locale = VaadinLocaleSupport.currentLocale();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class VaadinLocaleSupport {

    private VaadinLocaleSupport() {

        // Not instantiable
    }

    /**
     * The current UI's locale, or {@code null} off a Vaadin thread.
     *
     * @return the locale in effect, or {@code null} when no UI is current.
     */
    @Nullable
    public static Locale currentLocale() {

        final UI ui = UI.getCurrent();

        if (ui == null) {

            return null;
        }

        return ui.getLocale();
    }

    /**
     * A locale source reading the current UI, falling back off a Vaadin thread.
     *
     * <p>
     * What a Vaadin application supplies instead of the request-bound default:
     * a view outlives the request that created it, so the locale lives on the UI.
     * The fallback covers a notification raised from a background thread, where
     * there is no current UI to ask.
     * </p>
     *
     * @param  fallback the locale to use when no UI is current.
     * @return          the locale source for a Vaadin frontend.
     */
    public static UiLocaleSource localeSource(final Locale fallback) {

        return () -> {

            final Locale current = currentLocale();

            if (current == null) {

                return fallback;
            }

            return current;
        };
    }
}

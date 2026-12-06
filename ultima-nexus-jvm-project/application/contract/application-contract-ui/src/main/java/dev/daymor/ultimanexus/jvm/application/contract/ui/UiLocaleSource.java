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

package dev.daymor.ultimanexus.jvm.application.contract.ui;

import java.io.Serializable;
import java.util.Locale;

/**
 * Which language the person being rendered to is reading.
 *
 * <p>
 * A named type rather than a {@code Supplier<Locale>} because the value is held
 * by a Vaadin listener, and a Vaadin listener is serialized whenever a session is
 * persisted or moved between nodes — a plain lambda type carries no such
 * guarantee, so session replication would fail at runtime rather than at compile
 * time.
 * </p>
 *
 * <p>
 * It exists at all because the two renderers disagree about where the answer
 * lives: a rendered page reads the locale Spring resolved for the request, while
 * a Vaadin view reads the one held on the UI, which outlives any request. Both
 * are correct for their renderer and neither works for the other.
 * </p>
 *
 * {@snippet :
 *
 * final UiLocaleSource locales = UiLocaleSource.ofDefault();
 *
 * final Locale locale = locales.currentLocale();
 * }
 *
 * @author Malcolm Rozé
 * @see    UiTextResolver
 * @since  0.9.0
 */
@FunctionalInterface
public interface UiLocaleSource extends Serializable {

    /**
     * A source answering with the JVM's default locale.
     *
     * <p>
     * The fallback for a lookup that happens off any request and outside any UI —
     * a scheduled task, a startup log line — where there is no person to have a
     * preference.
     * </p>
     *
     * @return a source answering with {@link Locale#getDefault()}.
     */
    static UiLocaleSource ofDefault() {

        return Locale::getDefault;
    }

    /**
     * The locale to render in.
     *
     * @return the locale, never {@code null}.
     */
    Locale currentLocale();
}

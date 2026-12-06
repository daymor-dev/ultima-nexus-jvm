/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.kmp.frontend

import kotlinx.browser.localStorage
import kotlinx.browser.window

/**
 * Keeps preferences in the browser's own storage.
 *
 * `localStorage` is the right place for an interface preference and the wrong place for a credential: a script that
 * reads which theme somebody likes learns nothing worth having, while losing the choice on every reload would make the
 * switcher feel broken.
 *
 * Every access is guarded. A browser in private mode, or one with site data blocked, throws on the accessor itself
 * rather than returning null — an unguarded read there takes the whole app down before the first frame.
 *
 * @see PreferenceStore
 * @author Malcolm Rozé
 * @since 0.9.0
 */
public class BrowserPreferenceStore : PreferenceStore {

    override suspend fun read(key: String): String? = runCatching { localStorage.getItem(key) }.getOrNull()

    override suspend fun write(key: String, value: String) {
        runCatching { localStorage.setItem(key, value) }
    }

    /**
     * Applies an appearance choice to the document itself.
     *
     * Compose draws onto a canvas, so nothing it renders can tell the browser what the page's own furniture should look
     * like. The scrollbars, the area around the canvas and the default form-control colours come from the document's
     * `color-scheme`, and a dark app on a light document shows a white margin and light scrollbars. Setting it here is
     * the only place that can be fixed.
     *
     * Only the appearance key is acted on; any other preference is left alone.
     */
    override suspend fun applied(key: String, value: String) {
        if (!key.endsWith(APPEARANCE_SUFFIX)) {
            return
        }
        runCatching { window.document.documentElement?.setAttribute(APPEARANCE_ATTRIBUTE, value) }
    }

    private companion object {

        /** Identifies the appearance preference whatever namespace it is stored under. */
        const val APPEARANCE_SUFFIX = "appearance"

        /**
         * The attribute the stylesheet keys `color-scheme` off.
         *
         * An attribute rather than an inline `style`, so the page decides what each value means in CSS and can also
         * colour its own furniture the same way.
         */
        const val APPEARANCE_ATTRIBUTE = "data-appearance"
    }
}

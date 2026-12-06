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

/**
 * The light/dark color scheme a themed frontend renders with — neutral of any
 * rendering backend.
 *
 * <p>
 * The scheme is part of the UI/UX layer, resolved once for the whole generated
 * app and honored by each backend through its own mechanism (a Vaadin color-scheme
 * attribute on the document, a CSS {@code color-scheme} declaration for htmx). The
 * two {@code *_DARK} / {@code *_LIGHT} pairs follow the operating-system
 * preference and only decide which side wins when the OS expresses none, so an app
 * can respect the user's system choice without any per-user code.
 * </p>
 *
 * {@snippet :
 *
 * if (scheme == UiColorScheme.DARK) {
 *
 *     // render dark
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum UiColorScheme {

    /** Always render the light scheme. */
    LIGHT,

    /** Always render the dark scheme. */
    DARK,

    /** Follow the operating-system preference, defaulting to light when none. */
    LIGHT_DARK,

    /** Follow the operating-system preference, defaulting to dark when none. */
    DARK_LIGHT
}

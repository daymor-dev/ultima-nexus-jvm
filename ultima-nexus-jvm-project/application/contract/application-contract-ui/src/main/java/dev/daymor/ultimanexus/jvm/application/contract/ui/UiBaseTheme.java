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
 * The base design system a themed frontend layers its neutral tokens onto —
 * neutral of any rendering backend.
 *
 * <p>
 * The base theme supplies the component look a backend starts from; the neutral
 * {@link UiTheme} tokens then override the parts the app wants to brand. Only the
 * rich full-component backend honors a base theme (a Vaadin frontend links the
 * chosen theme's stylesheet); a minimal-CSS backend such as htmx has no component
 * library to base on and ignores it. {@link #NONE} links no base theme, leaving
 * the app to supply its own component styling.
 * </p>
 *
 * {@snippet :
 *
 * UiBaseTheme base = UiBaseTheme.LUMO;
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum UiBaseTheme {

    /** Vaadin's Lumo design system — the default base. */
    LUMO,

    /** Vaadin's Aura design system. */
    AURA,

    /** No base design system; the app supplies its own component styling. */
    NONE
}

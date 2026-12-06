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
 * The words the framework's interface preferences show.
 *
 * <p>
 * Separate from {@link UiText} because these are a separate concern: the CRUD chrome
 * names what a screen does, while these name what a person has chosen about how the
 * whole app looks and reads. Both share one key namespace through {@link UiWord}, so a
 * translation file does not care which catalogue a word came from.
 * </p>
 *
 * {@snippet :
 *
 * final String label = resolver.resolve(UiPreferenceText.APPEARANCE);
 * }
 *
 * @author Malcolm Rozé
 * @see    UiWord
 * @since  0.9.0
 */
public enum UiPreferenceText implements UiWord {

    /** Names the language choice. */
    LANGUAGE("Language"),

    /** Names the light/dark appearance choice. */
    APPEARANCE("Appearance"),

    /** The appearance choice that follows the device's own setting. */
    APPEARANCE_SYSTEM("System"),

    /** The appearance choice that is always light. */
    APPEARANCE_LIGHT("Light"),

    /** The appearance choice that is always dark. */
    APPEARANCE_DARK("Dark");

    /** The word shown when no translation exists. */
    private final String defaultText;

    UiPreferenceText(final String defaultText) {

        this.defaultText = defaultText;
    }

    @Override
    public String text() {

        return defaultText;
    }
}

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

import java.util.Locale;

/**
 * One translatable word the framework puts on a screen.
 *
 * <p>
 * Implemented by the catalogues that hold those words — {@link UiText} for the
 * chrome every application sees, {@link UiOpsText} for the operational pages. They
 * are separate enumerations because they are separate concerns, and one interface
 * because they are one vocabulary: a resolver, a bundle and a test treat them
 * alike.
 * </p>
 *
 * {@snippet :
 *
 * final String label = resolver.resolve(UiText.SAVE);
 *
 * final String heading = resolver.resolve(UiOpsText.SAGA);
 * }
 *
 * @author Malcolm Rozé
 * @see    UiTextResolver
 * @since  0.9.0
 */
public interface UiWord {

    /** The shared prefix, so every framework word is greppable as one set. */
    String KEY_PREFIX = "ultima-nexus.ui.";

    /**
     * The word shown when no translation exists.
     *
     * @return the default English text.
     */
    String text();

    /**
     * The enumeration constant's name, supplied by {@link Enum#name()}.
     *
     * @return the constant name.
     */
    String name();

    /**
     * The bundle key a translation is looked up under.
     *
     * <p>
     * Derived from the constant name, so a new word cannot be added without
     * getting a key and the key cannot drift from the constant it names. Shared
     * here rather than repeated per catalogue, which is what keeps both
     * enumerations in one key namespace.
     * </p>
     *
     * @return the key, of the form {@code ultima-nexus.ui.save}.
     */
    default String messageKey() {

        return KEY_PREFIX + name().toLowerCase(Locale.ROOT).replace('_', '.');
    }
}

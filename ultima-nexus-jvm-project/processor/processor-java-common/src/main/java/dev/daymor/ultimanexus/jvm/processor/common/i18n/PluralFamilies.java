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

package dev.daymor.ultimanexus.jvm.processor.common.i18n;

import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import org.jspecify.annotations.Nullable;

/**
 * Which keys of a bundle are plural forms.
 *
 * <p>
 * A key whose last part is a plural category ({@code one}, {@code other}, ...) is one form of a plural message when
 * the message has an {@code other} form; the message is the key without that part, called its family.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    TranslationAudit
 * @since  0.9.0
 */
public final class PluralFamilies {

    private PluralFamilies() {

        // Not instantiable
    }

    /**
     * The plural families a table declares: a family is a key that has an {@code .other} form.
     *
     * <p>
     * Requiring {@code other} is what keeps an ordinary key that happens to end in a category name (a
     * {@code repeat.one} next to {@code repeat.all}) an ordinary key.
     * </p>
     *
     * @param  keys the keys of one table.
     * @return      each family's key and the categories it has.
     */
    public static Map<String, Set<String>> of(final Iterable<String> keys) {

        final Set<String> bases = new TreeSet<>();

        for (final String key: keys) {

            if (PluralCategories.OTHER.equals(categoryOf(key))) {

                bases.add(familyOf(key));
            }
        }
        final Map<String, Set<String>> families = new TreeMap<>();

        for (final String key: keys) {

            final String category = categoryOf(key);

            if (category != null && bases.contains(familyOf(key))) {

                families.computeIfAbsent(familyOf(key), PluralFamilies::newSet).add(category);
            }
        }

        return families;
    }

    private static Set<String> newSet(final String ignored) {

        return new TreeSet<>();
    }

    /**
     * The category a key ends in.
     *
     * @param  key a key.
     * @return     the category, or {@code null} when the key's last part is not one.
     */
    public static @Nullable String categoryOf(final String key) {

        final int dot = key.lastIndexOf('.');

        if (dot > 0 && PluralCategories.isCategory(key.substring(dot + 1))) {

            return key.substring(dot + 1);
        }

        return null;
    }

    /**
     * The key without its category.
     *
     * @param  key a key ending in a category.
     * @return     the family's key.
     */
    public static String familyOf(final String key) {

        return key.substring(0, key.lastIndexOf('.'));
    }

    /**
     * Whether a key is a form of one of the given families.
     *
     * @param  key      a key.
     * @param  families the families of the default bundle.
     * @return          {@code true} when the key is {@code <family>.<category>}.
     */
    public static boolean isForm(final String key, final Map<String, Set<String>> families) {

        return categoryOf(key) != null && families.containsKey(familyOf(key));
    }
}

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

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Sorts the keys of a bundle into word enumerations.
 *
 * <p>
 * A key is {@code <namespace>.<group>.<name...>}. The group becomes the enumeration ({@code library} to
 * {@code LibraryWord}), the name the constant ({@code noResults} and {@code no.results} both to {@code NO_RESULTS}).
 * A key with two parts goes to the {@code General} group. A plural family is one word. The framework's own
 * {@code ultima-nexus.} keys have no word here.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    KmpTranslationEmitter
 * @since  0.9.0
 */
final class WordGroups {

    /** The group of a key that has no group part. */
    private static final String GENERAL = "general";

    /** The smallest number of parts a key needs to name a group. */
    private static final int PARTS_WITH_GROUP = 3;

    /** Where the name begins in a key that names a group. */
    private static final int NAME_AFTER_GROUP = 2;

    /** The constants by group, then by constant name; each holds the default text and the key. */
    private final Map<String, Map<String, Word>> groups = new TreeMap<>();

    /** The word that took each constant, to name both when two collide. */
    private final Map<String, String> taken = new TreeMap<>();

    /**
     * Sorts a catalogue's default keys.
     *
     * @param  catalogue                the bundles.
     * @return                          the groups.
     * @throws IllegalArgumentException when two keys would become the same constant.
     */
    static Map<String, Map<String, Word>> of(final TranslationCatalogue catalogue) {

        final WordGroups sorted = new WordGroups();
        final String tag = catalogue.defaultTag();
        final Map<String, Set<String>> families = PluralFamilies.of(catalogue.keys(tag));

        for (final String key: catalogue.keys(tag)) {

            if (!key.startsWith(TranslationAudit.FRAMEWORK_PREFIX)) {

                sorted.add(catalogue, tag, key, families);
            }
        }

        return sorted.groups;
    }

    private void add(
        final TranslationCatalogue catalogue, final String tag, final String key,
        final Map<String, Set<String>> families) {

        final boolean form = PluralFamilies.isForm(key, families);

        if (form && !key.endsWith("." + PluralCategories.OTHER)) {

            return;
        }
        String word = key;

        if (form) {

            word = PluralFamilies.familyOf(key);
        }
        final String[] parts = word.split("\\.");
        String group = GENERAL;
        int nameFrom = 1;

        if (parts.length >= PARTS_WITH_GROUP) {

            group = parts[1];
            nameFrom = NAME_AFTER_GROUP;
        }
        group = pascal(group);
        final String constant = constantOf(parts, nameFrom);
        final String clash = taken.put(group + "." + constant, word);

        if (clash != null) {

            throw new IllegalArgumentException(
                "The keys '" + clash + "' and '" + word + "' would both become " + group + "Word." + constant);
        }
        groups.computeIfAbsent(group, ignored -> new TreeMap<>())
            .put(constant, new Word(catalogue.message(tag, key), word));
    }

    private static String constantOf(final String[] parts, final int from) {

        final List<String> words = new ArrayList<>();

        for (int index = from; index < parts.length; index++) {

            for (final String piece: parts[index].split("(?<=[a-z0-9])(?=[A-Z])|[^A-Za-z0-9]+")) {

                if (!piece.isEmpty()) {

                    words.add(piece.toUpperCase(Locale.ROOT));
                }
            }
        }
        final String joined = String.join("_", words);

        if (joined.isEmpty() || Character.isDigit(joined.charAt(0))) {

            return "_" + joined;
        }

        return joined;
    }

    /**
     * A name in upper camel case.
     *
     * @param  text words separated by anything that is not a letter or digit.
     * @return      the words joined, each starting with a capital.
     */
    static String pascal(final String text) {

        final StringBuilder name = new StringBuilder();

        for (final String piece: text.split("[^A-Za-z0-9]+")) {

            if (!piece.isEmpty()) {

                name.append(Character.toUpperCase(piece.charAt(0))).append(piece, 1, piece.length());
            }
        }

        return name.toString();
    }

    /**
     * One constant of an enumeration.
     *
     * @param text the default language's text, for a plural word its {@code other} form.
     * @param key  the bundle key; for a plural word, its family.
     */
    record Word(String text, String key) {}
}

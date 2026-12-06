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

package dev.daymor.ultimanexus.jvm.configuration.spring.config;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Decides which {@code ultima-nexus.*} keys an application set that the framework does not
 * recognise, and names the key each one was probably meant to be.
 *
 * <p>
 * Pure logic, kept apart from the Spring hook so the matching can be unit tested: the whole
 * value of this check is the quality of the near-miss it reports, and that is awkward to
 * assert from inside a booting application.
 * </p>
 *
 * <p>
 * The defect it exists for is silent data loss rather than a failed startup. An unbound
 * property is discarded without a word, and a record's documented fallback then applies —
 * so a misspelled storage root sends an entire media library to the system temp directory,
 * where uploads, downloads and every test keep passing until a reboot clears it. A library
 * that loses its audio while insisting the tracks are still there is worse than one that
 * refuses to start.
 * </p>
 *
 * {@snippet :
 *
 * List<PropertyNamespaceReport.Unknown> unknown = PropertyNamespaceReport.of(configuredKeys, knownKeys);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class PropertyNamespaceReport {

    /** The prefix the framework owns and therefore may validate. */
    public static final String NAMESPACE = "ultima-nexus.";

    /** The furthest edit distance at which a suggestion is worth printing. */
    private static final int MAX_SUGGESTION_DISTANCE = 3;

    /** The shortest key for which a suggestion is attempted at all. */
    private static final int MIN_SUGGESTION_LENGTH = 4;

    /** The separator an environment variable spells a path boundary with. */
    private static final char ENV_SEPARATOR = '_';

    /** The framework's prefix as an environment variable spells it, dash written as a separator. */
    private static final String ENV_NAMESPACE = "ultima.nexus.";

    /** The framework's prefix as an environment variable spells it, dash dropped. */
    private static final String ENV_NAMESPACE_WITHOUT_DASH = "ultimanexus.";

    /** The cost of one differing character. */
    private static final int SUBSTITUTION_COST = 1;

    private PropertyNamespaceReport() {

        // Not instantiable
    }

    /**
     * Returns the configured keys the known set does not cover.
     *
     * <p>
     * A key is covered when it matches a known key exactly, or when a known key is a
     * <em>prefix</em> of it. The prefix rule is what keeps open-ended configuration working:
     * a map-valued property is declared once in the metadata and set under arbitrary
     * sub-keys, and an indexed list arrives as {@code …[0]}, neither of which can be
     * enumerated in advance.
     * </p>
     *
     * @param  configured every key an application set under the framework's namespace.
     * @param  known      every key the framework declares.
     * @return            the unrecognised keys, each with a suggestion where one is close
     *                    enough to be useful.
     */
    public static List<Unknown> of(final Collection<String> configured, final Set<String> known) {

        final List<Unknown> unknown = new ArrayList<>();

        for (final String key: configured) {

            if (!inNamespace(key) || isCovered(key, known)) {

                continue;
            }
            unknown.add(new Unknown(key, suggestionFor(key, known)));
        }

        return List.copyOf(unknown);
    }

    /**
     * Whether a key belongs to the namespace the framework owns.
     *
     * @param  key the configured key.
     * @return     {@code true} when the framework is entitled to judge it.
     */
    public static boolean inNamespace(final String key) {

        final String canonical = canonical(key);

        if (isEnvironmentVariable(key)) {

            return canonical.startsWith(ENV_NAMESPACE) || canonical.startsWith(ENV_NAMESPACE_WITHOUT_DASH);
        }

        return canonical.startsWith(NAMESPACE);
    }

    private static boolean isCovered(final String key, final Set<String> known) {

        final String canonical = canonical(key);

        for (final String candidate: known) {

            for (final String form: formsOf(candidate, isEnvironmentVariable(key))) {

                if (canonical.equals(form) || canonical.startsWith(form + '.') || canonical.startsWith(form + '[')) {

                    return true;
                }
            }
        }

        return false;
    }

    // Spring binds an environment variable by splitting it on underscores, and accepts a declared dash
    // either dropped (ULTIMANEXUS_FILE_BASEPATH) or written as a separator (ULTIMA_NEXUS_FILE_BASE_PATH), so
    // an environment variable cannot tell a dash from a dot: it is compared with both spellings of the key.
    private static List<String> formsOf(final String known, final boolean environmentVariable) {

        if (!environmentVariable) {

            return List.of(known);
        }

        return List.of(known.replace('-', '.'), known.replace("-", ""));
    }

    private static boolean isEnvironmentVariable(final String key) {

        return key.indexOf('.') < 0 && key.indexOf(ENV_SEPARATOR) >= 0;
    }

    /**
     * Reduces a key to the form the metadata declares it in.
     *
     * <p>
     * An environment variable arrives as {@code ULTIMA_NEXUS_FILE_BASE_PATH} and a system
     * property may be written in camel case, while the metadata is always kebab-case and
     * dot-separated. Comparing the raw spellings would report every legitimate
     * environment-variable override as unknown, which is the fastest way to make a warning
     * be ignored. An environment variable becomes lower case with each underscore a dot —
     * {@code ultima.nexus.file.base.path} — since it cannot say which of its separators was a
     * dash; the comparison accounts for that.
     * </p>
     *
     * @param  key the configured key.
     * @return     the canonical form.
     */
    public static String canonical(final String key) {

        if (isEnvironmentVariable(key)) {

            return key.toLowerCase(Locale.ROOT).replace(ENV_SEPARATOR, '.');
        }
        final StringBuilder canonical = new StringBuilder(key.length());

        for (int index = 0; index < key.length(); index++) {

            final char character = key.charAt(index);

            if (character == ENV_SEPARATOR) {

                canonical.append('.');
            } else if (Character.isUpperCase(character)) {

                appendCamelBoundary(canonical, character);
            } else {

                canonical.append(character);
            }
        }

        return canonical.toString();
    }

    private static void appendCamelBoundary(final StringBuilder canonical, final char character) {

        if (!canonical.isEmpty() && canonical.charAt(canonical.length() - 1) != '.') {

            canonical.append('-');
        }
        canonical.append(Character.toLowerCase(character));
    }

    /**
     * The known key a typo was probably meant to be, when one is close enough.
     *
     * @param  key   the unrecognised key.
     * @param  known every key the framework declares.
     * @return       the nearest known key, or empty when none is close.
     */
    private static Optional<String> suggestionFor(final String key, final Set<String> known) {

        final String canonical = canonical(key);

        if (canonical.length() < MIN_SUGGESTION_LENGTH) {

            return Optional.empty();
        }
        String best = null;
        int bestDistance = MAX_SUGGESTION_DISTANCE + 1;

        final boolean environmentVariable = isEnvironmentVariable(key);

        for (final String candidate: known) {

            for (final String form: formsOf(candidate, environmentVariable)) {

                final int distance = distance(canonical, form, bestDistance);

                if (distance < bestDistance) {

                    bestDistance = distance;
                    best = candidate;
                }
            }
        }

        return Optional.ofNullable(best);
    }

    // Levenshtein with an early exit: a candidate whose length alone puts it past the ceiling cannot
    // win, and the whole known set is walked per unknown key.
    private static int distance(final String left, final String right, final int ceiling) {

        if (Math.abs(left.length() - right.length()) >= ceiling) {

            return Integer.MAX_VALUE;
        }
        int[] previous = new int[right.length() + 1];
        int[] current = new int[right.length() + 1];

        for (int column = 0; column <= right.length(); column++) {

            previous[column] = column;
        }

        for (int row = 1; row <= left.length(); row++) {

            current[0] = row;

            for (int column = 1; column <= right.length(); column++) {

                int penalty = SUBSTITUTION_COST;

                if (left.charAt(row - 1) == right.charAt(column - 1)) {

                    penalty = 0;
                }
                final int substitution = previous[column - 1] + penalty;
                current[column] = Math.min(Math.min(current[column - 1] + 1, previous[column] + 1), substitution);
            }
            final int[] swap = previous;
            previous = current;
            current = swap;
        }

        return previous[right.length()];
    }

    /**
     * An unrecognised key and the key it was probably meant to be.
     *
     * @param  key        the key the application set.
     * @param  suggestion the nearest known key, when one is close enough to help.
     * @author            Malcolm Rozé
     * @since             0.9.0
     */
    public record Unknown(String key, Optional<String> suggestion) {

        /**
         * The line to report for this key.
         *
         * @return the message.
         */
        public String describe() {

            return suggestion.map(candidate -> key + " (did you mean " + candidate + "?)").orElse(key);
        }
    }
}

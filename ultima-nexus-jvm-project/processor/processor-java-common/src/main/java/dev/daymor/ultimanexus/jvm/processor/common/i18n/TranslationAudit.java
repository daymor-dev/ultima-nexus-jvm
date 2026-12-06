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
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Checks that every language of a {@link TranslationCatalogue} says everything the default language says.
 *
 * <p>
 * The build-time half of the translation pipeline: a missing key, a placeholder a translator dropped, a plural form a
 * language needs and does not have, and a message {@code MessageFormat} would mangle are all reported here, as one list
 * with the language and the keys named, instead of being found by a person reading a screen in that language.
 * </p>
 *
 * <p>
 * What is checked, per translated language:
 * </p>
 * <ul>
 * <li>every key of the default bundle is present (a plural family needs the forms the language's rules ask for);</li>
 * <li>no key is present that the default bundle does not declare, except the framework's own {@code ultima-nexus.}
 * keys, which an application may translate or reword;</li>
 * <li>a message uses the same {@code {0}}-style placeholders as the default (a plural family's non-{@code other} forms
 * may use fewer);</li>
 * <li>a message has no placeholder other than {@code {0}}, {@code {1}}, ..., and none contains a lone apostrophe
 * (which {@code MessageFormat} reads as the start of quoted text; write two).</li>
 * </ul>
 *
 * <p>
 * A plural family must have an {@code other} form in every language.
 * </p>
 *
 * {@snippet :
 *
 * final List<String> problems = TranslationAudit.check(catalogue);
 * }
 *
 * @author Malcolm Rozé
 * @see    TranslationCatalogue
 * @since  0.9.0
 */
public final class TranslationAudit {

    /** The prefix of the framework's own keys, which an application may add to a language without declaring. */
    public static final String FRAMEWORK_PREFIX = "ultima-nexus.";

    /** The separator of a plural family and its category. */
    private static final String DOT = ".";

    /** The language-and-problem separator of a report line. */
    private static final String COLON = ": ";

    /** The keys of a plural family's fallback form. */
    private static final String OTHER_SUFFIX = DOT + PluralCategories.OTHER;

    private TranslationAudit() {

        // Not instantiable
    }

    /**
     * Checks a catalogue.
     *
     * @param  catalogue the bundles read.
     * @return           the problems, empty when every language is complete; each names the language and the keys.
     */
    public static List<String> check(final TranslationCatalogue catalogue) {

        final List<String> problems = new ArrayList<>();
        final Map<String, Set<String>> families = PluralFamilies.of(catalogue.keys(catalogue.defaultTag()));
        final List<String> tags = new ArrayList<>(catalogue.languages());

        tags.add(0, catalogue.defaultTag());

        for (final String tag: tags) {

            checkSyntax(catalogue, tag, problems);
            checkForms(catalogue, tag, families, problems);
        }

        for (final String tag: catalogue.languages()) {

            checkKeys(catalogue, tag, families, problems);
            checkPlaceholders(catalogue, tag, families, problems);
        }

        return problems;
    }

    private static
        void checkSyntax(final TranslationCatalogue catalogue, final String tag, final List<String> problems) {

        for (final String key: catalogue.keys(tag)) {

            final String syntax = MessageSyntax.problem(catalogue.message(tag, key));

            if (syntax != null) {

                problems.add(tag + COLON + "'" + key + "' " + syntax);
            }
        }
    }

    private static void checkForms(
        final TranslationCatalogue catalogue, final String tag, final Map<String, Set<String>> families,
        final List<String> problems) {

        final Optional<Set<String>> required = PluralCategories.required(tag);

        if (families.isEmpty()) {

            return;
        }

        if (required.isEmpty()) {

            problems.add(tag
                + COLON
                + "the plural rules of this language are not known, so its plural forms cannot be"
                + " checked; add them to PluralCategories and to the runtime's PluralRules");

            return;
        }

        for (final String base: families.keySet()) {

            missingForms(required.get(), formsPresent(catalogue, tag, base))
                .ifPresent(missing -> problems.add(tag + COLON + "plural '" + base + "' lacks the form(s) " + missing));
        }
    }

    private static Set<String> formsPresent(final TranslationCatalogue catalogue, final String tag, final String base) {

        return PluralCategories.names()
            .stream()
            .filter(category -> catalogue.message(tag, base + DOT + category) != null)
            .collect(Collectors.toSet());
    }

    private static Optional<Set<String>> missingForms(final Set<String> required, final Set<String> present) {

        final Set<String> missing = new TreeSet<>(required);

        missing.removeAll(present);

        if (missing.isEmpty()) {

            return Optional.empty();
        }

        return Optional.of(missing);
    }

    private static void checkKeys(
        final TranslationCatalogue catalogue, final String tag, final Map<String, Set<String>> families,
        final List<String> problems) {

        final Set<String> defaults = new TreeSet<>(catalogue.keys(catalogue.defaultTag()));
        final Set<String> missing = new TreeSet<>();
        final Set<String> unknown = new TreeSet<>();

        for (final String key: defaults) {

            if (!PluralFamilies.isForm(key, families) && catalogue.message(tag, key) == null) {

                missing.add(key);
            }
        }

        for (final String key: catalogue.keys(tag)) {

            final boolean declared = defaults.contains(key) || PluralFamilies.isForm(key, families);

            if (!declared && !key.startsWith(FRAMEWORK_PREFIX)) {

                unknown.add(key);
            }
        }

        if (!missing.isEmpty()) {

            problems.add(tag + COLON + "missing " + missing.size() + " key(s): " + String.join(", ", missing));
        }

        if (!unknown.isEmpty()) {

            problems.add(tag + COLON + "key(s) the default bundle does not declare: " + String.join(", ", unknown));
        }
    }

    private static void checkPlaceholders(
        final TranslationCatalogue catalogue, final String tag, final Map<String, Set<String>> families,
        final List<String> problems) {

        final Set<String> mismatched = new TreeSet<>();

        for (final String key: catalogue.keys(tag)) {

            if (!placeholdersAgree(catalogue, tag, key, families)) {

                mismatched.add(key);
            }
        }

        if (!mismatched.isEmpty()) {

            problems
                .add(tag + COLON + "placeholders differ from the default bundle in: " + String.join(", ", mismatched));
        }
    }

    private static boolean placeholdersAgree(
        final TranslationCatalogue catalogue, final String tag, final String key,
        final Map<String, Set<String>> families) {

        final boolean form = PluralFamilies.isForm(key, families);
        String referenceKey = key;

        if (form) {

            referenceKey = PluralFamilies.familyOf(key) + OTHER_SUFFIX;
        }
        final String reference = catalogue.message(catalogue.defaultTag(), referenceKey);

        if (reference == null) {

            return true;
        }
        final Set<String> expected = MessageSyntax.placeholders(reference);
        final Set<String> actual = MessageSyntax.placeholders(catalogue.message(tag, key));

        if (form && !key.endsWith(OTHER_SUFFIX)) {

            return expected.containsAll(actual);
        }

        return expected.equals(actual);
    }
}

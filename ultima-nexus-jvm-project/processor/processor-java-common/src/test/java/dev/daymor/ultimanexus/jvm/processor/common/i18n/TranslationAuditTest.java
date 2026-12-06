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

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the build-time translation check.
 *
 * <p>
 * Each test names the defect a translator or a developer can introduce and asserts the report names the language and
 * the key, because a report that only says "incomplete" sends somebody looking for it.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class TranslationAuditTest {

    /** The default language. */
    private static final String ENGLISH = "en";

    /** The French language. */
    private static final String FRENCH = "fr";

    /** A plain key. */
    private static final String TITLE = "app.library.title";

    /** A key with a placeholder. */
    private static final String COUNT = "app.library.count";

    /** A plural family. */
    private static final String PLAYS = "app.history.plays";

    /** The one form of the family. */
    private static final String PLAYS_ONE = PLAYS + ".one";

    /** The other form of the family. */
    private static final String PLAYS_OTHER = PLAYS + ".other";

    /** The few form of the family. */
    private static final String PLAYS_FEW = PLAYS + ".few";

    /** The many form of the family. */
    private static final String PLAYS_MANY = PLAYS + ".many";

    /** The English title. */
    private static final String LIBRARY = "Library";

    /** The French title. */
    private static final String BIBLIOTHEQUE = "Bibliothèque";

    /** The start of a placeholder report. */
    private static final String PLACEHOLDER_REPORT = "fr: placeholders differ from the default bundle in: ";

    /** English one form. */
    private static final String ONE_PLAY = "{0} play";

    /** English other form. */
    private static final String MANY_PLAYS = "{0} plays";

    /** A Russian form. */
    private static final String RUSSIAN_FORM = "{0} воспр.";

    /** French one form. */
    private static final String UNE_LECTURE = "une lecture";

    /** A repeat mode whose key ends in a category name. */
    private static final String REPEAT_ONE = "app.player.repeat.one";

    /** The repeat mode beside it. */
    private static final String REPEAT_ALL = "app.player.repeat.all";

    /** French for all. */
    private static final String TOUT = "Tout";

    /** A message that counts. */
    private static final String COUNTING = "{0} tracks";

    private static Map<String, String> table(final String... pairs) {

        final Map<String, String> table = new HashMap<>();

        for (int index = 0; index < pairs.length; index += 2) {

            table.put(pairs[index], pairs[index + 1]);
        }

        return table;
    }

    private static
        List<String> check(final Map<String, String> defaults, final String tag, final Map<String, String> translated) {

        return TranslationAudit.check(TranslationCatalogue.of(ENGLISH, defaults, Map.of(tag, translated)));
    }

    @Test
    void shouldAcceptCompleteLanguage() {

        assertThat(
            check(table(TITLE, LIBRARY, COUNT, COUNTING), FRENCH, table(TITLE, BIBLIOTHEQUE, COUNT, "{0} titres")))
            .isEmpty();
    }

    @Test
    void shouldListEveryMissingKeyWithItsLanguage() {

        final List<String> problems
            = check(table(TITLE, LIBRARY, COUNT, COUNTING, "app.x", "X"), FRENCH, table(TITLE, BIBLIOTHEQUE));

        assertThat(problems).containsExactly("fr: missing 2 key(s): app.library.count, app.x");
    }

    @Test
    void shouldRefuseKeyUndeclaredByDefaultBundle() {

        final List<String> problems = check(table(TITLE, LIBRARY), FRENCH, table(TITLE, BIBLIOTHEQUE, "app.typo", "?"));

        assertThat(problems).containsExactly("fr: key(s) the default bundle does not declare: app.typo");
    }

    @Test
    void shouldLetLanguageRewordFrameworkKeys() {

        final List<String> problems
            = check(table(TITLE, LIBRARY), FRENCH, table(TITLE, BIBLIOTHEQUE, "ultima-nexus.ui.save", "Enregistrer"));

        assertThat(problems).isEmpty();
    }

    @Test
    void shouldReportDroppedPlaceholder() {

        final List<String> problems = check(table(COUNT, COUNTING), FRENCH, table(COUNT, "des titres"));

        assertThat(problems).containsExactly(PLACEHOLDER_REPORT + COUNT);
    }

    @Test
    void shouldReportTypedPlaceholder() {

        final List<String> problems = check(table(COUNT, "{0,number} tracks"), FRENCH, table(COUNT, COUNTING));

        assertThat(problems).anyMatch(problem -> problem.startsWith("en: '" + COUNT + "' has a '{'"));
    }

    @Test
    void shouldReportLoneApostropheBesidePlaceholder() {

        final List<String> problems = check(table(COUNT, COUNTING), FRENCH, table(COUNT, "l'ajout de {0}"));

        assertThat(problems).containsExactly("fr: '"
            + COUNT
            + "' has a lone apostrophe in a message with a"
            + " placeholder; MessageFormat reads it as quoted text, so write it twice");
    }

    @Test
    void shouldAllowApostropheWithoutPlaceholders() {

        assertThat(check(table(TITLE, LIBRARY), FRENCH, table(TITLE, "L'atelier"))).isEmpty();
    }

    @Test
    void shouldAllowDoubledApostropheBesidePlaceholder() {

        assertThat(check(table(COUNT, COUNTING), FRENCH, table(COUNT, "l''ajout de {0}"))).isEmpty();
    }

    @Test
    void shouldReportLanguageThatDroppedOtherFormOfPluralFamily() {

        final Map<String, String> defaults = table(PLAYS_ONE, ONE_PLAY, PLAYS_OTHER, MANY_PLAYS);

        assertThat(check(defaults, FRENCH, table(PLAYS_ONE, UNE_LECTURE)))
            .contains("fr: plural '" + PLAYS + "' lacks the form(s) [other]");
    }

    // An application names a repeat mode "sample.player.repeat.one" next to "repeat.all": without an "other" form
    // it is an ordinary key, not a plural form.
    @Test
    void shouldTreatKeyEndingInCategoryWithoutOtherFormAsOrdinaryKey() {

        final Map<String, String> defaults = table(REPEAT_ONE, "Repeat track", REPEAT_ALL, "All");
        final Map<String, String> complete = table(REPEAT_ONE, "Répéter le titre", REPEAT_ALL, TOUT);

        assertThat(check(defaults, FRENCH, complete)).isEmpty();
        assertThat(check(defaults, FRENCH, table(REPEAT_ALL, TOUT)))
            .containsExactly("fr: missing 1 key(s): " + REPEAT_ONE);
    }

    @Test
    void shouldRequireFormsLanguageRulesAskFor() {

        final Map<String, String> defaults = table(PLAYS_ONE, ONE_PLAY, PLAYS_OTHER, MANY_PLAYS);

        final List<String> problems = check(defaults, "ru", table(PLAYS_ONE, RUSSIAN_FORM, PLAYS_OTHER, RUSSIAN_FORM));

        assertThat(problems).containsExactly("ru: plural '" + PLAYS + "' lacks the form(s) [few, many]");
    }

    @Test
    void shouldAcceptEveryFormRussianNeeds() {

        final Map<String, String> defaults = table(PLAYS_ONE, ONE_PLAY, PLAYS_OTHER, MANY_PLAYS);
        final String form = RUSSIAN_FORM;

        assertThat(check(defaults, "ru", table(PLAYS_ONE, form, PLAYS_FEW, form, PLAYS_MANY, form, PLAYS_OTHER, form)))
            .isEmpty();
    }

    @Test
    void shouldLetFormOmitPlaceholderButNotOtherForm() {

        final Map<String, String> defaults = table(PLAYS_ONE, "one play", PLAYS_OTHER, MANY_PLAYS);

        assertThat(check(defaults, FRENCH, table(PLAYS_ONE, UNE_LECTURE, PLAYS_OTHER, "{0} lectures"))).isEmpty();
        assertThat(check(defaults, FRENCH, table(PLAYS_ONE, UNE_LECTURE, PLAYS_OTHER, "des lectures")))
            .containsExactly(PLACEHOLDER_REPORT + PLAYS_OTHER);
    }

    @Test
    void shouldNotNeedMoreThanTheOtherFormInJapanese() {

        final Map<String, String> defaults = table(PLAYS_ONE, ONE_PLAY, PLAYS_OTHER, MANY_PLAYS);

        assertThat(check(defaults, "ja", table(PLAYS_OTHER, "{0}回再生"))).isEmpty();
    }

    @Test
    void shouldSayWhenPluralRulesAreUnknown() {

        final Map<String, String> defaults = table(PLAYS_ONE, ONE_PLAY, PLAYS_OTHER, MANY_PLAYS);

        assertThat(check(defaults, "xx", table(PLAYS_OTHER, "{0}")))
            .anyMatch(problem -> problem.startsWith("xx: the plural rules of this language are not known"));
    }
}

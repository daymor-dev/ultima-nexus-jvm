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
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the Kotlin the translation generator writes.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class KmpTranslationEmitterTest {

    /** The default language. */
    private static final String ENGLISH = "en";

    /** The package the tests generate into. */
    private static final String PACKAGE = "com.example.i18n";

    /** The object the tests generate. */
    private static final String OBJECT = "Translations";

    /** The generated file of the library group. */
    private static final String LIBRARY_FILE = "LibraryWord.kt";

    /** A key of the player group. */
    private static final String PLAY_KEY = "app.player.play";

    /** Its text. */
    private static final String PLAY = "Play";

    /** The generated file of the player group. */
    private static final String PLAYER_FILE = "PlayerWord.kt";

    /** The generated tables file. */
    private static final String TABLES_FILE = "Translations.kt";

    /** The English library title. */
    private static final String LIBRARY = "Library";

    /** The key of the no-results word. */
    private static final String NO_RESULTS_KEY = "app.library.noResults";

    /** The key that would clash with it. */
    private static final String CLASHING_KEY = "app.library.no.results";

    /** A framework key. */
    private static final String FRAMEWORK_KEY = "ultima-nexus.ui.save";

    /** The number of keys that needs several functions. */
    private static final int MANY_KEYS = 400;

    /** A key of the library group. */
    private static final String TITLE_KEY = "app.library.title";

    private static Map<String, String> table(final String... pairs) {

        final Map<String, String> table = new HashMap<>();

        for (int index = 0; index < pairs.length; index += 2) {

            table.put(pairs[index], pairs[index + 1]);
        }

        return table;
    }

    private static Map<String, String> emit(
        final Map<String, String> defaults, final Map<String, String> french, final boolean framework) {

        return new KmpTranslationEmitter(PACKAGE, OBJECT, true, framework)
            .emit(TranslationCatalogue.of(ENGLISH, defaults, Map.of("fr", french)));
    }

    @Test
    void shouldWriteOneEnumerationPerGroupWithLiteralKeys() {

        final Map<String, String> files
            = emit(table(TITLE_KEY, LIBRARY, NO_RESULTS_KEY, "Nothing matches.", PLAY_KEY, PLAY), table(), false);

        assertThat(files).containsOnlyKeys(LIBRARY_FILE, PLAYER_FILE, TABLES_FILE);
        assertThat(files.get(LIBRARY_FILE)).contains("package com.example.i18n")
            .contains("public enum class LibraryWord(")
            .contains(") : UiWord {")
            .contains("NO_RESULTS(\"Nothing matches.\", \"app.library.noResults\"),")
            .contains("TITLE(\"Library\", \"" + TITLE_KEY + "\"),");
    }

    @Test
    void shouldLeaveOwnedGroupsEnumerationToTheApplicationButKeepItsKeysInTheTables() {

        final KmpTranslationEmitter emitter = new KmpTranslationEmitter(PACKAGE, OBJECT, true, false, Set.of("player"));
        final Map<String, String> files
            = emitter.emit(TranslationCatalogue.of(ENGLISH, table(TITLE_KEY, LIBRARY, PLAY_KEY, PLAY), Map.of()));

        assertThat(files).containsOnlyKeys(LIBRARY_FILE, TABLES_FILE);
        assertThat(files.get(TABLES_FILE)).contains("\"app.player.play\" to \"Play\"");
    }

    @Test
    void shouldPutKeyWithoutGroupInGeneralEnumeration() {

        final Map<String, String> files = emit(table("app.title", "Title"), table(), false);

        assertThat(files.get("GeneralWord.kt")).contains("TITLE(\"Title\", \"app.title\")");
    }

    @Test
    void shouldTurnPluralFamilyIntoOneConstantWithOtherFormAsText() {

        final Map<String, String> files
            = emit(table("app.history.plays.one", "{0} play", "app.history.plays.other", "{0} plays"), table(), false);

        assertThat(files.get("HistoryWord.kt")).contains("PLAYS(\"{0} plays\", \"app.history.plays\")")
            .doesNotContain("PLAYS_ONE");
    }

    @Test
    void shouldKeepKeyEndingInCategoryWithoutOtherFormAsItsOwnConstant() {

        final Map<String, String> files
            = emit(table("app.player.repeat", "Repeat", "app.player.repeat.one", "Repeat track"), table(), false);

        assertThat(files.get(PLAYER_FILE)).contains("REPEAT(\"Repeat\", \"app.player.repeat\")")
            .contains("REPEAT_ONE(\"Repeat track\", \"app.player.repeat.one\")");
    }

    @Test
    void shouldGiveTheFrameworksOwnKeysNoConstantButKeepThemInTheTables() {

        final Map<String, String> files
            = emit(table(TITLE_KEY, LIBRARY, FRAMEWORK_KEY, "Save"), table(FRAMEWORK_KEY, "Enregistrer"), false);

        assertThat(files).doesNotContainKey("UiWord.kt").doesNotContainKey("UltimaNexusWord.kt");
        assertThat(files.get(TABLES_FILE)).contains("\"ultima-nexus.ui.save\" to \"Enregistrer\"");
    }

    @Test
    void shouldRefuseTwoKeysThatBecomeTheSameConstant() {

        final KmpTranslationEmitter emitter = new KmpTranslationEmitter(PACKAGE, OBJECT, true, false);
        final TranslationCatalogue catalogue
            = TranslationCatalogue.of(ENGLISH, table(NO_RESULTS_KEY, "A", CLASHING_KEY, "B"), Map.of());

        assertThatThrownBy(() -> emitter.emit(catalogue)).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining(CLASHING_KEY)
            .hasMessageContaining("LibraryWord.NO_RESULTS");
    }

    @Test
    void shouldWriteEveryLanguagesTableWithTheDefaultFirst() {

        final String source = emit(table(TITLE_KEY, LIBRARY), table(TITLE_KEY, "Bibliothèque"), false).get(TABLES_FILE);

        assertThat(source).contains("public object Translations {")
            .contains("public val default: UiLanguage = UiLanguage(\"en\", \"English\")")
            .contains("UiLanguage(\"fr\", \"Français\") to tableFr(),")
            .contains("\"" + TITLE_KEY + "\" to \"Bibliothèque\"")
            .doesNotContain("FrameworkTranslations");
        assertThat(source.indexOf("default to tableEn()")).isLessThan(source.indexOf("to tableFr()"));
    }

    @Test
    void shouldLayTheTablesOverTheFrameworksWhenAsked() {

        final String source = emit(table(TITLE_KEY, LIBRARY), table(), true).get(TABLES_FILE);

        assertThat(source).contains("import dev.daymor.ultimanexus.kmp.frontend.FrameworkTranslations")
            .contains(").over(FrameworkTranslations.catalogue)");
    }

    @Test
    void shouldEscapeWhatKotlinReadsSpecially() {

        final String source = emit(table(TITLE_KEY, "Cost: $5 \"net\" \\ end\nnext"), table(), false).get(TABLES_FILE);

        assertThat(source).contains("\"Cost: \\$5 \\\"net\\\" \\\\ end\\nnext\"");
    }

    @Test
    void shouldSplitLargeTableSoNoFunctionOutgrowsJvmLimit() {

        final Map<String, String> big = new HashMap<>();

        for (int index = 0; index < MANY_KEYS; index++) {

            big.put("app.big.key" + index, "v" + index);
        }
        final String source = emit(big, table(), false).get(TABLES_FILE);

        assertThat(source).contains("private fun tableEn0()")
            .contains("private fun tableEn2()")
            .doesNotContain("private fun tableEn3()");
    }

    @Test
    void shouldNameConstantThatWouldStartWithDigitSafely() {

        final String source = emit(table("app.library.3d", "3D"), table(), false).get(LIBRARY_FILE);

        assertThat(source).contains("_3D(\"3D\", \"app.library.3d\")");
    }

    @Test
    void shouldWriteControlCharactersAsUnicodeEscapes() {

        final String source = emit(table(TITLE_KEY, "a\u0001b\u001fc"), table(), false).get(TABLES_FILE);

        assertThat(source).contains("\"a\\u0001b\\u001fc\"");
    }
}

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

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.kmp.KmpOutput;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for one run of the translation generator over a build's compiler arguments.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class TranslationBuildTest {

    /** The Kotlin package the tests generate into. */
    private static final String PACKAGE = "com.example.i18n";

    /** The directory of that package under the output root. */
    private static final String PACKAGE_PATH = "com/example/i18n";

    /** The generated file of the library group. */
    private static final String LIBRARY_FILE = "LibraryWord.kt";

    /** The generated tables file. */
    private static final String TABLES_FILE = "Translations.kt";

    /** The key every bundle holds. */
    private static final String TITLE_KEY = "app.library.title";

    /** The key only the default bundle holds in the incomplete case. */
    private static final String SORT_KEY = "app.library.sort";

    /** The default bundle's name. */
    private static final String DEFAULT_BUNDLE = "messages.properties";

    /** The French bundle's name. */
    private static final String FRENCH_BUNDLE = "messages_fr.properties";

    /** The English title line. */
    private static final String ENGLISH_TITLE = TITLE_KEY + "=Library\n";

    /** The French title line. */
    private static final String FRENCH_TITLE = TITLE_KEY + "=Bibliothèque\n";

    /** The English sort line. */
    private static final String ENGLISH_SORT = SORT_KEY + "=Sort\n";

    /** What the incomplete French bundle is reported as. */
    private static final String MISSING_SORT = "Translation: fr: missing 1 key(s): " + SORT_KEY;

    /** The compiler argument for the check mode. */
    private static final String CHECK = TranslationBuild.CHECK_OPTION;

    /** The bundles directory. */
    @TempDir
    private Path bundles;

    /** The generated sources root. */
    @TempDir
    private Path root;

    /** What the run reported as errors. */
    private final List<String> errors = new ArrayList<>();

    /** What the run reported as warnings. */
    private final List<String> warnings = new ArrayList<>();

    @BeforeEach
    void clear() {

        errors.clear();
        warnings.clear();
    }

    private Map<String, String> options(final String... extra) {

        final Map<String, String> options = new HashMap<>();

        options.put(TranslationBuild.DIRECTORY_OPTION, bundles.toString());
        options.put(TranslationBuild.PACKAGE_OPTION, PACKAGE);
        options.put(KmpOutput.OPTION, root.toString());

        for (int index = 0; index < extra.length; index += 2) {

            options.put(extra[index], extra[index + 1]);
        }

        return options;
    }

    private void run(final Map<String, String> options) {

        TranslationBuild.run(options, KmpOutput.forOptions(options), errors::add, warnings::add);
    }

    private void bundle(final String name, final String content) throws IOException {

        Files.writeString(bundles.resolve(name), content, StandardCharsets.UTF_8);
    }

    @Test
    void shouldDoNothingWhenTheBuildDidNotNameBundles() {

        run(Map.of(KmpOutput.OPTION, root.toString()));

        assertThat(errors).isEmpty();
        assertThat(warnings).isEmpty();
        assertThat(root.resolve(PACKAGE_PATH)).doesNotExist();
    }

    @Test
    void shouldWriteTablesAndWordsOfCompleteCatalogue() throws IOException {

        bundle(DEFAULT_BUNDLE, ENGLISH_TITLE);
        bundle(FRENCH_BUNDLE, FRENCH_TITLE);

        run(options());

        assertThat(errors).isEmpty();
        assertThat(root.resolve(PACKAGE_PATH).resolve(TABLES_FILE)).exists();
        assertThat(root.resolve(PACKAGE_PATH).resolve(LIBRARY_FILE)).content().contains("TITLE(\"Library\"");
    }

    @Test
    void shouldFailNamingLanguageAndKeyAndWriteNothingWhenKeyIsMissing() throws IOException {

        bundle(DEFAULT_BUNDLE, ENGLISH_TITLE + ENGLISH_SORT);
        bundle(FRENCH_BUNDLE, FRENCH_TITLE);

        run(options());

        assertThat(errors).containsExactly(MISSING_SORT);
        assertThat(root.resolve(PACKAGE_PATH)).doesNotExist();
    }

    @Test
    void shouldOnlyWarnAndStillWriteWhenCheckIsWarn() throws IOException {

        bundle(DEFAULT_BUNDLE, ENGLISH_TITLE + ENGLISH_SORT);
        bundle(FRENCH_BUNDLE, FRENCH_TITLE);

        run(options(CHECK, "warn"));

        assertThat(errors).isEmpty();
        assertThat(warnings).containsExactly(MISSING_SORT);
        assertThat(root.resolve(PACKAGE_PATH).resolve(TABLES_FILE)).exists();
    }

    @Test
    void shouldNotWriteTheEnumerationOfAnOwnedGroup() throws IOException {

        bundle(DEFAULT_BUNDLE, ENGLISH_TITLE + "app.auth.signIn=Sign in\n");

        run(options(TranslationBuild.OWNED_OPTION, " Auth , other"));

        assertThat(errors).isEmpty();
        assertThat(root.resolve(PACKAGE_PATH).resolve(LIBRARY_FILE)).exists();
        assertThat(root.resolve(PACKAGE_PATH).resolve("AuthWord.kt")).doesNotExist();
        assertThat(root.resolve(PACKAGE_PATH).resolve(TABLES_FILE)).content().contains("app.auth.signIn");
    }

    @Test
    void shouldAskForTheOutputAndPackageTheBuildForgot() {

        run(Map.of(TranslationBuild.DIRECTORY_OPTION, bundles.toString()));

        assertThat(errors).hasSize(1);
        assertThat(errors.get(0)).contains(KmpOutput.OPTION).contains(TranslationBuild.PACKAGE_OPTION);
    }

    @Test
    void shouldReportMissingDefaultBundleInsteadOfThrowing() throws IOException {

        bundle(FRENCH_BUNDLE, FRENCH_TITLE);

        run(options());

        assertThat(errors).hasSize(1);
        assertThat(errors.get(0)).contains("Translations could not be generated").contains(DEFAULT_BUNDLE);
    }

    @Test
    void shouldDeleteStaleGeneratedWordFileButKeepHandWrittenOne() throws IOException {

        final Path directory = Files.createDirectories(root.resolve(PACKAGE_PATH));
        final Path stale = directory.resolve("RemovedWord.kt");
        final Path mine = directory.resolve("HandWrittenWord.kt");

        Files.writeString(stale, "// Generated by the Ultima Nexus translation generator; do not edit.\n");
        Files.writeString(mine, "package com.example.i18n\n");
        bundle(DEFAULT_BUNDLE, ENGLISH_TITLE);

        run(options());

        assertThat(stale).doesNotExist();
        assertThat(mine).exists();
    }
}

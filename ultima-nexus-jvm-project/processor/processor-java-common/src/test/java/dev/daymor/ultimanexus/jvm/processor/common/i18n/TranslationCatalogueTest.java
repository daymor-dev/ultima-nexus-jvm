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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for reading message bundles into a catalogue.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class TranslationCatalogueTest {

    /** The default bundle's file name. */
    private static final String DEFAULT_FILE = "messages.properties";

    /** The French bundle's file name. */
    private static final String FRENCH_FILE = "messages_fr.properties";

    /** The default language. */
    private static final String ENGLISH = "en";

    /** The French language. */
    private static final String FRENCH = "fr";

    /** The bundles' base name. */
    private static final String BASENAME = "messages";

    /** The English title line. */
    private static final String ENGLISH_TITLE = "=Library\n";

    /** The French title. */
    private static final String BIBLIOTHEQUE = "Bibliothèque";

    /** A key the bundles share. */
    private static final String TITLE_KEY = "app.library.title";

    private static void write(final Path directory, final String file, final String content) throws IOException {

        Files.writeString(directory.resolve(file), content, StandardCharsets.UTF_8);
    }

    @Test
    void shouldReadTheDefaultAndEachLanguageFile(@TempDir final Path directory) throws IOException {

        write(directory, DEFAULT_FILE, TITLE_KEY + ENGLISH_TITLE);
        write(directory, FRENCH_FILE, TITLE_KEY + "=" + BIBLIOTHEQUE + "\n");
        write(directory, "messages_zh_Hans.properties", TITLE_KEY + "=资料库\n");
        write(directory, "other.properties", "ignored=yes\n");

        final TranslationCatalogue catalogue = TranslationCatalogue.read(directory, BASENAME, ENGLISH);

        assertThat(catalogue.defaultTag()).isEqualTo(ENGLISH);
        assertThat(catalogue.languages()).containsExactly(FRENCH, "zh-Hans");
        assertThat(catalogue.message(ENGLISH, TITLE_KEY)).isEqualTo("Library");
        assertThat(catalogue.message(FRENCH, TITLE_KEY)).isEqualTo(BIBLIOTHEQUE);
        assertThat(catalogue.keys(ENGLISH)).containsExactly(TITLE_KEY);
    }

    @Test
    void shouldReadUtf8WithoutEscapes(@TempDir final Path directory) throws IOException {

        write(directory, DEFAULT_FILE, TITLE_KEY + ENGLISH_TITLE);
        write(directory, "messages_ja.properties", TITLE_KEY + "=ライブラリ\n");

        final TranslationCatalogue catalogue = TranslationCatalogue.read(directory, BASENAME, ENGLISH);

        assertThat(catalogue.message("ja", TITLE_KEY)).isEqualTo("ライブラリ");
    }

    @Test
    void shouldMergeDefaultNamedFileOverDefaultBundle(@TempDir final Path directory) throws IOException {

        write(directory, DEFAULT_FILE, TITLE_KEY + ENGLISH_TITLE + "other=Kept\n");
        write(directory, "messages_en.properties", TITLE_KEY + "=Your library\n");

        final TranslationCatalogue catalogue = TranslationCatalogue.read(directory, BASENAME, ENGLISH);

        assertThat(catalogue.languages()).isEmpty();
        assertThat(catalogue.message(ENGLISH, TITLE_KEY)).isEqualTo("Your library");
        assertThat(catalogue.message(ENGLISH, "other")).isEqualTo("Kept");
    }

    @Test
    void shouldFailWhenTheDefaultBundleIsMissing(@TempDir final Path directory) throws IOException {

        write(directory, FRENCH_FILE, TITLE_KEY + "=" + BIBLIOTHEQUE + "\n");

        assertThatThrownBy(() -> TranslationCatalogue.read(directory, BASENAME, ENGLISH))
            .isInstanceOf(IOException.class)
            .hasMessageContaining(DEFAULT_FILE);
    }

    @Test
    void shouldAnswerNothingForUnknownLanguage(@TempDir final Path directory) throws IOException {

        write(directory, DEFAULT_FILE, TITLE_KEY + ENGLISH_TITLE);

        final TranslationCatalogue catalogue = TranslationCatalogue.read(directory, BASENAME, ENGLISH);

        assertThat(catalogue.keys("de")).isEmpty();
        assertThat(catalogue.message("de", TITLE_KEY)).isNull();
    }
}

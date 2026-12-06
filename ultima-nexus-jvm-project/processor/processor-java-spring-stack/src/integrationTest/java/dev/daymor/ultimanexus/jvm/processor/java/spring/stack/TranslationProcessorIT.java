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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.tools.Diagnostic;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.i18n.TranslationBuild;
import dev.daymor.ultimanexus.jvm.processor.common.kmp.KmpOutput;
import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;
import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationResult;
import dev.daymor.ultimanexus.jvm.processor.common.testing.ProcessorCompilation;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for the {@link TranslationProcessor}: a real compilation reads an application's message bundles and
 * writes the multiplatform Kotlin, or fails naming what a language lacks.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class TranslationProcessorIT {

    /** Runs only the translation processor, processing without compiling. */
    private static final ProcessorCompilation TRANSLATIONS = ProcessorCompilation.of(TranslationProcessor.class);

    /** A class to compile, since a compilation needs at least one source. */
    private static final String SOURCE = "package test.model;\n\npublic final class Anything {\n}\n";

    /** The relative path of that class. */
    private static final String SOURCE_PATH = "test/model/Anything.java";

    /** The package the Kotlin is generated into. */
    private static final String KOTLIN_PACKAGE = "com.example.client.i18n";

    /** The directory holding the bundles under the test directory. */
    private static final String BUNDLES = "bundles";

    /** The directory the Kotlin is written under the test directory. */
    private static final String KOTLIN = "kotlin";

    /** The default bundle's name. */
    private static final String DEFAULT_BUNDLE = "messages.properties";

    /** The directory of that package. */
    private static final String KOTLIN_DIRECTORY = "com/example/client/i18n/";

    private static void bundle(final Path directory, final String name, final String content) throws IOException {

        Files.writeString(directory.resolve(name), content, StandardCharsets.UTF_8);
    }

    private static CompilationResult compile(final Path tempDir, final Path bundles, final Path kotlin)
        throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path source = paths.writeSource(SOURCE_PATH, SOURCE);

        return TRANSLATIONS.withOption(TranslationBuild.DIRECTORY_OPTION, bundles.toString())
            .withOption(TranslationBuild.PACKAGE_OPTION, KOTLIN_PACKAGE)
            .withOption(KmpOutput.OPTION, kotlin.toString())
            .compile(paths, source);
    }

    @Test
    void shouldWriteTheKotlinWordsAndTablesIntoTheMultiplatformOutput(@TempDir final Path tempDir) throws IOException {

        final Path bundles = Files.createDirectories(tempDir.resolve(BUNDLES));
        final Path kotlin = tempDir.resolve(KOTLIN);

        bundle(bundles, DEFAULT_BUNDLE, "sample.library.title=Library\nsample.history.plays.one={0} play\n"
            + "sample.history.plays.other={0} plays\n");
        bundle(bundles, "messages_fr.properties",
            "sample.library.title=Bibliothèque\nsample.history.plays.one={0} lecture\n"
                + "sample.history.plays.other={0} lectures\n");

        final CompilationResult result = compile(tempDir, bundles, kotlin);

        assertThat(result.errors()).isEmpty();
        assertThat(kotlin.resolve(KOTLIN_DIRECTORY + "LibraryWord.kt")).content().contains("TITLE(\"Library\"");
        assertThat(kotlin.resolve(KOTLIN_DIRECTORY + "HistoryWord.kt")).content()
            .contains("PLAYS(\"{0} plays\", \"sample.history.plays\")");
        assertThat(kotlin.resolve(KOTLIN_DIRECTORY + "Translations.kt")).content()
            .contains("\"sample.library.title\" to \"Bibliothèque\"");
    }

    @Test
    void shouldFailTheCompilationNamingTheMissingKeys(@TempDir final Path tempDir) throws IOException {

        final Path bundles = Files.createDirectories(tempDir.resolve(BUNDLES));
        final Path kotlin = tempDir.resolve(KOTLIN);

        bundle(bundles, DEFAULT_BUNDLE, "sample.library.title=Library\nsample.library.sort=Sort\n");
        bundle(bundles, "messages_ja.properties", "sample.library.title=ライブラリ\n");

        final CompilationResult result = compile(tempDir, bundles, kotlin);

        assertThat(result.succeeded()).isFalse();
        assertThat(result.errors()).containsExactly("Translation: ja: missing 1 key(s): sample.library.sort");
        assertThat(kotlin.resolve(KOTLIN_DIRECTORY)).doesNotExist();
    }

    @Test
    void shouldLeaveCompilationAloneWhenNoBundlesAreNamed(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path source = paths.writeSource(SOURCE_PATH, SOURCE);

        final CompilationResult result = TRANSLATIONS.compile(paths, source);

        assertThat(result.succeeded()).isTrue();
        assertThat(result.messages(Diagnostic.Kind.WARNING)).isEmpty();
    }
}

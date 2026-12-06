/*
 * Copyright (C) 2026 daymor.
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
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.kmp.KmpOutput;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * One theme per application, wherever its frontend entities live.
 *
 * <p>
 * The case that matters is two entities in two packages: before the collector
 * existed that produced two themes, and a composition root importing whichever
 * it saw first.
 * </p>
 */
class ComposeThemeEmitterTest {

    /** The theme's file name, as the generator scaffolds it. */
    private static final String THEME_FILE = ComposeThemeGenerator.THEME_NAME + ".kt";

    /** The subpackage every Compose artefact is emitted under. */
    private static final String COMPOSE = "frontend/compose";

    /** The package two of the entities share. */
    private static final String SHOP = "com.example.shop";

    /** One entity's package below the shared one. */
    private static final String TRACK = SHOP + ".track";

    /** Another entity's package below the shared one. */
    private static final String LIBRARY = SHOP + ".library";

    /** The shared package as a path under the output root. */
    private static final String SHOP_PATH = "com/example/shop";

    /** A package sharing no root with the others. */
    private static final String ALPHA = "com.alpha";

    /** An entity in the track package. */
    private static final String TRACK_ENTITY = TRACK + ".Track";

    /** An entity in the library package. */
    private static final String LIBRARY_ENTITY = LIBRARY + ".Shelf";

    /** An entity in the shared package. */
    private static final String SHOP_ENTITY = SHOP + ".Product";

    /** A theme scaffolded before the in-app appearance choice existed: it follows the system. */
    private static final String SYSTEM_ONLY_THEME
        = "fun AppTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit)";

    /** A theme that reads the in-app appearance choice. */
    private static final String APPEARANCE_THEME
        = "fun AppTheme(darkTheme: Boolean = isDarkAppearance(), content: @Composable () -> Unit)";

    /** What an application wrote into its theme after the scaffold. */
    private static final String RESTYLED = "// restyled by the application";

    @Test
    void shouldSharePackageWhenEntitiesSitInOne() {

        assertThat(ComposeThemeEmitter.commonPackage(List.of(SHOP, SHOP))).isEqualTo(SHOP);
    }

    @Test
    void shouldFallToTheCommonRootWhenEntitiesSpanPackages() {

        assertThat(ComposeThemeEmitter.commonPackage(List.of(TRACK, LIBRARY))).isEqualTo(SHOP);
    }

    @Test
    void shouldCompareWholeSegmentsNotCharacters() {

        assertThat(ComposeThemeEmitter.commonPackage(List.of(SHOP, SHOP + "ping"))).isEqualTo("com.example");
    }

    @Test
    void shouldStillAnswerOnePackageWhenNothingIsShared() {

        assertThat(ComposeThemeEmitter.commonPackage(List.of("org.zeta", ALPHA))).isEqualTo(ALPHA);
    }

    @Test
    void shouldWriteTheThemeOnceAtTheSharedPackage(@TempDir final Path root) throws IOException {

        final FakeSourceEnvironment environment
            = FakeSourceEnvironment.builder().withOption(KmpOutput.OPTION, root.toString()).build();
        final ComposeThemeEmitter emitter = new ComposeThemeEmitter();
        emitter.note(TRACK, TRACK_ENTITY);
        emitter.note(LIBRARY, LIBRARY_ENTITY);

        emitter.writeIfNotEmpty(environment);

        assertThat(root.resolve(SHOP_PATH).resolve(COMPOSE).resolve(THEME_FILE)).exists();
        assertThat(root.resolve(SHOP_PATH + "/track").resolve(COMPOSE).resolve(THEME_FILE)).doesNotExist();
        assertThat(root.resolve(SHOP_PATH + "/library").resolve(COMPOSE).resolve(THEME_FILE)).doesNotExist();

        try (Stream<Path> files = Files.walk(root)) {

            assertThat(files.filter(Files::isRegularFile)).as("exactly one theme for the application").hasSize(1);
        }
    }

    @Test
    void shouldLeaveAnEditedThemeAloneWhenWrittenAgain(@TempDir final Path root) throws IOException {

        final FakeSourceEnvironment environment
            = FakeSourceEnvironment.builder().withOption(KmpOutput.OPTION, root.toString()).build();
        final Path directory = Files.createDirectories(root.resolve(SHOP_PATH).resolve(COMPOSE));
        final Path theme = directory.resolve(THEME_FILE);
        Files.writeString(theme, RESTYLED);
        final ComposeThemeEmitter emitter = new ComposeThemeEmitter();
        emitter.note(SHOP, SHOP_ENTITY);

        emitter.writeIfNotEmpty(environment);

        assertThat(Files.readString(theme)).isEqualTo(RESTYLED);
    }

    @Test
    void shouldNoteKeptThemeThatIgnoresTheAppearanceChoice(@TempDir final Path root) throws IOException {

        final FakeSourceEnvironment environment = environmentWithTheme(root, SYSTEM_ONLY_THEME);
        final ComposeThemeEmitter emitter = new ComposeThemeEmitter();
        emitter.note(SHOP, SHOP_ENTITY);

        emitter.writeIfNotEmpty(environment);

        assertThat(environment.recorded().notes()).singleElement()
            .asString()
            .contains(THEME_FILE, "isDarkAppearance()", "delete the file");
        assertThat(Files.readString(root.resolve(SHOP_PATH).resolve(COMPOSE).resolve(THEME_FILE)))
            .as("the application's theme is still never overwritten")
            .isEqualTo(SYSTEM_ONLY_THEME);
    }

    @Test
    void shouldStayQuietWhenTheKeptThemeReadsTheAppearanceChoice(@TempDir final Path root) throws IOException {

        final FakeSourceEnvironment environment = environmentWithTheme(root, APPEARANCE_THEME);
        final ComposeThemeEmitter emitter = new ComposeThemeEmitter();
        emitter.note(SHOP, SHOP_ENTITY);

        emitter.writeIfNotEmpty(environment);

        assertThat(environment.recorded().notes()).isEmpty();
    }

    @Test
    void shouldWriteNothingWhenNoEntityRendersComposeScreens(@TempDir final Path root) throws IOException {

        final FakeSourceEnvironment environment
            = FakeSourceEnvironment.builder().withOption(KmpOutput.OPTION, root.toString()).build();
        final ComposeThemeEmitter emitter = new ComposeThemeEmitter();

        emitter.writeIfNotEmpty(environment);

        assertThat(emitter.isEmpty()).isTrue();

        try (Stream<Path> files = Files.walk(root)) {

            assertThat(files.filter(Files::isRegularFile)).isEmpty();
        }
    }

    /**
     * An environment whose output already holds a theme, and which knows the entity a note is reported against.
     *
     * @param  root        the output root.
     * @param  keptTheme   the theme already on disk.
     * @return             the environment.
     * @throws IOException when the theme cannot be written.
     */
    private static FakeSourceEnvironment environmentWithTheme(final Path root, final String keptTheme)
        throws IOException {

        final Path directory = Files.createDirectories(root.resolve(SHOP_PATH).resolve(COMPOSE));
        Files.writeString(directory.resolve(THEME_FILE), keptTheme);

        return FakeSourceEnvironment.builder()
            .withOption(KmpOutput.OPTION, root.toString())
            .withType(FakeSourceType.of(SHOP_ENTITY, SourceShape.RECORD, List.of(), List.of()))
            .build();
    }
}

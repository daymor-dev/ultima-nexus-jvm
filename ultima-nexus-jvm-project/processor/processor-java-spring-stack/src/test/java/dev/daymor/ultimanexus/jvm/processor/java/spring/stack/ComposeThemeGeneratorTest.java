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

import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the theme scaffolded for the multiplatform frontend.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ComposeThemeGeneratorTest {

    /** The application's base package. */
    private static final String PACKAGE_NAME = "com.example.company";

    /** The generated multiplatform frontend subpackage. */
    private static final String COMPOSE_PACKAGE = ".frontend.compose";

    /** The default corner radius as the Kotlin shape literal it must render to. */
    private static final String DEFAULT_SHAPE = "RoundedCornerShape(8.dp)";

    /** A configured brand colour. */
    private static final String BRAND = "#0057B8";

    /** The same brand colour as the Kotlin literal it must render to. */
    private static final String BRAND_LITERAL = "Color(0xFF0057B8)";

    @Test
    void shouldScaffoldTheThemeBesideTheScreensItThemes() {

        final ComposeThemeGenerator generator = new ComposeThemeGenerator(PACKAGE_NAME, Map.of());

        assertThat(generator.packageName()).isEqualTo(PACKAGE_NAME + COMPOSE_PACKAGE);
        assertThat(generator.fileName()).isEqualTo("AppTheme.kt");
    }

    // The default reads the chosen appearance rather than the system setting directly, because this
    // file is written once and never regenerated: a consumer who took it months ago has to pick up a
    // switch added later without editing it. isDarkAppearance() falls back to the system setting when
    // the choice is to follow it, so an app providing nothing behaves exactly as it did before.
    @Test
    void shouldTakeItsModeFromTheChosenAppearanceRatherThanTheSystemSettingDirectly() {

        final String source = new ComposeThemeGenerator(PACKAGE_NAME, Map.of()).generate();

        assertThat(source).as("a theme that reads the system setting directly cannot be overridden")
            .contains("darkTheme: Boolean = isDarkAppearance()")
            .contains("import dev.daymor.ultimanexus.kmp.frontend.isDarkAppearance")
            .contains("if (darkTheme) DarkColors else LightColors")
            .doesNotContain("isSystemInDarkTheme");
    }

    @Test
    void shouldRenderTheConfiguredBrandColourAsAnOpaqueLiteral() {

        final String source
            = new ComposeThemeGenerator(PACKAGE_NAME, Map.of(ComposeThemeGenerator.COLOR_PRIMARY, BRAND)).generate();

        assertThat(source).contains("primary = " + BRAND_LITERAL);
    }

    @Test
    void shouldExpandTheShorthandHexSoBothCssFormsBehaveTheSame() {

        final String source
            = new ComposeThemeGenerator(PACKAGE_NAME, Map.of(ComposeThemeGenerator.COLOR_PRIMARY, "#0AF")).generate();

        assertThat(source).contains("primary = Color(0xFF00AAFF)");
    }

    @Test
    void shouldFallBackToTheDefaultColourWhenTheTokenIsMalformed() {

        final String source
            = new ComposeThemeGenerator(PACKAGE_NAME, Map.of(ComposeThemeGenerator.COLOR_PRIMARY, "not-a-colour"))
                .generate();

        assertThat(source).as("a typo in one brand setting must not stop the application compiling")
            .contains("primary = Color(0xFF3B5BDB)");
    }

    @Test
    void shouldResolveTheRemRadiusAgainstTheSameRootTheWebRenderersUse() {

        final String source
            = new ComposeThemeGenerator(PACKAGE_NAME, Map.of(ComposeThemeGenerator.RADIUS, "0.5rem")).generate();

        assertThat(source).as("one configured value has to look the same on web and on device").contains(DEFAULT_SHAPE);
    }

    @Test
    void shouldReadThePixelRadiusWhenTheTokenIsWrittenThatWay() {

        final String source
            = new ComposeThemeGenerator(PACKAGE_NAME, Map.of(ComposeThemeGenerator.RADIUS, "12px")).generate();

        assertThat(source).contains("RoundedCornerShape(12.dp)");
    }

    @Test
    void shouldFallBackToTheDefaultRadiusWhenTheTokenIsMalformed() {

        final String source
            = new ComposeThemeGenerator(PACKAGE_NAME, Map.of(ComposeThemeGenerator.RADIUS, "chunky")).generate();

        assertThat(source).contains(DEFAULT_SHAPE);
    }

    @Test
    void shouldTellTheReaderTheThemeIsTheirsToEdit() {

        final String source = new ComposeThemeGenerator(PACKAGE_NAME, Map.of()).generate();

        assertThat(source).as("a file that is never regenerated must say so, or a reader assumes the opposite")
            .contains("written once and never regenerated")
            .doesNotContain("Do not edit");
    }

    @Test
    void shouldKeepTheThemeFreeOfEntityAndTransportConcerns() {

        final String source = new ComposeThemeGenerator(PACKAGE_NAME, Map.of()).generate();

        assertThat(source).as("the theme is one per application, not one per entity")
            .doesNotContain("ScreenState")
            .doesNotContain("KmpClientTransport");
    }
}

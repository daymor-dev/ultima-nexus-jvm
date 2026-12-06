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

import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * Emits the multiplatform frontend's theme as a file the user owns.
 *
 * <p>
 * The in-process renderers read their theme from configuration, because they
 * render on the server where configuration is available. The generated
 * multiplatform screens run on the device, with no property source and no bean
 * container, so the same trick cannot work: their theme has to be Kotlin they
 * compile. Generating it from the framework's own token vocabulary keeps brand
 * a single vocabulary across every renderer — the token names here are the ones
 * the web frontend is configured with.
 * </p>
 *
 * <p>
 * Like the screens, the file is scaffolded once and then belongs to the user.
 * That is what makes it a theme rather than a generated constant: changing a
 * brand colour is editing this file, and no regeneration takes the change back.
 * </p>
 *
 * {@snippet :
 * ComposeThemeGenerator generator = new ComposeThemeGenerator(basePackage);
 *
 * output.writeOnce(generator.packageName(), generator.fileName(), generator.generate());
 * }
 *
 * @author Malcolm Rozé
 * @see    ComposeScreenOwnerGenerator
 * @since  0.9.0
 */
public final class ComposeThemeGenerator {

    /** The generated theme's file and composable name. */
    public static final String THEME_NAME = "AppTheme";

    /** The neutral token naming the brand's primary colour. */
    static final String COLOR_PRIMARY = "color.primary";

    /** The neutral token naming the surface colour behind content. */
    static final String COLOR_SURFACE = "color.surface";

    /** The neutral token naming the colour text is drawn in. */
    static final String COLOR_TEXT = "color.text";

    /** The neutral token naming the corner radius shapes are built from. */
    static final String RADIUS = "radius";

    /** The whole theme file: the palettes, the shapes, and the composable wrapping them. */
    private static final String TEMPLATE = """
                                           package {package}

                                           import androidx.compose.foundation.shape.RoundedCornerShape
                                           import androidx.compose.material3.MaterialTheme
                                           import androidx.compose.material3.Shapes
                                           import androidx.compose.material3.darkColorScheme
                                           import androidx.compose.material3.lightColorScheme
                                           import androidx.compose.runtime.Composable
                                           import androidx.compose.ui.graphics.Color
                                           import androidx.compose.ui.unit.dp
                                           import dev.daymor.ultimanexus.kmp.frontend.isDarkAppearance

                                           /**
                                            * The brand's colours in light mode.
                                            *
                                            * This file is yours: it is written once and never regenerated, so an edit
                                            * here is kept. Change a colour to rebrand every generated screen at once —
                                            * none of them names a colour of its own.
                                            */
                                           private val LightColors = lightColorScheme(
                                               primary = Color({primary}),
                                               surface = Color({surface}),
                                               background = Color({surface}),
                                               onSurface = Color({text}),
                                               onBackground = Color({text}),
                                           )

                                           /** The brand's colours in dark mode, derived from the same primary. */
                                           private val DarkColors = darkColorScheme(
                                               primary = Color({primary}),
                                           )

                                           /** The corner radius every generated surface is drawn with. */
                                           private val AppShapes = Shapes(
                                               small = RoundedCornerShape({radius}.dp),
                                               medium = RoundedCornerShape({radius}.dp),
                                               large = RoundedCornerShape({largeRadius}.dp),
                                           )

                                           /**
                                            * Themes the generated screens.
                                            *
                                            * Wrap the application's content in it — the screens read their colours,
                                            * shapes and typography from the surrounding `MaterialTheme`, so nothing
                                            * below needs to know the brand.
                                            *
                                            * @param darkTheme whether to use the dark palette. It defaults to the
                                            *        appearance the person chose, falling back to the system setting
                                            *        when they chose to follow it — so a switch anywhere above this
                                            *        reaches the palette without this file being edited.
                                            * @param content the themed content.
                                            */
                                           @Composable
                                           public fun {theme}(
                                               darkTheme: Boolean = isDarkAppearance(),
                                               content: @Composable () -> Unit,
                                           ) {
                                               MaterialTheme(
                                                   colorScheme = if (darkTheme) DarkColors else LightColors,
                                                   shapes = AppShapes,
                                                   content = content,
                                               )
                                           }
                                           """;

    /** Multiplier turning the base radius into the large-shape radius. */
    private static final int LARGE_RADIUS_FACTOR = 3;

    /** Radius used when the configured token cannot be read as a length. */
    private static final int FALLBACK_RADIUS = 8;

    /** Pixels per CSS rem, the unit the neutral length tokens are written in. */
    private static final int PIXELS_PER_REM = 16;

    /** Digits in a full-length hex colour. */
    private static final int FULL_HEX_LENGTH = 6;

    /** Digits in the CSS shorthand hex colour, each doubled to reach full length. */
    private static final int SHORTHAND_HEX_LENGTH = 3;

    /** The fully-opaque alpha prefix a Kotlin colour literal carries. */
    private static final String OPAQUE_PREFIX = "0xFF";

    /** Radix hexadecimal digits are read in. */
    private static final int HEX_RADIX = 16;

    /** Characters in the {@code rem} unit suffix. */
    private static final int REM_SUFFIX_LENGTH = 3;

    /** Characters in the {@code px} unit suffix. */
    private static final int PX_SUFFIX_LENGTH = 2;

    /** The package the theme is emitted into. */
    private final String basePackage;

    /** The theme's tokens, in the framework's neutral vocabulary. */
    private final Map<String, String> tokens;

    /**
     * Creates a generator for the application's theme.
     *
     * @param basePackage the application's base package.
     * @param tokens      the theme tokens, in the framework's neutral
     *                    vocabulary.
     */
    public ComposeThemeGenerator(final String basePackage, final Map<String, String> tokens) {

        this.basePackage = Objects.requireNonNull(basePackage, "basePackage");
        this.tokens = Map.copyOf(Objects.requireNonNull(tokens, "tokens"));
    }

    /**
     * Returns the package the theme is emitted into.
     *
     * @return the multiplatform frontend package.
     */
    public String packageName() {

        return basePackage + ComposeStateGenerator.COMPOSE_SUBPACKAGE;
    }

    /**
     * Returns the scaffolded file name.
     *
     * @return the Kotlin file name.
     */
    public String fileName() {

        return THEME_NAME + ".kt";
    }

    /**
     * Renders the theme.
     *
     * @return the scaffolded Kotlin source.
     */
    public String generate() {

        // Placeholders are substituted rather than formatted: a format string would have to spell
        // its line breaks as %n, which resolves to the platform separator and would make the
        // generated source differ between the machines that build it.
        final int radius = radiusOf(tokens.get(RADIUS));

        return TEMPLATE.replace("{primary}", colorOf(tokens.get(COLOR_PRIMARY), "3b5bdb"))
            .replace("{surface}", colorOf(tokens.get(COLOR_SURFACE), "ffffff"))
            .replace("{text}", colorOf(tokens.get(COLOR_TEXT), "1a1a1a"))
            .replace("{largeRadius}", Integer.toString(radius * LARGE_RADIUS_FACTOR))
            .replace("{radius}", Integer.toString(radius))
            .replace("{package}", packageName())
            .replace("{theme}", THEME_NAME);
    }

    /**
     * Renders a CSS-style hex colour as the fully opaque Kotlin literal
     * {@code Color} takes.
     *
     * <p>
     * A token the framework cannot read is replaced by the default rather than
     * failing the build: a malformed colour is a typo in a brand setting, and
     * refusing to compile the whole application over it would be a worse
     * outcome than rendering the default one.
     * </p>
     *
     * @param  token    the configured colour, possibly absent or malformed.
     * @param  fallback the colour used when the token cannot be read.
     * @return          the Kotlin colour literal.
     */
    private static String colorOf(final @Nullable String token, final String fallback) {

        String digits = "";

        if (token != null) {

            digits = token.trim();
        }

        if (digits.startsWith("#")) {

            digits = digits.substring(1);
        }

        if (digits.length() == SHORTHAND_HEX_LENGTH) {

            final StringBuilder expanded = new StringBuilder(FULL_HEX_LENGTH);

            for (int index = 0; index < SHORTHAND_HEX_LENGTH; index++) {

                expanded.append(digits.charAt(index)).append(digits.charAt(index));
            }
            digits = expanded.toString();
        }

        if (isHex(digits)) {

            return OPAQUE_PREFIX + digits.toUpperCase(Locale.ROOT);
        }

        return OPAQUE_PREFIX + fallback.toUpperCase(Locale.ROOT);
    }

    /**
     * Reads a CSS length as a pixel count, resolving {@code rem} against the
     * browsers' 16px root.
     *
     * @param  length the trimmed CSS length.
     * @return        the length in pixels.
     */
    private static float pixelsOf(final String length) {

        if (length.endsWith("rem")) {

            return Float.parseFloat(length.substring(0, length.length() - REM_SUFFIX_LENGTH)) * PIXELS_PER_REM;
        }

        if (length.endsWith("px")) {

            return Float.parseFloat(length.substring(0, length.length() - PX_SUFFIX_LENGTH));
        }

        return Float.parseFloat(length);
    }

    /**
     * Whether the value is a full-length hexadecimal colour.
     *
     * @param  value the digits to read.
     * @return       {@code true} when every digit is hexadecimal.
     */
    private static boolean isHex(final String value) {

        if (value.length() != FULL_HEX_LENGTH) {

            return false;
        }

        for (int index = 0; index < value.length(); index++) {

            if (Character.digit(value.charAt(index), HEX_RADIX) < 0) {

                return false;
            }
        }

        return true;
    }

    /**
     * Reads a neutral length token as whole density-independent pixels.
     *
     * <p>
     * The neutral tokens are written in CSS units because the web renderers
     * consume them directly. Compose has no rem, so a rem is resolved against
     * the same 16px root the browsers use, which is what keeps a single
     * configured value looking the same on both.
     * </p>
     *
     * @param  token the configured length, possibly absent or malformed.
     * @return       the radius in density-independent pixels.
     */
    private static int radiusOf(final @Nullable String token) {

        if (token == null) {

            return FALLBACK_RADIUS;
        }
        final String trimmed = token.trim();

        try {

            return Math.round(pixelsOf(trimmed));
        } catch (final NumberFormatException malformed) {

            return FALLBACK_RADIUS;
        }
    }
}

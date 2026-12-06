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

package dev.daymor.ultimanexus.kmp.frontend

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * The glyphs the generated screens draw, carried rather than depended upon.
 *
 * Compose's extended icon set is a separate artifact holding several thousand vectors; pulling it in for the handful a
 * generated screen needs would be the larger dependency surface for no gain, and the generated code would then only
 * compile in a consumer that had also added it. The paths are the standard Material geometry on the usual 24dp grid, so
 * they sit correctly beside any icon a consumer does bring from the set.
 *
 * `tint` is left unspecified: the colour comes from the `Icon` composable that draws them, so they follow the
 * consumer's theme rather than naming a colour of their own.
 *
 * ```kotlin
 * IconButton(onClick = onBack) {
 *     Icon(imageVector = UiIcons.ArrowBack, contentDescription = uiText(UiText.BACK))
 * }
 * ```
 *
 * @see UiText
 * @author Malcolm Rozé
 * @since 0.9.0
 */
public object UiIcons {

    // Declared before the icons below, and that ordering is load-bearing: an object's properties are
    // initialised in declaration order, so a size declared after them is still 0.dp when they are
    // built, producing icons that lay out and hit-test but draw nothing.

    /** The size an icon is drawn at unless a caller overrides it. */
    private val ICON_SIZE = 24.dp

    /** The coordinate space the paths below are expressed in. */
    private const val VIEWPORT = 24f

    /**
     * A leftward arrow: return to the previous screen.
     *
     * Deliberately not mirrored for a right-to-left layout. Material's own `ArrowBack` is auto-mirrored because "back"
     * follows reading direction; a consumer shipping an RTL locale should draw the mirrored variant from the icon set
     * instead of this one.
     */
    public val ArrowBack: ImageVector =
        icon("ArrowBack") {
            moveTo(20f, 11f)
            horizontalLineTo(7.8f)
            lineTo(13.4f, 5.4f)
            lineTo(12f, 4f)
            lineTo(4f, 12f)
            lineTo(12f, 20f)
            lineTo(13.4f, 18.6f)
            lineTo(7.8f, 13f)
            horizontalLineTo(20f)
            close()
        }

    /** A plus sign: create something. */
    public val Add: ImageVector =
        icon("Add") {
            moveTo(11f, 5f)
            horizontalLineTo(13f)
            verticalLineTo(11f)
            horizontalLineTo(19f)
            verticalLineTo(13f)
            horizontalLineTo(13f)
            verticalLineTo(19f)
            horizontalLineTo(11f)
            verticalLineTo(13f)
            horizontalLineTo(5f)
            verticalLineTo(11f)
            horizontalLineTo(11f)
            close()
        }

    /** A diagonal cross: remove the thing it sits on, such as a chosen filter value. */
    public val Close: ImageVector =
        icon("Close") {
            moveTo(19f, 6.41f)
            lineTo(17.59f, 5f)
            lineTo(12f, 10.59f)
            lineTo(6.41f, 5f)
            lineTo(5f, 6.41f)
            lineTo(10.59f, 12f)
            lineTo(5f, 17.59f)
            lineTo(6.41f, 19f)
            lineTo(12f, 13.41f)
            lineTo(17.59f, 19f)
            lineTo(19f, 17.59f)
            lineTo(13.41f, 12f)
            close()
        }

    /**
     * A half-filled circle: the light/dark appearance choice.
     *
     * One glyph for all three states rather than a sun, a moon and a phone. The control names the current choice in
     * words beside it, and a glyph that changed with the state would say the opposite thing to the two halves of the
     * audience who read it as "what it is now" and "what pressing it does".
     */
    public val Appearance: ImageVector =
        icon("Appearance") {
            moveTo(12f, 2f)
            curveTo(6.5f, 2f, 2f, 6.5f, 2f, 12f)
            curveTo(2f, 17.5f, 6.5f, 22f, 12f, 22f)
            curveTo(17.5f, 22f, 22f, 17.5f, 22f, 12f)
            curveTo(22f, 6.5f, 17.5f, 2f, 12f, 2f)
            close()
            moveTo(12f, 20f)
            verticalLineTo(4f)
            curveTo(16.4f, 4f, 20f, 7.6f, 20f, 12f)
            curveTo(20f, 16.4f, 16.4f, 20f, 12f, 20f)
            close()
        }

    /**
     * A globe: the language choice.
     *
     * A globe and never a flag. A flag is a country and a language is not: Spanish is spoken across twenty countries,
     * Switzerland has four national languages, and picking a flag for a language tells a large share of its speakers
     * that their variant is the secondary one.
     */
    public val Language: ImageVector =
        icon("Language") {
            moveTo(12f, 2f)
            curveTo(17.5f, 2f, 22f, 6.5f, 22f, 12f)
            curveTo(22f, 17.5f, 17.5f, 22f, 12f, 22f)
            curveTo(6.5f, 22f, 2f, 17.5f, 2f, 12f)
            curveTo(2f, 6.5f, 6.5f, 2f, 12f, 2f)
            close()
            moveTo(12f, 4f)
            curveTo(10.6f, 4f, 9.2f, 7.4f, 9f, 11f)
            horizontalLineTo(15f)
            curveTo(14.8f, 7.4f, 13.4f, 4f, 12f, 4f)
            close()
            moveTo(9f, 13f)
            curveTo(9.2f, 16.6f, 10.6f, 20f, 12f, 20f)
            curveTo(13.4f, 20f, 14.8f, 16.6f, 15f, 13f)
            close()
            moveTo(7f, 11f)
            curveTo(7.1f, 8.4f, 7.7f, 6.1f, 8.6f, 4.6f)
            curveTo(6.6f, 5.6f, 5.1f, 7.5f, 4.5f, 11f)
            close()
            moveTo(19.5f, 11f)
            curveTo(18.9f, 7.5f, 17.4f, 5.6f, 15.4f, 4.6f)
            curveTo(16.3f, 6.1f, 16.9f, 8.4f, 17f, 11f)
            close()
            moveTo(4.5f, 13f)
            curveTo(5.1f, 16.5f, 6.6f, 18.4f, 8.6f, 19.4f)
            curveTo(7.7f, 17.9f, 7.1f, 15.6f, 7f, 13f)
            close()
            moveTo(17f, 13f)
            curveTo(16.9f, 15.6f, 16.3f, 17.9f, 15.4f, 19.4f)
            curveTo(17.4f, 18.4f, 18.9f, 16.5f, 19.5f, 13f)
            close()
        }

    // The parameter is not called `path`: inside the builder's scope that name resolves to this lambda
    // rather than to Builder.path, so `path(...)` would invoke the lambda instead of adding a path and
    // produce an icon with no geometry -- which throws nothing and draws nothing.
    private fun icon(name: String, geometry: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(
                name = name,
                defaultWidth = ICON_SIZE,
                defaultHeight = ICON_SIZE,
                viewportWidth = VIEWPORT,
                viewportHeight = VIEWPORT,
            )
            .path(fill = SolidColor(Color.Black), pathBuilder = geometry)
            .build()
}

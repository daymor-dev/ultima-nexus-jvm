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

package dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform.frontend.compose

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
 * This file is yours: it is written once and never regenerated, so an edit here is kept. Change a colour to rebrand
 * every generated screen at once — none of them names a colour of its own.
 */
private val LightColors =
    lightColorScheme(
        primary = Color(0xFF3B5BDB),
        surface = Color(0xFFFFFFFF),
        background = Color(0xFFFFFFFF),
        onSurface = Color(0xFF1A1A1A),
        onBackground = Color(0xFF1A1A1A),
    )

/** The brand's colours in dark mode, derived from the same primary. */
private val DarkColors = darkColorScheme(primary = Color(0xFF3B5BDB))

/** The corner radius every generated surface is drawn with. */
private val AppShapes =
    Shapes(small = RoundedCornerShape(8.dp), medium = RoundedCornerShape(8.dp), large = RoundedCornerShape(24.dp))

/**
 * Themes the generated screens.
 *
 * Wrap the application's content in it — the screens read their colours, shapes and typography from the surrounding
 * `MaterialTheme`, so nothing below needs to know the brand.
 *
 * @param darkTheme whether to use the dark palette; defaults to the appearance the person chose, following the system
 *   when they chose to follow it.
 * @param content the themed content.
 */
@Composable
public fun AppTheme(darkTheme: Boolean = isDarkAppearance(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (darkTheme) DarkColors else LightColors, shapes = AppShapes, content = content)
}

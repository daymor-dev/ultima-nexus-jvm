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

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue

/**
 * The appearance the generated theme draws with.
 *
 * A `CompositionLocal` for the same reason [LocalUiText] is one: the appearance is READ by the theme wrapping
 * everything and CHANGED by exactly one control. It also has to reach a theme file the application OWNS — the generated
 * theme is written once and never regenerated, so a consumer who took it months ago must pick the choice up without
 * editing it. A default parameter that reads this local does that; a new parameter on the function would not.
 *
 * It defaults to [UiAppearance.SYSTEM], so an app that provides nothing follows the operating system — the behaviour
 * before a choice existed.
 *
 * ```kotlin
 * CompositionLocalProvider(LocalAppearance provides appearance) {
 *
 *     AppTheme { MyNavHost() }
 * }
 * ```
 *
 * @see AppearanceState
 * @author Malcolm Rozé
 * @since 0.9.0
 */
public val LocalAppearance: ProvidableCompositionLocal<UiAppearance> = compositionLocalOf { UiAppearance.SYSTEM }

/**
 * Whether the dark palette applies right now.
 *
 * What a generated theme calls for its `darkTheme` default. It combines the chosen appearance with the live system
 * setting, so a [UiAppearance.SYSTEM] choice keeps following the operating system and recomposes when it changes.
 *
 * ```kotlin
 * @Composable
 * public fun AppTheme(darkTheme: Boolean = isDarkAppearance(), content: @Composable () -> Unit)
 * }
 * ```
 *
 * @return `true` when the dark palette should be drawn.
 */
@Composable public fun isDarkAppearance(): Boolean = LocalAppearance.current.isDark(isSystemInDarkTheme())

/**
 * Provides an [AppearanceState]'s current value to everything below.
 *
 * The bridge between the holder, which is a `StateFlow` a control mutates, and the composition, which needs a plain
 * value it can recompose on.
 *
 * ```kotlin
 * ProvideAppearance(appearanceState) { AppTheme { MyNavHost() } }
 * }
 * ```
 *
 * @param state the holder the choice is read from.
 * @param content the content drawn with it.
 */
@Composable
public fun ProvideAppearance(state: AppearanceState, content: @Composable () -> Unit) {
    val appearance by state.appearance.collectAsState()

    CompositionLocalProvider(LocalAppearance provides appearance, content = content)
}

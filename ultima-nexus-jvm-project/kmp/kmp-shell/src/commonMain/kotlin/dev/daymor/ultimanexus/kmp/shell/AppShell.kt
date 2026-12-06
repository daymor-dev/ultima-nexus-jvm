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

package dev.daymor.ultimanexus.kmp.shell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import dev.daymor.ultimanexus.kmp.frontend.AppearanceMenu
import dev.daymor.ultimanexus.kmp.frontend.LanguageMenu
import dev.daymor.ultimanexus.kmp.frontend.SkipToContentLink
import dev.daymor.ultimanexus.kmp.frontend.UiAppearance
import dev.daymor.ultimanexus.kmp.frontend.UiLanguage
import dev.daymor.ultimanexus.kmp.frontend.ViewerRoles
import dev.daymor.ultimanexus.kmp.frontend.pointerCursor
import dev.daymor.ultimanexus.kmp.frontend.skipTarget

/**
 * The frame around the screens: a top bar, a navigation host and a bottom bar of tabs.
 *
 * Every piece is a slot with a default, so an application keeps the whole thing, replaces a bar, or does not call this
 * at all and uses [switchTo] and [visibleTo] in a scaffold of its own. The language and appearance menus are in the
 * default top bar, which is also what a sign-in screen can reuse, so a language can be changed before there is an
 * account. The content gets the insets the scaffold computes, which is what keeps the last row of a list clear of the
 * bars on an edge-to-edge window.
 *
 * Keyboard and screen-reader users are not made to cross the bars on every screen (WCAG 2.2 SC 2.4.1, Bypass Blocks): a
 * "Skip to content" link is the first stop of the Tab order, stays out of sight until it has focus, and moves focus to
 * the first control of the screen's content. It is drawn whenever the bars are, and whichever top bar is used. The
 * default top bar marks its title as a heading. Compose exposes no landmark role (navigation, main) in its semantics on
 * any target, so the skip link and the heading are what the shell can state; the host's content is a focus group, so
 * Tab stays inside it before leaving. The link is revealed only while it has focus and the keyboard is in use (the
 * input mode is keyboard), so a touch user never sees it; it is always the first Tab stop, on every target.
 *
 * In a window lower than 480dp (a phone in landscape, Material 3 compact height) the bars would leave a few lines of
 * content: the default top bar then slides away as the content scrolls down and returns when it scrolls up, and
 * [ShellTabBar] draws a short bar of icons (named for a screen reader) instead of the 80dp bar with labels. Taller
 * windows are unchanged.
 *
 * ```kotlin
 * AppShell(
 *     navController = navController,
 *     startDestination = TicketRoutes.List,
 *     title = "Tickets",
 *     tabs = tabs,
 *     viewer = viewer,
 *     language = language, offeredLanguages = offered, onChooseLanguage = languages::choose,
 *     appearance = appearance, onChooseAppearance = appearanceState::choose,
 * ) {
 *     TicketGraph(navController, state, viewer)
 * }
 * ```
 *
 * @param navController the controller of the host.
 * @param startDestination where the host starts.
 * @param title the text in the top bar.
 * @param tabs the top-level places; the bottom bar is left out when fewer than two are visible to [viewer].
 * @param viewer who is using the app; it filters [tabs].
 * @param language the language in use, or `null` when none is offered.
 * @param offeredLanguages the languages to choose between; the language menu is left out when there are fewer than two.
 * @param onChooseLanguage invoked with the language picked.
 * @param appearance the light/dark choice in use.
 * @param onChooseAppearance invoked with the appearance picked.
 * @param snackbars where transient messages are shown.
 * @param barsVisible whether the bars are drawn for a destination; return `false` for a route that owns the window.
 * @param logo drawn before the title.
 * @param actions drawn in the top bar after the menus.
 * @param topBar replaces the whole top bar.
 * @param bottomBar replaces the whole bottom bar; it is given the tabs visible to [viewer].
 * @param graph the destinations of the host.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
public fun AppShell(
    navController: NavHostController,
    startDestination: Any,
    title: String,
    tabs: List<ShellTab>,
    viewer: ViewerRoles,
    language: UiLanguage?,
    offeredLanguages: List<UiLanguage>,
    onChooseLanguage: (UiLanguage) -> Unit,
    appearance: UiAppearance,
    onChooseAppearance: (UiAppearance) -> Unit,
    snackbars: SnackbarHostState = remember { SnackbarHostState() },
    barsVisible: (NavDestination?) -> Boolean = { true },
    logo: @Composable () -> Unit = {},
    actions: @Composable () -> Unit = {},
    topBar: @Composable (title: String) -> Unit = { text ->
        DefaultTopBar(text, language, offeredLanguages, onChooseLanguage, appearance, onChooseAppearance, logo, actions)
    },
    bottomBar: @Composable (List<ShellTab>) -> Unit = { visible -> DefaultBottomBar(navController, visible) },
    graph: NavGraphBuilder.() -> Unit,
) {
    val backStack by navController.currentBackStackEntryAsState()
    val destination = backStack?.destination
    val visible = remember(tabs, viewer) { tabs.visibleTo(viewer) }
    val showBars = barsVisible(destination)
    val content = remember { FocusRequester() }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val compact = maxHeight < COMPACT_HEIGHT
        val scroll = if (compact) TopAppBarDefaults.enterAlwaysScrollBehavior() else null

        CompositionLocalProvider(LocalCompactHeight provides compact, LocalTopBarScroll provides scroll) {
            // First in the tree, so first in the Tab order; drawn last (zIndex) so it covers the top bar when focused.
            if (showBars) {
                SkipToContentLink(content, Modifier.align(Alignment.TopStart))
            }
            Scaffold(
                modifier = if (scroll == null) Modifier else Modifier.nestedScroll(scroll.nestedScrollConnection),
                snackbarHost = { SnackbarHost(snackbars) },
                topBar = { if (showBars) topBar(title) },
                bottomBar = { if (showBars && visible.size > 1) bottomBar(visible) },
            ) { insets ->
                NavHost(
                    navController = navController,
                    startDestination = startDestination,
                    modifier = Modifier.fillMaxSize().padding(insets).skipTarget(content),
                    builder = graph,
                )
            }
        }
    }
}

/** Material 3's compact height: below it the bars take too much of the window. */
private val COMPACT_HEIGHT: Dp = 480.dp

/** Whether the window is lower than [COMPACT_HEIGHT], provided by [AppShell] to the bars it draws. */
private val LocalCompactHeight = staticCompositionLocalOf { false }

/** The scroll behaviour of the default top bar, set while the window is compact in height. */
@OptIn(ExperimentalMaterial3Api::class)
private val LocalTopBarScroll = staticCompositionLocalOf<TopAppBarScrollBehavior?> { null }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DefaultTopBar(
    title: String,
    language: UiLanguage?,
    offered: List<UiLanguage>,
    onChooseLanguage: (UiLanguage) -> Unit,
    appearance: UiAppearance,
    onChooseAppearance: (UiAppearance) -> Unit,
    logo: @Composable () -> Unit,
    actions: @Composable () -> Unit,
) {
    TopAppBar(
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                logo()
                Text(title, modifier = Modifier.semantics { heading() })
            }
        },
        actions = {
            if (offered.size > 1) {
                LanguageMenu(current = language, offered = offered, onChoose = onChooseLanguage)
            }
            AppearanceMenu(current = appearance, onChoose = onChooseAppearance)
            actions()
        },
        scrollBehavior = LocalTopBarScroll.current,
    )
}

@Composable
private fun DefaultBottomBar(navController: NavHostController, tabs: List<ShellTab>) {
    ShellTabBar(navController, tabs)
}

/**
 * The bar of tabs, the one [AppShell] draws by default.
 *
 * Public for an application whose bottom bar holds more than the tabs (a mini player, a banner above them): it composes
 * this beside its own pieces instead of writing the item loop again. A tab is selected while the current destination is
 * of its route's type, and choosing one uses [switchTo]. In a window lower than 480dp (a phone in landscape) it is a
 * short bar of icons, each named by its label for a screen reader, which is the Material 3 bar for compact height; a
 * rail would not fit the bottom slot a mini player shares with it.
 *
 * ```kotlin
 * AppShell(..., bottomBar = { visible ->
 *     Column {
 *         MiniPlayer()
 *         ShellTabBar(navController, visible)
 *     }
 * }) { ... }
 * ```
 *
 * @param navController the controller of the host the tabs switch.
 * @param tabs the tabs to show, already filtered to what the viewer may see.
 * @param modifier applied to the bar.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
public fun ShellTabBar(navController: NavHostController, tabs: List<ShellTab>, modifier: Modifier = Modifier) {
    val backStack by navController.currentBackStackEntryAsState()

    if (LocalCompactHeight.current) {
        ShortNavigationBar(modifier = modifier) {
            tabs.forEach { tab ->
                ShortNavigationBarItem(
                    selected = backStack?.destination?.let { destination -> tab.owns(destination) } == true,
                    onClick = { navController.switchTo(tab) },
                    icon = tab.icon,
                    label = null,
                    modifier = Modifier.semantics { contentDescription = tab.label }.pointerCursor(),
                )
            }
        }
        return
    }
    NavigationBar(modifier = modifier) {
        tabs.forEach { tab ->
            NavigationBarItem(
                selected = backStack?.destination?.let { destination -> tab.owns(destination) } == true,
                onClick = { navController.switchTo(tab) },
                icon = tab.icon,
                label = { Text(tab.label) },
                modifier = Modifier.pointerCursor(),
            )
        }
    }
}

/**
 * Switches to a top-level tab.
 *
 * A tab is a place, not an action: switching does not push a copy of it on every tap. From another place it lands on
 * the tab (and brings back the stack the tab was left with only when [ShellTab.restoreState] says so); from a
 * destination the tab already owns, a tap goes back to the tab's root, so a tab never traps the person in a sub-screen.
 * The back gesture returns to the start tab once, then leaves, which is the contract of a bottom bar.
 *
 * @param tab the tab to switch to.
 */
public fun NavHostController.switchTo(tab: ShellTab) {
    val current = currentBackStackEntry?.destination

    when (val action = tabActionFor(current != null && tab.owns(current), tab.restoreState)) {
        TabAction.PopToRoot -> if (!popBackStack(tab.route, inclusive = false)) navigateToTab(tab, false)
        is TabAction.Switch -> navigateToTab(tab, action.restoreState)
    }
}

private fun NavHostController.navigateToTab(tab: ShellTab, restore: Boolean) {
    navigate(tab.route) {
        popUpTo(graph.findStartDestination().id) { saveState = restore }
        launchSingleTop = true
        restoreState = restore
    }
}

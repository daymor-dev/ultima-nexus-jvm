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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform.client.kmp.BadgeClient
import dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform.client.kmp.TeamClient
import dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform.client.kmp.TicketClient
import dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform.i18n.TicketsWord
import dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform.i18n.Translations
import dev.daymor.ultimanexus.kmp.client.KmpClientTransport
import dev.daymor.ultimanexus.kmp.frontend.AppearanceState
import dev.daymor.ultimanexus.kmp.frontend.FilePicker
import dev.daymor.ultimanexus.kmp.frontend.ImageCodec
import dev.daymor.ultimanexus.kmp.frontend.InMemoryPreferenceStore
import dev.daymor.ultimanexus.kmp.frontend.LanguageState
import dev.daymor.ultimanexus.kmp.frontend.LocalImageCodec
import dev.daymor.ultimanexus.kmp.frontend.PickerOption
import dev.daymor.ultimanexus.kmp.frontend.PreferenceStore
import dev.daymor.ultimanexus.kmp.frontend.ProvideAppearance
import dev.daymor.ultimanexus.kmp.frontend.ProvideUiText
import dev.daymor.ultimanexus.kmp.frontend.UiAppearance
import dev.daymor.ultimanexus.kmp.frontend.UiLanguage
import dev.daymor.ultimanexus.kmp.frontend.ViewerRoles
import dev.daymor.ultimanexus.kmp.frontend.uiText
import dev.daymor.ultimanexus.kmp.shell.AppShell
import dev.daymor.ultimanexus.kmp.shell.ShellTab
import dev.daymor.ultimanexus.kmp.shell.ownsAnyOf
import dev.daymor.ultimanexus.kmp.store.InMemoryOfflineStoreFactory
import dev.daymor.ultimanexus.kmp.store.OfflineStoreFactory
import kotlinx.coroutines.CoroutineScope

/**
 * The composition root of the Tickets application.
 *
 * Written once by the shell generator and yours from then on: edit it freely. It provides the appearance, the language
 * and the image codec above the theme and mounts the generated screens of every entity in the shell, one tab each. The
 * application is shown to everybody. The platform entry points call this and differ only in how they host it.
 *
 * Roles decide only what is drawn; the server authorises every call again.
 *
 * @param transport how the generated clients reach the backend.
 * @param scope the scope the state holders observe and sync in.
 * @param stores where the offline data is kept; make it with `platformOfflineStores`.
 * @param viewer the roles the current user carries. `Ticket` declares `@Secured(writeRoles = "AGENT")`, so the
 *   generated screens offer create, edit and delete only to an `AGENT`; this example has no sign-in and starts as a
 *   reporter. Withholding a button is a courtesy, never a defence: the server authorises every call on its own.
 * @param preferences where the light/dark and language choices are kept between launches.
 * @param imageCodec how this platform decodes a picture, or `null` where it cannot.
 * @param platformLanguage the device's own language tag, or `null` where it cannot be read.
 * @param picker how this platform asks for a file, or `null` where it cannot.
 * @param onNavHostReady runs once the navigation host exists, for as long as it does; the browser binds its history to
 *   the controller here.
 */
@Composable
public fun TicketsApp(
    transport: KmpClientTransport,
    scope: CoroutineScope,
    stores: OfflineStoreFactory = InMemoryOfflineStoreFactory(),
    viewer: ViewerRoles = ViewerRoles.of("REPORTER"),
    preferences: PreferenceStore = InMemoryPreferenceStore(),
    imageCodec: ImageCodec? = null,
    platformLanguage: String? = null,
    picker: FilePicker? = null,
    onNavHostReady: suspend (NavController) -> Unit = {},
) {
    val data by
        produceState<OfflineData?>(initialValue = null, transport, stores) {
            value = OfflineData.open(transport, stores)
        }
    val offline = data ?: return
    val appearance = remember(preferences, scope) { AppearanceState(scope, preferences).also { it.restore() } }
    val chosenAppearance by appearance.appearance.collectAsState()
    val languages =
        remember(preferences, scope, platformLanguage) {
            LanguageState(scope, Translations.catalogue.offered, preferences, platformLanguage).also { it.restore() }
        }
    val language by languages.language.collectAsState()
    val offered = languages.offered
    val chooseLanguage: (UiLanguage) -> Unit = languages::choose

    CompositionLocalProvider(LocalImageCodec provides imageCodec) {
        ProvideAppearance(appearance) {
            ProvideUiText(Translations.catalogue, language) {
                AppTheme {
                    TicketsContent(
                        offline = offline,
                        transport = transport,
                        scope = scope,
                        viewer = viewer,
                        picker = picker,
                        language = language,
                        offered = offered,
                        onChooseLanguage = chooseLanguage,
                        appearance = chosenAppearance,
                        onChooseAppearance = appearance::choose,
                        onNavHostReady = onNavHostReady,
                    )
                }
            }
        }
    }
}

@Composable
private fun TicketsContent(
    offline: OfflineData,
    transport: KmpClientTransport,
    scope: CoroutineScope,
    viewer: ViewerRoles,
    picker: FilePicker?,
    language: UiLanguage?,
    offered: List<UiLanguage>,
    onChooseLanguage: (UiLanguage) -> Unit,
    appearance: UiAppearance,
    onChooseAppearance: (UiAppearance) -> Unit,
    onNavHostReady: suspend (NavController) -> Unit,
) {
    val navController = rememberNavController()
    val badgeState =
        remember(offline, scope) {
            BadgeScreenState(repository = offline.badge, client = BadgeClient(transport), scope = scope)
        }
    val ticketState =
        remember(offline, scope) {
            TicketScreenState(
                repository = offline.ticket,
                client = TicketClient(transport),
                scope = scope,
                teamOptionsSource = { teamOptions(TeamClient(transport)) },
            )
        }
    val tabs = remember {
        listOf(
            ShellTab(
                TicketRoutes.List,
                "Ticket",
                owns = ownsAnyOf(TicketRoutes.List::class, TicketRoutes.Detail::class, TicketRoutes.Form::class),
            ),
            ShellTab(
                BadgeRoutes.List,
                "Badge",
                owns = ownsAnyOf(BadgeRoutes.List::class, BadgeRoutes.Detail::class, BadgeRoutes.Form::class),
            ),
        )
    }

    AppShell(
        navController = navController,
        startDestination = TicketRoutes.List,
        title = uiText(TicketsWord.TITLE),
        tabs = tabs,
        viewer = viewer,
        language = language,
        offeredLanguages = offered,
        onChooseLanguage = onChooseLanguage,
        appearance = appearance,
        onChooseAppearance = onChooseAppearance,
    ) {
        BadgeGraph(navController, badgeState, viewer, picker = picker)
        TicketGraph(navController, ticketState, viewer, picker = picker)
    }
    LaunchedEffect(navController) { onNavHostReady(navController) }
}

/**
 * The teams a ticket's team picker offers, labelled by name.
 *
 * A team the server returned without an identifier is left out: the picker submits the identifier, so a choice without
 * one could only be refused. A failure is thrown rather than answered with an empty list, so the form says the teams
 * did not load instead of showing none.
 *
 * @param teams the generated team client.
 * @return the choices, alphabetical by name.
 */
internal suspend fun teamOptions(teams: TeamClient): List<PickerOption> =
    teams
        .findAll()
        .mapNotNull { team -> team.id?.let { PickerOption(id = it, label = team.name.orEmpty()) } }
        .sortedBy { it.label.lowercase() }

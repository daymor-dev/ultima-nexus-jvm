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

package dev.daymor.ultimanexus.kmp.shell.fixture.frontend.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import dev.daymor.ultimanexus.kmp.frontend.EntityDestination
import dev.daymor.ultimanexus.kmp.frontend.ViewerRoles
import kotlinx.coroutines.CoroutineScope
import kotlinx.serialization.Serializable

/*
 * Stand-ins for what the entity generators write, shaped like their output: the destinations, the graph, the state
 * holder and the theme. The offline bundle is in a package of its own, as it is when the entities with an offline
 * repository do not share the package of the entities with screens. The composition root beside them is the shell
 * generator's verbatim output (pinned by ComposeShellFixtureDriftTest), so compiling this source set proves the gated,
 * offline variant of that output against the real runtime.
 */

/** The destinations of the stand-in entity. */
object NoteRoutes {

    /** The list screen. */
    @Serializable data object List : EntityDestination

    /**
     * The detail screen.
     *
     * @property id the record to show.
     */
    @Serializable data class Detail(val id: String) : EntityDestination

    /** The create form. */
    @Serializable data object Form : EntityDestination
}

/**
 * The stand-in offline repository.
 *
 * @property id the identifier of the row it holds.
 */
class NoteOfflineRepository(val id: String)

/**
 * The stand-in state holder.
 *
 * @property repository where its rows come from.
 * @property scope the scope it works in.
 */
class NoteScreenState(val repository: NoteOfflineRepository, val scope: CoroutineScope)

/**
 * Mounts the stand-in screens.
 *
 * @param navController the controller of the host.
 * @param state the state holder.
 * @param viewer who is using the app.
 */
fun NavGraphBuilder.NoteGraph(
    navController: NavHostController,
    state: NoteScreenState,
    viewer: ViewerRoles = ViewerRoles.unrestricted(),
) {
    composable<NoteRoutes.List> { NoteList(state, viewer) }
    composable<NoteRoutes.Detail> { NoteList(state, viewer) }
    composable<NoteRoutes.Form> { NoteList(state, viewer) }
}

@Composable
private fun NoteList(state: NoteScreenState, viewer: ViewerRoles) {
    Box { Text("notes of ${state.repository.id} for ${viewer.subject}") }
}

/** The stand-in theme. */
@Composable
fun AppTheme(content: @Composable () -> Unit) {
    content()
}

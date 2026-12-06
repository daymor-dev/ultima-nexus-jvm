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

package dev.daymor.ultimanexus.kmp.frontend.generated

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import dev.daymor.ultimanexus.kmp.frontend.EntityDestination
import kotlinx.serialization.Serializable

/**
 * The `Ticket` destinations.
 *
 * Do not edit; regenerated on every build.
 */
public object TicketRoutes {

    /** The list screen — this family's start destination. */
    @Serializable public data object List : EntityDestination

    /**
     * The detail screen.
     *
     * @property id the record to show, as it travels on the wire.
     */
    @Serializable public data class Detail(val id: kotlin.String) : EntityDestination

    /**
     * The create-and-edit form.
     *
     * @property id the record to edit, or `null` to create a new one.
     */
    @Serializable public data class Form(val id: kotlin.String? = null) : EntityDestination
}

/**
 * Mounts the `Ticket` screens into a navigation graph.
 *
 * Call it from your own `NavHost` alongside every other entity graph; the application owns the host, the start
 * destination, and the shell around it.
 *
 * Do not edit; regenerated on every build.
 */
public fun NavGraphBuilder.TicketGraph(navController: NavHostController, state: TicketScreenState) {
    composable<TicketRoutes.List> {
        TicketListScreen(
            state = state,
            onOpen = { id -> navController.navigate(TicketRoutes.Detail(id)) },
            onCreate = { navController.navigate(TicketRoutes.Form()) },
        )
    }
    composable<TicketRoutes.Detail> { entry ->
        TicketDetailScreen(
            state = state,
            id = entry.toRoute<TicketRoutes.Detail>().id,
            onEdit = { editedId -> navController.navigate(TicketRoutes.Form(editedId)) },
            onBack = { navController.popBackStack() },
        )
    }
    composable<TicketRoutes.Form> { entry ->
        TicketFormScreen(
            state = state,
            id = entry.toRoute<TicketRoutes.Form>().id,
            onDone = { navController.popBackStack() },
        )
    }
}

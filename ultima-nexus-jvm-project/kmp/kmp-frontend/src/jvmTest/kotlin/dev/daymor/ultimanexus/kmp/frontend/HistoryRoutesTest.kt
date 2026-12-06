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

import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.composable
import androidx.navigation.createGraph
import androidx.navigation.navigation
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.serialization.Serializable
import kotlinx.serialization.serializer

/** Unit tests for [ownsHistoryState], the check that keeps a controller from restoring another host's entries. */
class HistoryRoutesTest {

    @Serializable data object SignIn

    @Serializable data object Register

    @Serializable data object Tracks

    @Serializable data object Library

    @Serializable data class Playlist(val playlistId: String)

    @Serializable data class Editor(val id: String? = null)

    private fun signedIn(): NavController =
        NavHostController().apply {
            navigatorProvider.addNavigator(ComposeNavigator())
            graph =
                createGraph(startDestination = Tracks) {
                    composable<Tracks> {}
                    composable<Playlist> {}
                    composable<Editor> {}
                }
        }

    private fun signedOut(): NavController =
        NavHostController().apply {
            navigatorProvider.addNavigator(ComposeNavigator())
            graph =
                createGraph(startDestination = SignIn) {
                    composable<SignIn> {}
                    composable<Register> {}
                }
        }

    private fun nested(): NavController =
        NavHostController().apply {
            navigatorProvider.addNavigator(ComposeNavigator())
            graph =
                createGraph(startDestination = Tracks) {
                    composable<Tracks> {}
                    navigation<Library>(startDestination = Editor()) { composable<Editor> {} }
                }
        }

    private inline fun <reified T> route(arguments: String = ""): String =
        serializer<T>().descriptor.serialName + arguments

    @Test
    fun anEntryOfTheSameGraphIsOwned() {
        val entry = listOf(route<SignIn>(), route<Register>()).joinToString("\n")

        assertTrue(signedOut().ownsHistoryState(entry))
    }

    @Test
    fun anEntryWrittenByAnotherHostIsNotOwned() {
        val authEntry = route<SignIn>()

        assertFalse(signedIn().ownsHistoryState(authEntry), "restoring this would throw on the signed-in controller")
        assertFalse(signedOut().ownsHistoryState(route<Tracks>()))
    }

    @Test
    fun anEntryMixingOwnedAndForeignRoutesIsNotOwned() {
        val entry = listOf(route<Tracks>(), route<SignIn>()).joinToString("\n")

        assertFalse(signedIn().ownsHistoryState(entry))
    }

    @Test
    fun aRouteWithArgumentsFilledInMatchesItsPattern() {
        val entry = listOf(route<Tracks>(), route<Playlist>("/42"), route<Editor>("?id=7"))

        assertTrue(signedIn().ownsHistoryState(entry.joinToString("\n")))
    }

    @Test
    fun destinationsOfANestedGraphAreOwned() {
        assertTrue(nested().ownsHistoryState(route<Editor>()))
    }

    @Test
    fun anAddressTheSignInGateLeftIsNotOwnedByTheSignedInHost() {
        assertFalse(signedIn().ownsAddressFragment("/" + route<SignIn>()), "the library would log a warning for it")
        assertFalse(signedIn().ownsAddressFragment(route<SignIn>()))
    }

    @Test
    fun anEmptyAddressOrOneOfTheGraphIsOwned() {
        assertTrue(signedIn().ownsAddressFragment(""))
        assertTrue(signedIn().ownsAddressFragment("/"))
        assertTrue(signedIn().ownsAddressFragment("/" + route<Playlist>("/42")))
    }
}

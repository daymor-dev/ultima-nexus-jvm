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

package dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform.frontend.compose

import dev.daymor.ultimanexus.kmp.client.KtorClientTransport
import dev.daymor.ultimanexus.kmp.store.InMemoryOfflineStoreFactory
import dev.daymor.ultimanexus.kmp.store.SyncState
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/**
 * The offline bundle the annotation processor writes for this module: every offline repository opened over one set of
 * stores, synced and cleared together, with none of that wired by hand.
 */
class OfflineDataTest {

    private val transport =
        KtorClientTransport(
            HttpClient(
                MockEngine {
                    respond(
                        content = "[]",
                        headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                    )
                }
            ),
            baseUrls = AppServices.baseUrls("https://example.test/api"),
        )

    @Test
    fun shouldSyncEveryOfflineRepositoryOfTheModuleWithOneCall() = runTest {
        val data = OfflineData.open(transport, InMemoryOfflineStoreFactory())

        assertEquals(SyncState.Synced, data.syncAll())
    }

    @Test
    fun shouldRefuseAServiceNoBaseUrlWasRegisteredFor() = runTest {
        val onlyDefault =
            KtorClientTransport(
                HttpClient(MockEngine { respond("[]") }),
                baseUrls = mapOf("default" to "https://x.test"),
            )
        val data = OfflineData.open(onlyDefault, InMemoryOfflineStoreFactory())

        val failed = assertIs<SyncState.Failed>(data.syncAll())

        assertTrue(failed.failure.technicalDetail.orEmpty().contains("Unregistered service"))
    }

    @Test
    fun shouldRegisterEveryServiceTheModulesClientsCall() {
        val registered = AppServices.baseUrls("https://example.test/api").keys

        assertEquals(setOf("ticket", "team", "badge", "folder", "play-event"), registered)
    }

    @Test
    fun shouldClearEveryRepositoryAndTolerateDismissingNothing() = runTest {
        val data = OfflineData.open(transport, InMemoryOfflineStoreFactory())

        data.dismissConflicts()
        data.forgetLocalData()

        assertEquals(emptyList(), data.ticket.findAll())
        assertEquals(emptyList(), data.badge.findAll())
    }

    @Test
    fun shouldPullTheBadgeLinksOfEveryFolderInOneCallWhenTheFolderOptionsGiveALinkPull() = runTest {
        val asked = mutableListOf<Pair<String, List<String>>>()
        val folders =
            FolderOfflineOptions(
                linkPull = { relation, owners ->
                    asked.add(relation to owners)
                    emptyMap()
                }
            )
        val data = OfflineData.open(transport, InMemoryOfflineStoreFactory(), folderOptions = folders)

        assertEquals(SyncState.Synced, data.syncAll())

        assertEquals(listOf("badges" to emptyList<String>()), asked)
    }

    @Test
    fun shouldLeaveEveryOtherRepositoryOnItsDefaultsWhenOnlyTheFolderIsConfigured() = runTest {
        val data =
            OfflineData.open(
                transport,
                InMemoryOfflineStoreFactory(),
                folderOptions = FolderOfflineOptions(maxAttempts = 1),
            )

        assertEquals(SyncState.Synced, data.syncAll())
    }
}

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

package dev.daymor.ultimanexus.kmp.shell.fixture.bundle

import dev.daymor.ultimanexus.kmp.client.KmpClientTransport
import dev.daymor.ultimanexus.kmp.shell.fixture.frontend.compose.NoteOfflineRepository
import dev.daymor.ultimanexus.kmp.store.OfflineStoreFactory

/** The stand-in offline bundle. */
class OfflineData private constructor() {

    /** The note repository. */
    val note: NoteOfflineRepository = NoteOfflineRepository("local")

    /** Drops every row and every queued write. */
    suspend fun forgetLocalData() {
        // Nothing is held.
    }

    companion object {

        /**
         * Opens the stand-in bundle.
         *
         * @param transport where the clients send their requests.
         * @param factory opens the stores.
         * @return the bundle.
         */
        suspend fun open(transport: KmpClientTransport, factory: OfflineStoreFactory): OfflineData = OfflineData()
    }
}

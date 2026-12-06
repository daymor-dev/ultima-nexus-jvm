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

package dev.daymor.ultimanexus.kmp.store

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest

private var databaseCounter = 0

/** Runs the durable-store contract against the browser's real IndexedDB; a fresh database per test. */
class IndexedDbStoresTest : DurableStoresContract() {

    override fun newSnapshots(): DurableSnapshotStore =
        IndexedDbSnapshotStore("un-test-${databaseCounter++}-${uniqueSuffix()}")

    @Test
    fun shouldKeepSnapshotsAcrossAReopenedConnectionButNotAcrossDatabases() = runTest {
        val name = "un-reopen-${uniqueSuffix()}"
        IndexedDbSnapshotStore(name).write("k", "kept")

        assertEquals("kept", IndexedDbSnapshotStore(name).read("k"))
        assertNull(IndexedDbSnapshotStore("$name-other").read("k"))
    }
}

internal fun uniqueSuffix(): String = kotlin.random.Random.nextLong().toString()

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

import dev.daymor.ultimanexus.kmp.client.KmpFailure
import dev.daymor.ultimanexus.kmp.client.KmpFailureKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlinx.coroutines.test.runTest

class MergedSyncStateTest {

    private val failure = KmpFailure(KmpFailureKind.OFFLINE)

    @Test
    fun shouldBeSyncedWhenNothingIsWaiting() {
        assertEquals(SyncState.Synced, listOf(SyncState.Synced, SyncState.Synced).merged())
        assertEquals(SyncState.Synced, emptyList<SyncState>().merged())
    }

    @Test
    fun shouldAddUpWhatIsWaitingAcrossRepositories() {
        val merged = listOf(SyncState.Pending(2, 1), SyncState.Synced, SyncState.Pending(3)).merged()

        assertEquals(SyncState.Pending(5, 1), merged)
    }

    @Test
    fun shouldRankAFailureOverPendingAndKeepTheCounts() {
        val merged = listOf(SyncState.Pending(2), SyncState.Failed(failure, 1, 4)).merged()

        assertEquals(SyncState.Failed(failure, 3, 4), merged)
    }

    @Test
    fun shouldRankSyncingOverPending() {
        assertEquals(SyncState.Syncing, listOf(SyncState.Pending(2), SyncState.Syncing).merged())
    }

    @Test
    fun shouldRankAConflictOverAFailure() {
        val merged = listOf(SyncState.Failed(failure, 1), SyncState.Conflicted(emptyList(), 2)).merged()

        assertIs<SyncState.Conflicted>(merged)
        assertEquals(3, merged.count)
    }

    @Test
    fun shouldRunAnotherPassWhileEachPassSendsMore() = runTest {
        val outcomes = ArrayDeque(listOf(SyncState.Pending(3), SyncState.Pending(1), SyncState.Synced))
        var passes = 0

        val state =
            settle(5) {
                passes++
                listOf(outcomes.removeFirst())
            }

        assertEquals(SyncState.Synced, state)
        assertEquals(3, passes)
    }

    @Test
    fun shouldStopWhenAPassMadeNoProgress() = runTest {
        var passes = 0

        val state =
            settle(5) {
                passes++
                listOf(SyncState.Pending(2))
            }

        assertEquals(SyncState.Pending(2), state)
        assertEquals(2, passes)
    }

    @Test
    fun shouldNeverRunMoreThanTheCap() = runTest {
        var passes = 0

        settle(3) {
            passes++
            listOf(SyncState.Pending(10 - passes))
        }

        assertEquals(3, passes)
    }

    @Test
    fun shouldNotRepeatAFailedOrConflictedCycle() = runTest {
        var passes = 0

        settle(5) {
            passes++
            listOf(SyncState.Failed(failure, 4))
        }

        assertEquals(1, passes)
    }

    @Test
    fun shouldRefuseANonPositiveCap() = runTest {
        assertFailsWith<IllegalArgumentException> { settle(0) { emptyList() } }
    }
}

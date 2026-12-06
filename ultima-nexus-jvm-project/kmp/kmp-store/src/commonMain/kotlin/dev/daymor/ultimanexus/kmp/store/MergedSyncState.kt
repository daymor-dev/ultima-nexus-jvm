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

/**
 * The one outcome that tells a listener the most about a set of cycles.
 *
 * A lost conflict outranks a failure, which outranks work still waiting: the person can act on a lost edit, a failed
 * cycle is retried by the next one, and a pending count only says to wait. Counts add up, so a badge reports everything
 * not yet sent whichever repository holds it. A generated `OfflineData` returns this from `syncAll()`.
 *
 * @return the merged state; [SyncState.Synced] for an empty list.
 */
public fun List<SyncState>.merged(): SyncState {
    val counts = mapNotNull { state -> state.waiting() }
    val count = counts.sumOf { it.first }
    val abandoned = counts.sumOf { it.second }
    val conflicted = filterIsInstance<SyncState.Conflicted>()
    val failed = filterIsInstance<SyncState.Failed>().firstOrNull()

    return when {
        conflicted.isNotEmpty() -> SyncState.Conflicted(conflicted.flatMap { it.conflicts }, count, abandoned)
        failed != null -> SyncState.Failed(failed.failure, count, abandoned)
        any { it is SyncState.Syncing } -> SyncState.Syncing
        count > 0 || abandoned > 0 -> SyncState.Pending(count, abandoned)
        else -> SyncState.Synced
    }
}

/**
 * Runs sync cycles until a cycle leaves no more waiting than the one before it, at most [maxPasses] times.
 *
 * Repositories of one module reference each other: a queued write naming a create that is still waiting is postponed by
 * the sync engine, not failed. One pass over the repositories in any order may therefore leave a postponed write whose
 * parent went out later in the same pass. A further pass sends it, and a chain of such references is no longer than the
 * number of repositories, which is why that number is the natural [maxPasses]. A pass that did not reduce what is
 * waiting ends the loop, so a write the server keeps refusing costs one extra pass and not [maxPasses].
 *
 * @param maxPasses the most cycles to run, at least one.
 * @param cycle one sync cycle over every repository, returning each repository's outcome.
 * @return the merged outcome of the last cycle, see [merged].
 */
public suspend fun settle(maxPasses: Int, cycle: suspend () -> List<SyncState>): SyncState {
    require(maxPasses >= 1) { "maxPasses must be at least 1, was $maxPasses" }

    var state = cycle().merged()
    var passes = 1

    while (passes < maxPasses && state is SyncState.Pending && state.count > 0) {
        val next = cycle().merged()
        passes++
        val progressed = next !is SyncState.Pending || next.count < state.count

        state = next

        if (!progressed) {
            break
        }
    }

    return state
}

private fun SyncState.waiting(): Pair<Int, Int>? =
    when (this) {
        is SyncState.Pending -> count to abandoned
        is SyncState.Conflicted -> count to abandoned
        is SyncState.Failed -> count to abandoned
        else -> null
    }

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

package dev.daymor.ultimanexus.kmp.client

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest

/**
 * Following a run on virtual time: when it emits, when it stops and how it behaves when the server fails.
 *
 * Each test fails against a follower that polls after the end, never stops, polls faster than 200 ms, retries a `404`
 * or keeps polling once the collector is gone.
 */
class KmpRunFollowerTest {

    private val run = KmpRunRef("abc", "ENRICHMENT", "track-tags")

    private fun report(state: String, done: Int = 0, planned: Int = 2): KmpRunReport =
        KmpRunReport(
            run = run,
            state = state,
            messageKey = "ultima-nexus.run.state.${state.lowercase()}",
            batches = KmpRunCount(planned, done, 0),
            timing = KmpRunTiming("2026-11-18T10:00:00Z"),
        )

    private fun retrying(at: String): KmpRunReport =
        report("RUNNING", 1)
            .copy(
                attempts =
                    KmpRunAttempts(
                        highest = 2,
                        retrying = 1,
                        nextRetryAt = at,
                        failure = KmpRunFailure("ultima-nexus.run.failure.ai-provider-unavailable", "Busy."),
                    )
            )

    private fun failure(kind: KmpFailureKind): KmpClientException =
        KmpClientException("read failed with secret detail", KmpFailure(kind, "secret detail"))

    private fun TestScope.follower(maxRetries: Int = 3, read: suspend (KmpRunRef) -> KmpRunReport) =
        KmpRunFollower(read, testScheduler.timeSource, maxRetries)

    @Test
    fun shouldEmitQueuedThenRunningThenDoneAndCompleteWithoutPollingAgain() = runTest {
        val reads = ArrayDeque(listOf(report("QUEUED"), report("RUNNING", 1), report("DONE", 2)))
        var calls = 0

        val states = mutableListOf<KmpRunProgressState>()
        follower {
                calls++
                reads.removeFirst()
            }
            .follow(run, every = 1.seconds)
            .collect { states.add(it) }

        assertEquals(
            listOf(
                KmpRunProgressState.Following(report("QUEUED")),
                KmpRunProgressState.Following(report("RUNNING", 1)),
                KmpRunProgressState.Finished(report("DONE", 2)),
            ),
            states,
        )
        assertEquals(3, calls, "no read after the terminal report")
        assertEquals(2_000L, currentTime)
    }

    @Test
    fun shouldEmitOnlyWhenTheReportChanged() = runTest {
        val reads = ArrayDeque(listOf(report("QUEUED"), report("QUEUED"), report("QUEUED"), report("DONE", 2)))

        val states = mutableListOf<KmpRunProgressState>()
        follower { reads.removeFirst() }.follow(run, every = 1.seconds).collect { states.add(it) }

        assertEquals(2, states.size)
    }

    @Test
    fun shouldEndAtOnceForARunThatNeededNothing() = runTest {
        val states = mutableListOf<KmpRunProgressState>()

        follower { report("NOT_NEEDED", planned = 0) }.follow(run).collect { states.add(it) }

        assertEquals(
            listOf<KmpRunProgressState>(KmpRunProgressState.Finished(report("NOT_NEEDED", planned = 0))),
            states,
        )
        assertEquals(0L, currentTime)
    }

    @Test
    fun shouldStopWithTheLastReportWhenTheTimeAllowedIsSpent() = runTest {
        var calls = 0
        val states = mutableListOf<KmpRunProgressState>()

        follower {
                calls++
                report("RUNNING", 1)
            }
            .follow(run, every = 1.seconds, atMost = 5.seconds)
            .collect { states.add(it) }

        assertEquals(KmpRunProgressState.TimedOut(report("RUNNING", 1)), states.last())
        assertTrue(currentTime <= 5_000L, "never past the time allowed: $currentTime")
        assertEquals(5, calls)
    }

    @Test
    fun shouldNeverPollFasterThanTwoHundredMilliseconds() = runTest {
        val at = mutableListOf<Long>()

        follower {
                at.add(currentTime)
                report("RUNNING")
            }
            .follow(run, every = 1.milliseconds, atMost = 1.seconds)
            .collect {}

        assertTrue(at.size > 1)
        assertTrue(at.zipWithNext { a, b -> b - a }.all { it >= 200L }, "gaps: $at")
    }

    @Test
    fun shouldAnswerUnavailableAtOnceWithoutRetryWhenTheRunIsNotFound() = runTest {
        var calls = 0
        val states = mutableListOf<KmpRunProgressState>()

        follower {
                calls++
                throw failure(KmpFailureKind.NOT_FOUND)
            }
            .follow(run)
            .collect { states.add(it) }

        assertEquals(listOf<KmpRunProgressState>(KmpRunProgressState.Unavailable(KmpFailureKind.NOT_FOUND)), states)
        assertEquals(1, calls)
    }

    @Test
    fun shouldNotRetryAForbiddenCaller() = runTest {
        var calls = 0

        val states =
            follower {
                    calls++
                    throw failure(KmpFailureKind.FORBIDDEN)
                }
                .follow(run)
                .toListOf()

        assertEquals(listOf<KmpRunProgressState>(KmpRunProgressState.Unavailable(KmpFailureKind.FORBIDDEN)), states)
        assertEquals(1, calls)
    }

    @Test
    fun shouldRetryATransientFailureAndKeepFollowingWhenItPasses() = runTest {
        var calls = 0

        val states =
            follower {
                    calls++
                    if (calls <= 2) throw failure(KmpFailureKind.OFFLINE)
                    report("DONE", 2)
                }
                .follow(run)
                .toListOf()

        assertEquals(listOf<KmpRunProgressState>(KmpRunProgressState.Finished(report("DONE", 2))), states)
        assertEquals(3, calls)
    }

    @Test
    fun shouldGiveUpAfterTheAllowedRetriesWithoutExposingTheMessage() = runTest {
        var calls = 0

        val states =
            follower(maxRetries = 2) {
                    calls++
                    throw failure(KmpFailureKind.SERVER_ERROR)
                }
                .follow(run)
                .toListOf()

        assertEquals(listOf<KmpRunProgressState>(KmpRunProgressState.Unavailable(KmpFailureKind.SERVER_ERROR)), states)
        assertEquals(3, calls, "the first read and two retries")
        assertTrue(states.none { it.toString().contains("secret") })
    }

    @Test
    fun shouldStopPollingWhenTheCollectorIsCancelled() = runTest {
        var calls = 0
        val job: Job =
            CoroutineScope(coroutineContext + Job()).launch {
                follower {
                        calls++
                        report("RUNNING")
                    }
                    .follow(run, every = 1.seconds)
                    .collect {}
            }

        advanceTimeBy(2_500)
        job.cancel()
        val callsWhenCancelled = calls
        advanceTimeBy(60_000)

        assertTrue(callsWhenCancelled in 3..4, "calls: $callsWhenCancelled")
        assertEquals(callsWhenCancelled, calls, "no read after the collector left")
    }

    private suspend fun kotlinx.coroutines.flow.Flow<KmpRunProgressState>.toListOf(): List<KmpRunProgressState> {
        val states = mutableListOf<KmpRunProgressState>()
        collect { states.add(it) }
        return states
    }

    @Test
    fun shouldEmitTheRetryOfAWaitingBatchAsAChangeAndEndOnTheFailureNeverOnDone() = runTest {
        val given =
            report("FAILED", 1)
                .copy(
                    attempts =
                        KmpRunAttempts(
                            highest = 3,
                            failure = KmpRunFailure("ultima-nexus.run.failure.ai-provider-unavailable"),
                        )
                )
        val reads =
            ArrayDeque(
                listOf(report("RUNNING", 1), retrying("2026-11-18T10:05:00Z"), retrying("2026-11-18T10:05:00Z"), given)
            )

        val states = mutableListOf<KmpRunProgressState>()
        follower { reads.removeFirst() }.follow(run, every = 1.seconds).collect { states.add(it) }

        assertEquals(
            listOf(
                KmpRunProgressState.Following(report("RUNNING", 1)),
                KmpRunProgressState.Following(retrying("2026-11-18T10:05:00Z")),
                KmpRunProgressState.Finished(given),
            ),
            states,
            "the retry is a change a screen must see, an unchanged retry is not repeated, the given up batch ends it",
        )
        assertTrue(given.attempts.failure != null && given.isTerminal)
    }
}

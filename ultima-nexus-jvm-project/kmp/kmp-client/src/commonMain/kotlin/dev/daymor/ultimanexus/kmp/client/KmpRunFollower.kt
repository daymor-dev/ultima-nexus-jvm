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

import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** What a screen shows while a run is followed: collect the flow of [KmpRunFollower.follow] and render each value. */
public sealed interface KmpRunProgressState {

    /**
     * The run goes on; [report] says how far.
     *
     * @property report where the run stands.
     */
    public data class Following(public val report: KmpRunReport) : KmpRunProgressState

    /**
     * The run ended (`DONE`, `FAILED` or `NOT_NEEDED`); this is the last value.
     *
     * @property report the final report.
     */
    public data class Finished(public val report: KmpRunReport) : KmpRunProgressState

    /**
     * The run was still going when the time allowed for following it was spent; this is the last value. The run itself
     * is not stopped: the screen can follow it again.
     *
     * @property last the last report read.
     */
    public data class TimedOut(public val last: KmpRunReport) : KmpRunProgressState

    /**
     * The run cannot be followed: it is unknown or expired ([KmpFailureKind.NOT_FOUND]), the caller may not read it, or
     * the server could not be reached after the allowed retries. This is the last value and carries no message.
     *
     * @property reason why, in the closed set a screen maps to a sentence.
     */
    public data class Unavailable(public val reason: KmpFailureKind) : KmpRunProgressState
}

/**
 * Follows a run until it ends, for a screen to collect.
 *
 * [follow] is a cold [Flow]: collecting it asks for the first report at once, then asks again every `every` (never
 * faster than 200 ms) and emits a value only when the report changed. It completes after the first terminal report,
 * when the time allowed for following is spent, or when the run cannot be followed; cancelling the collector (leaving
 * the screen) stops the polling at once, so nothing leaks. A read that fails for a reason that may pass (offline, a
 * timeout, a server error, throttling) is retried a bounded number of times with a growing wait before the flow ends
 * with [KmpRunProgressState.Unavailable]; a `404`, `401` or `403` ends it at once. No message of a failure is ever
 * exposed.
 *
 * ```kotlin
 * val follower = KmpRunFollower(KmpRunProgressAdmin(transport, service = "api"))
 * follower.follow(result.run!!).collect { state -> screen.render(state) }
 * ```
 *
 * @property read reads where a run stands.
 * @property timeSource the clock that measures the time allowed; replaced in tests.
 * @property maxRetries how many consecutive failed reads end the flow.
 */
public class KmpRunFollower(
    private val read: suspend (KmpRunRef) -> KmpRunReport,
    private val timeSource: TimeSource = TimeSource.Monotonic,
    private val maxRetries: Int = DEFAULT_RETRIES,
) {

    /**
     * Creates the follower over the typed route.
     *
     * @param admin the client that reads a run.
     */
    public constructor(admin: KmpRunProgressAdmin) : this({ run -> admin.read(run) })

    init {
        require(maxRetries >= 0) { "maxRetries must not be negative." }
    }

    /**
     * Follows a run.
     *
     * @param run the run a start route answered.
     * @param every how long to wait between two reads; never less than 200 ms.
     * @param atMost the longest to follow the run.
     * @return the states of the run, ending with a [KmpRunProgressState.Finished], [KmpRunProgressState.TimedOut] or
     *   [KmpRunProgressState.Unavailable].
     */
    public fun follow(
        run: KmpRunRef,
        every: Duration = 2.seconds,
        atMost: Duration = 10.minutes,
    ): Flow<KmpRunProgressState> = flow {
        val pause = maxOf(every, FASTEST)
        val started = timeSource.markNow()
        var last: KmpRunReport? = null
        var failures = 0
        var over = false

        while (!over) {
            val outcome = attempt(run)

            if (outcome.report == null) {
                failures++
                if (failures > maxRetries || !outcome.retryable) {
                    emit(KmpRunProgressState.Unavailable(outcome.kind))
                    over = true
                } else {
                    delay(pause * failures)
                }
            } else {
                failures = 0
                val report = outcome.report
                if (report != last) {
                    last = report
                    emit(
                        if (report.isTerminal) KmpRunProgressState.Finished(report)
                        else KmpRunProgressState.Following(report)
                    )
                }
                if (report.isTerminal) {
                    over = true
                } else if (started.elapsedNow() + pause >= atMost) {
                    emit(KmpRunProgressState.TimedOut(report))
                    over = true
                } else {
                    delay(pause)
                }
            }
        }
    }

    private class Attempt(val report: KmpRunReport?, val kind: KmpFailureKind, val retryable: Boolean)

    private suspend fun attempt(run: KmpRunRef): Attempt =
        try {
            Attempt(read(run), KmpFailureKind.UNKNOWN, true)
        } catch (failed: KmpClientException) {
            Attempt(null, failed.failure.kind, failed.failure.kind in RETRYABLE)
        } catch (unreadable: IllegalStateException) {
            Attempt(null, KmpFailureKind.SERVER_ERROR, true)
        }

    public companion object {

        /** The consecutive failed reads that end the flow when none is given. */
        public const val DEFAULT_RETRIES: Int = 3

        /** The fastest the follower polls, so a loop never floods the server. */
        public val FASTEST: Duration = 200.milliseconds

        private val RETRYABLE =
            setOf(
                KmpFailureKind.OFFLINE,
                KmpFailureKind.TIMEOUT,
                KmpFailureKind.SERVER_ERROR,
                KmpFailureKind.THROTTLED,
                KmpFailureKind.UNKNOWN,
            )
    }
}

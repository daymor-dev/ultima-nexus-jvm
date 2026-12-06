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

import kotlinx.serialization.Serializable

/**
 * Names a run on the wire: what a start route answers and what [KmpRunProgressAdmin] asks about — the multiplatform
 * mirror of the server's `RunRef`.
 *
 * [kind] is one of `SCHEDULE`, `ENRICHMENT` or `EMBEDDING`, kept as text so a client built against this runtime still
 * decodes a kind a newer server adds; [id] is the opaque identifier to send back.
 *
 * @property id the opaque, URL-safe identifier of the run.
 * @property kind the kind of work, which decides the route group that follows it.
 * @property name the schedule, the enrichment source or the embedding collection.
 */
@Serializable public data class KmpRunRef(public val id: String, public val kind: String, public val name: String)

/**
 * How much of a unit of work was planned, finished and given up — the multiplatform mirror of the server's `RunCount`.
 *
 * @property planned the amount queued.
 * @property done the amount that finished.
 * @property failed the amount that ended without being done: given up, withdrawn or gone.
 */
@Serializable
public data class KmpRunCount(public val planned: Int = 0, public val done: Int = 0, public val failed: Int = 0) {

    /** What is neither done nor failed. */
    public val remaining: Int
        get() = (planned - done - failed).coerceAtLeast(0)

    /**
     * The share of the planned amount that has ended, for a progress bar.
     *
     * @return a value from `0.0` to `1.0`; `1.0` when nothing was planned.
     */
    public fun fractionEnded(): Float = if (planned <= 0) 1f else ((done + failed).toFloat() / planned).coerceIn(0f, 1f)
}

/**
 * When a run started and ended and how long it has taken — the mirror of the server's `RunTiming`.
 *
 * @property startedAt when the run started (ISO-8601 in UTC).
 * @property finishedAt when it ended (ISO-8601 in UTC), `null` while it goes on.
 * @property elapsedMillis the time from the start to the end, or to the read while it goes on.
 */
@Serializable
public data class KmpRunTiming(
    public val startedAt: String,
    public val finishedAt: String? = null,
    public val elapsedMillis: Long = 0,
)

/**
 * Why a batch of a run is waiting to retry or ended failed — the multiplatform mirror of the server's `RunFailure`.
 *
 * [messageKey] is the key of a sentence the framework ships in English, French and Japanese (for example
 * `ultima-nexus.run.failure.ai-provider-unavailable`; `ultima-nexus.run.failure.unknown` when the failure named no
 * reason), kept as text so a key a newer server adds still decodes. [message] is a short sanitized sentence the failure
 * said about itself, `null` when it named none; it never carries a row, an identifier or a secret.
 *
 * @property messageKey the key of the sentence that says the reason.
 * @property message what the failure said about itself, or `null`.
 */
@Serializable public data class KmpRunFailure(public val messageKey: String, public val message: String? = null)

/**
 * How hard the background work of a run has tried — the mirror of the server's `RunAttempts`.
 *
 * While a batch waits to retry the run is `RUNNING` (never `DONE`) and [retrying] and [nextRetryAt] say how many and
 * when; a batch that was given up makes the run `FAILED` with the reason in [failure]. A report from a server that
 * predates the field decodes to the defaults, which read as "never failed".
 *
 * ```kotlin
 * if (report.attempts.isWaitingToRetry) screen.showRetry(report.attempts.nextRetryAt, report.attempts.failure)
 * ```
 *
 * @property highest the most attempts any batch has made.
 * @property retrying the batches that failed an attempt and wait for the next one.
 * @property nextRetryAt when the earliest waiting batch runs again (ISO-8601 in UTC), `null` when none waits.
 * @property failure why the latest failed attempt failed, `null` when none failed.
 */
@Serializable
public data class KmpRunAttempts(
    public val highest: Int = 0,
    public val retrying: Int = 0,
    public val nextRetryAt: String? = null,
    public val failure: KmpRunFailure? = null,
) {

    /** Whether at least one batch failed an attempt and waits to be tried again. */
    public val isWaitingToRetry: Boolean
        get() = retrying > 0
}

/**
 * The state of a run: `QUEUED`, `RUNNING`, `DONE`, `FAILED` or `NOT_NEEDED`, as text so a state a newer server adds
 * still decodes, with the questions a screen asks.
 */
public object KmpRunState {

    /** Accepted, nothing of it has started. */
    public const val QUEUED: String = "QUEUED"

    /** Started, more to do. */
    public const val RUNNING: String = "RUNNING"

    /** Every part ended and none failed. */
    public const val DONE: String = "DONE"

    /** The run threw, or a part ended without doing its work. */
    public const val FAILED: String = "FAILED"

    /** The run found nothing to do. */
    public const val NOT_NEEDED: String = "NOT_NEEDED"

    private val TERMINAL = setOf(DONE, FAILED, NOT_NEEDED)

    /**
     * Whether a run in this state has ended, so a client stops asking.
     *
     * @param state the state text.
     * @return `true` for `DONE`, `FAILED` and `NOT_NEEDED`.
     */
    public fun isTerminal(state: String): Boolean = state in TERMINAL

    /**
     * Whether a run in this state is going on (queued or running).
     *
     * @param state the state text.
     * @return `true` unless the state is terminal.
     */
    public fun isActive(state: String): Boolean = !isTerminal(state)
}

/**
 * Where a run stands, as the server's follow routes answer it — the multiplatform mirror of the server's `RunReport`.
 *
 * The same answer for a schedule's run-now, a reprocess and the queued batches of an enrichment source or an embedding
 * collection. It holds counts, instants and fixed words only. [messageKey] is the key of the sentence that says the
 * [state] (the framework ships `ultima-nexus.run.state.*` in English, French and Japanese); [detail] is what a finished
 * schedule run reported, `null` otherwise.
 *
 * ```kotlin
 * val report = admin.read(run)
 * val left = report.batches.remaining
 * ```
 *
 * @property run which run this is.
 * @property state `QUEUED`, `RUNNING`, `DONE`, `FAILED` or `NOT_NEEDED`; see [KmpRunState].
 * @property messageKey the key of the sentence that says the state.
 * @property batches the batches queued, finished and lost.
 * @property rows the rows in those batches.
 * @property timing when the run started and ended.
 * @property detail what the finished run reported, when it did.
 * @property attempts how hard the background work tried: attempts, batches waiting to retry and when, and why one
 *   failed; the defaults (never failed) when the server predates the field.
 * @property follows the run of the background work a finished schedule run queued (the batches of a sweep), `null`
 *   while the schedule run goes on and when it queued nothing; follow it through [KmpRunProgressAdmin] too.
 */
@Serializable
public data class KmpRunReport(
    public val run: KmpRunRef,
    public val state: String,
    public val messageKey: String,
    public val batches: KmpRunCount = KmpRunCount(),
    public val rows: KmpRunCount = KmpRunCount(),
    public val timing: KmpRunTiming,
    public val detail: KmpRunDetail? = null,
    public val follows: KmpRunRef? = null,
    public val attempts: KmpRunAttempts = KmpRunAttempts(),
) {

    /** Whether the run has ended. */
    public val isTerminal: Boolean
        get() = KmpRunState.isTerminal(state)
}

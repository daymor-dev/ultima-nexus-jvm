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

package dev.daymor.ultimanexus.kmp.client

import kotlinx.serialization.Serializable

/**
 * What a scheduled run did, as the server's schedule routes report it — the multiplatform mirror of the server's
 * `RunDetailView`.
 *
 * A run that ends `SUCCEEDED` says only that nothing threw; this says whether it found nothing to do, did its work,
 * stopped at a limit, was switched off or waits for a quota. [reason] and [counts] are for a program, [messageKey] is
 * the key of a sentence to resolve in the user's language (the framework ships the wording of the
 * `ultima-nexus.schedule.run.*` keys in English, French and Japanese; an application's own key is resolved from its own
 * catalogue). Written by hand rather than generated for the same reason [KmpJobStatus] is: it is the same shape for
 * every schedule.
 *
 * [reason] is one of `NOTHING_PENDING`, `COMPLETED`, `PARTIAL`, `PAUSED` or `QUOTA_EXHAUSTED`, kept as text so a client
 * built against this runtime still decodes a reason a newer server adds.
 *
 * ```kotlin
 * val run = client.runSchedule("ai-enrichment-sweep:track-tags")
 * val text = run.detail?.let { catalogue.resolve(it.messageKey) } ?: "Run finished."
 * ```
 *
 * @property reason why the run ended as it did.
 * @property messageKey the key of the sentence that says it.
 * @property counts the named counts of the run, such as `queued`, `removed` or `deleted`.
 * @property resumeAt when the work can continue (ISO-8601 in UTC), set only for `QUOTA_EXHAUSTED`.
 */
@Serializable
public data class KmpRunDetail(
    public val reason: String,
    public val messageKey: String,
    public val counts: Map<String, Long> = emptyMap(),
    public val resumeAt: String? = null,
) {

    /**
     * Whether the run looked and found nothing to do, which a screen says in words rather than leaving the operator to
     * wonder whether anything happened.
     *
     * @return `true` for `NOTHING_PENDING`.
     */
    public fun isNothingToDo(): Boolean = reason == NOTHING_PENDING

    /**
     * Whether more work is waiting that this run did not do: it stopped at a limit, or a quota or a switch held it
     * back.
     *
     * @return `true` for `PARTIAL`, `PAUSED` and `QUOTA_EXHAUSTED`.
     */
    public fun isHeldBack(): Boolean = reason in HELD_BACK

    /**
     * Returns one count of the run.
     *
     * @param name the count, such as `queued`.
     * @return the count, `0` when the run did not report it.
     */
    public fun count(name: String): Long = counts[name] ?: 0L

    private companion object {

        /** The reason of a run that found nothing to do. */
        private const val NOTHING_PENDING = "NOTHING_PENDING"

        /** The reasons of a run that left work undone. */
        private val HELD_BACK = setOf("PARTIAL", "PAUSED", "QUOTA_EXHAUSTED")
    }
}

/**
 * One run of a schedule, as the server's run-now route answers it and as the schedule listing keeps it as the last run
 * — the multiplatform mirror of the server's `RunView`.
 *
 * [outcome] is one of `SUCCEEDED`, `FAILED`, `SKIPPED` or `NOT_OWNED`, kept as text for the same reason as
 * [KmpRunDetail.reason]. [failure] is only present when the server exposes failure messages. [detail] is `null` for a
 * task that does not report what it did.
 *
 * @property outcome how the run ended.
 * @property startedAt when the run started (ISO-8601 in UTC).
 * @property durationMillis how long the run took, in milliseconds.
 * @property failure the failure message of a failed run, when the server exposes it.
 * @property detail what the run did, when the task reports it.
 * @property run this run, to follow through [KmpRunProgressAdmin], when the server names it.
 * @property follows the run of the background work this run queued (the batches of a sweep), when there is one.
 */
@Serializable
public data class KmpScheduleRun(
    public val outcome: String,
    public val startedAt: String,
    public val durationMillis: Long,
    public val failure: String? = null,
    public val detail: KmpRunDetail? = null,
    public val run: KmpRunRef? = null,
    public val follows: KmpRunRef? = null,
)

/**
 * One registered schedule, as the server's schedule listing shows it — the multiplatform mirror of the server's
 * `ScheduleView`.
 *
 * @property name the schedule name.
 * @property kind `CRON`, `FIXED_RATE` or `FIXED_DELAY`.
 * @property enabled whether the schedule is registered.
 * @property runNowInProgress whether a run started through the run-now route is still going.
 * @property cadence the cron expression of a cron schedule, the ISO-8601 interval of another kind.
 * @property nextRunAt when the schedule is next expected to fire (ISO-8601 in UTC), when the server knows.
 * @property lastRun the most recent run on that instance, with what it did, when there was one.
 */
@Serializable
public data class KmpSchedule(
    public val name: String,
    public val kind: String,
    public val enabled: Boolean,
    public val runNowInProgress: Boolean,
    public val cadence: String? = null,
    public val nextRunAt: String? = null,
    public val lastRun: KmpScheduleRun? = null,
)

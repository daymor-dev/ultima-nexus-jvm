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

package dev.daymor.ultimanexus.jvm.application.contract.job;

import java.time.Instant;
import java.util.Locale;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRunDetail;

/**
 * What a client reads to follow a run: the same answer for a schedule's run-now, a reprocess and the queued batches of
 * an enrichment source or an embedding collection, on the servlet and the reactive stack.
 *
 * <p>
 * {@code state} is one of {@link RunState}; {@code messageKey} is the key of the sentence that says it, which the
 * framework ships in English, French and Japanese. {@code detail} is what the finished run reported (a schedule's
 * {@link ScheduleRunDetail}: why it ended as it did and its counts), present for a schedule run that has ended and
 * {@code null} otherwise. The report holds counts, instants and fixed words only, never a row or a value of the
 * application's data.
 * </p>
 *
 * <p>
 * {@code attempts} says what a screen needs when work does not simply succeed: while a batch waits to retry the run is
 * {@code RUNNING} (never {@code DONE}) and {@code attempts.retrying}, {@code attempts.nextRetryAt} and
 * {@code attempts.failure} tell how many, when and why; a batch that was given up makes the run {@code FAILED} with the
 * reason in {@code attempts.failure}. A report from an older server has none, which reads as {@link RunAttempts#NONE}.
 * </p>
 *
 * <p>
 * {@code follows} is set only on the report of a schedule run that has ended and queued background work (the batches of
 * a sweep, named by a follower): the run to follow next, through the route of its kind. It is {@code null} while the
 * schedule run goes on and for every run that queued nothing.
 * </p>
 *
 * {@snippet :
 *
 * // GET /admin/enrichment/track-tags/runs/{id}
 * // {"run":{"id":"...","kind":"ENRICHMENT","name":"track-tags"},"state":"RUNNING",
 * // "messageKey":"ultima-nexus.run.state.running","batches":{"planned":4,"done":1,"failed":0},
 * // "rows":{"planned":100,"done":25,"failed":0},
 * // "timing":{"startedAt":"2026-11-18T10:00:00Z","finishedAt":null,"elapsedMillis":8200},"detail":null,"follows":null,
 * // "attempts":{"highest":2,"retrying":1,"nextRetryAt":"2026-11-18T10:05:00Z",
 * // "failure":{"messageKey":"ultima-nexus.run.failure.ai-provider-unavailable","message":"..."}}}
 * RunReport report = client.read(run);
 * }
 *
 * @param  run        which run this is.
 * @param  state      where it stands.
 * @param  messageKey the key of the sentence that says the state.
 * @param  batches    the batches queued, finished and lost.
 * @param  rows       the rows in those batches.
 * @param  timing     when it started and ended.
 * @param  detail     what the finished run reported, or {@code null}.
 * @param  follows    the run of the background work this run queued, or {@code null}.
 * @param  attempts   how hard the background work tried: attempts, batches waiting to retry and when, and why one
 *                    failed.
 * @author            Malcolm Rozé
 * @see               RunProgress
 * @see               RunRef
 * @since             0.9.0
 */
@SuppressWarnings("checkstyle:RecordComponentNumber")
public record RunReport(
    RunRef run, RunState state, String messageKey, RunCount batches, RunCount rows, RunTiming timing,
    @Nullable ScheduleRunDetail detail, @Nullable RunRef follows, RunAttempts attempts) {

    /** The prefix of the message key of every state. */
    public static final String KEY_PREFIX = "ultima-nexus.run.state.";

    /**
     * Canonical constructor enforcing the required components.
     *
     * @param run        which run this is.
     * @param state      where it stands.
     * @param messageKey the message key of the state.
     * @param batches    the batches.
     * @param rows       the rows.
     * @param timing     the timing.
     * @param detail     what the finished run reported, or {@code null}.
     * @param follows    the run of the queued background work, or {@code null}.
     * @param attempts   the attempts the background work took; {@code null} (an older server) reads as
     *                   {@link RunAttempts#NONE}.
     */
    public RunReport {

        Objects.requireNonNull(run, "run");
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(messageKey, "messageKey");
        Objects.requireNonNull(batches, "batches");
        Objects.requireNonNull(rows, "rows");
        Objects.requireNonNull(timing, "timing");

        if (attempts == null) {

            // A report an older server wrote has no attempts: it reads as work that never failed.
            attempts = RunAttempts.NONE;
        }
    }

    /**
     * Reports a run.
     *
     * {@snippet :
     *
     * RunReport report = RunReport.of(RunRef.of(handle), progress, null, Instant.now());
     * }
     *
     * @param  run      which run this is.
     * @param  progress its progress.
     * @param  detail   what the finished run reported, or {@code null}.
     * @param  now      the moment of the read.
     * @return          the report.
     */
    public static RunReport of(
        final RunRef run, final RunProgress progress, final @Nullable ScheduleRunDetail detail, final Instant now) {

        return new RunReport(run, progress.state(), keyOf(progress.state()), progress.batches(), progress.rows(),
            RunTiming.of(progress, now), detail, null, progress.attempts());
    }

    /**
     * Names the background work the run queued, so a client follows it without a second read.
     *
     * {@snippet :
     *
     * RunReport report = RunReport.of(run, progress, detail, now).withFollows(batches);
     * }
     *
     * @param  queued the run of the queued work, or {@code null} when it queued none.
     * @return        this report with {@code follows} set.
     */
    public RunReport withFollows(final @Nullable RunRef queued) {

        return new RunReport(run, state, messageKey, batches, rows, timing, detail, queued, attempts);
    }

    /**
     * Returns the message key of a state.
     *
     * {@snippet :
     *
     * String key = RunReport.keyOf(RunState.NOT_NEEDED);
     * }
     *
     * @param  state the state.
     * @return       {@code ultima-nexus.run.state.} and the state in lower case, dashes for underscores.
     */
    public static String keyOf(final RunState state) {

        return KEY_PREFIX + state.name().toLowerCase(Locale.ROOT).replace('_', '-');
    }
}
